package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.dto.ChatMessageDto;
import by.gendarme.chatservice.dto.ProviderChatRequest;
import by.gendarme.chatservice.dto.ProviderChatResult;
import by.gendarme.chatservice.dto.ProviderChunk;
import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.exception.ProviderException;
import by.gendarme.chatservice.service.TokenEstimator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public abstract class AbstractOpenAiChatProvider implements ChatProvider {

    protected final OpenAiCompatibleClient client;
    protected final ChatProperties properties;
    protected final ObjectMapper objectMapper;
    protected final TokenEstimator tokenEstimator;

    protected AbstractOpenAiChatProvider(OpenAiCompatibleClient client,
                                         ChatProperties properties,
                                         ObjectMapper objectMapper,
                                         TokenEstimator tokenEstimator) {
        this.client = client;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.tokenEstimator = tokenEstimator;
    }

    protected abstract String baseUrl();

    protected abstract String apiKey();

    protected abstract Map<String, String> extraHeaders();

    protected abstract boolean includeUsage();

    @Override
    public Flux<ProviderChunk> stream(ProviderChatRequest request, ModelEntity model) {
        if (!available()) {
            return Flux.error(new ProviderException(provider() + " provider is not configured"));
        }
        Map<String, Object> body = body(request, model, true);
        return client.streamChat(baseUrl(), apiKey(), extraHeaders(), body)
                .map(this::parseChunk)
                .filter(chunk -> chunk != null)
                .onErrorMap(ex -> !(ex instanceof ProviderException),
                        ex -> new ProviderException(provider() + " stream failed", ex));
    }

    @Override
    public Mono<ProviderChatResult> complete(ProviderChatRequest request, ModelEntity model) {
        if (!available()) {
            return Mono.error(new ProviderException(provider() + " provider is not configured"));
        }
        Map<String, Object> body = body(request, model, false);
        return client.completeChat(baseUrl(), apiKey(), extraHeaders(), body)
                .map(this::parseComplete)
                .onErrorMap(ex -> !(ex instanceof ProviderException),
                        ex -> new ProviderException(provider() + " request failed", ex));
    }

    protected Map<String, Object> body(ProviderChatRequest request, ModelEntity model, boolean stream) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", model.getUpstreamModel());
        body.put("messages", request.messages());
        body.put("stream", stream);
        if (request.temperature() != null) {
            body.put("temperature", request.temperature());
        }
        if (request.topP() != null) {
            body.put("top_p", request.topP());
        }
        if (request.maxTokens() != null) {
            body.put("max_tokens", request.maxTokens());
        }
        if (request.stop() != null && !request.stop().isEmpty()) {
            body.put("stop", request.stop());
        }
        if (stream && includeUsage()) {
            body.put("stream_options", Map.of("include_usage", true));
        }
        return body;
    }

    protected ProviderChunk parseChunk(String data) {
        try {
            JsonNode root = objectMapper.readTree(data);
            if (root.has("error")) {
                throw new ProviderException(provider() + " error: "
                        + root.path("error").path("message").asString("unknown"));
            }
            Long promptTokens = null;
            Long completionTokens = null;
            JsonNode usage = root.path("usage");
            if (!usage.isMissingNode() && !usage.isNull()) {
                promptTokens = usage.path("prompt_tokens").asLong(0);
                completionTokens = usage.path("completion_tokens").asLong(0);
            }
            JsonNode choices = root.path("choices");
            if (choices.isArray() && !choices.isEmpty()) {
                JsonNode choice = choices.get(0);
                JsonNode delta = choice.path("delta");
                String content = content(delta.path("content"));
                String role = delta.path("role").isMissingNode() ? null : delta.path("role").asString(null);
                String finish = choice.path("finish_reason").isMissingNode()
                        || choice.path("finish_reason").isNull()
                        ? null : choice.path("finish_reason").asString(null);
                if (content == null && role == null && finish == null && promptTokens == null && completionTokens == null) {
                    return null;
                }
                return new ProviderChunk(role, content, finish, promptTokens, completionTokens);
            }
            if (promptTokens != null || completionTokens != null) {
                return new ProviderChunk(null, null, null, promptTokens, completionTokens);
            }
            return null;
        } catch (ProviderException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ProviderException("Cannot parse provider stream chunk", ex);
        }
    }

    protected ProviderChatResult parseComplete(String data) {
        try {
            JsonNode root = objectMapper.readTree(data);
            if (root.has("error")) {
                throw new ProviderException(provider() + " error: "
                        + root.path("error").path("message").asString("unknown"));
            }
            JsonNode choice = root.path("choices").path(0);
            String content = content(choice.path("message").path("content"));
            String finish = choice.path("finish_reason").isMissingNode()
                    ? "stop" : choice.path("finish_reason").asString("stop");
            JsonNode usage = root.path("usage");
            long prompt = usage.path("prompt_tokens").asLong(0);
            long completion = usage.path("completion_tokens").asLong(0);
            if (prompt == 0 && completion == 0) {
                prompt = tokenEstimator.estimateMessages(List.of());
                completion = tokenEstimator.estimateText(content);
            }
            return new ProviderChatResult(content == null ? "" : content, prompt, completion, finish, data);
        } catch (ProviderException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ProviderException("Cannot parse provider response", ex);
        }
    }

    protected String content(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        if (node.isString()) {
            return node.asString();
        }
        if (node.isArray()) {
            List<String> parts = new ArrayList<>();
            for (JsonNode part : node) {
                String text = content(part.path("text"));
                if (text != null) {
                    parts.add(text);
                }
            }
            return parts.isEmpty() ? null : String.join("", parts);
        }
        if (node.isObject()) {
            return content(node.path("text"));
        }
        return node.asString(null);
    }
}
