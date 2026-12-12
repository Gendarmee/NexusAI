package by.gendarme.chatservice.service;

import by.gendarme.chatservice.client.BillingClient;
import by.gendarme.chatservice.client.ReserveResponse;
import by.gendarme.chatservice.client.SettleRequest;
import by.gendarme.chatservice.client.SettleResponse;
import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.dto.ChatCompletionApiRequest;
import by.gendarme.chatservice.dto.ChatCompletionResponse;
import by.gendarme.chatservice.dto.ChatMessageDto;
import by.gendarme.chatservice.dto.ProviderChatRequest;
import by.gendarme.chatservice.dto.ProviderChunk;
import by.gendarme.chatservice.entity.Capability;
import by.gendarme.chatservice.entity.ConversationEntity;
import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.entity.RequestLogEntity;
import by.gendarme.chatservice.exception.InvalidRequestException;
import by.gendarme.chatservice.exception.OpenAiErrors;
import by.gendarme.chatservice.exception.RateLimitException;
import by.gendarme.chatservice.provider.ChatProvider;
import by.gendarme.chatservice.provider.ChatProviderFactory;
import by.gendarme.chatservice.repository.RequestLogRepository;
import by.gendarme.chatservice.security.UserContext;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class ChatOrchestrator {

    private static final Set<String> ROLES = Set.of("system", "user", "assistant", "tool");

    private final ModelCatalogService modelCatalogService;
    private final ConversationService conversationService;
    private final ChatProviderFactory providerFactory;
    private final TokenEstimator tokenEstimator;
    private final BillingClient billingClient;
    private final UserConcurrencyLimiter concurrencyLimiter;
    private final RequestLogRepository requestLogRepository;
    private final R2dbcEntityTemplate entityTemplate;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;
    private final ChatProperties properties;

    public ChatOrchestrator(ModelCatalogService modelCatalogService,
                            ConversationService conversationService,
                            ChatProviderFactory providerFactory,
                            TokenEstimator tokenEstimator,
                            BillingClient billingClient,
                            UserConcurrencyLimiter concurrencyLimiter,
                            RequestLogRepository requestLogRepository,
                            R2dbcEntityTemplate entityTemplate,
                            ObjectMapper objectMapper,
                            MeterRegistry meterRegistry,
                            ChatProperties properties) {
        this.modelCatalogService = modelCatalogService;
        this.conversationService = conversationService;
        this.providerFactory = providerFactory;
        this.tokenEstimator = tokenEstimator;
        this.billingClient = billingClient;
        this.concurrencyLimiter = concurrencyLimiter;
        this.requestLogRepository = requestLogRepository;
        this.entityTemplate = entityTemplate;
        this.objectMapper = objectMapper;
        this.meterRegistry = meterRegistry;
        this.properties = properties;
    }

    public Mono<PreparedChat> prepare(UserContext user, ChatCompletionApiRequest request, UUID requestId) {
        validate(request);
        return modelCatalogService.require(request.model(), Capability.CHAT)
                .flatMap(model -> conversationService
                        .ensure(user.userId(), request.conversationId(), model.getId(), firstUserText(request))
                        .map(conversation -> new ModelConversation(model, conversation))
                        .switchIfEmpty(Mono.just(new ModelConversation(model, null))))
                .flatMap(pair -> prepareWithHistory(user, request, requestId, pair.model(), pair.conversation()));
    }

    private Mono<PreparedChat> prepareWithHistory(UserContext user,
                                                  ChatCompletionApiRequest request,
                                                  UUID requestId,
                                                  ModelEntity model,
                                                  ConversationEntity conversation) {
        Mono<List<ChatMessageDto>> history = conversation == null
                ? Mono.just(List.of())
                : conversationService.history(user.userId(), conversation.getId());

        return history.flatMap(historyMessages -> {
            List<ChatMessageDto> allMessages = conversationService.mergeHistory(historyMessages, request.messages());
            long promptEstimate = tokenEstimator.estimateMessages(allMessages);
            if (model.getContextLength() > 0 && promptEstimate >= model.getContextLength()) {
                return Mono.error(new InvalidRequestException(
                        "Conversation is longer than the model context window (" + model.getContextLength() + " tokens)"));
            }

            int maxTokens = request.maxTokens() == null
                    ? properties.getDefaultMaxTokens()
                    : request.maxTokens();
            if (model.getContextLength() > 0) {
                maxTokens = Math.min(maxTokens,
                        Math.max(1, model.getContextLength() - (int) promptEstimate - 8));
            }
            boolean free = model.isFree() || model.getMultiplier() <= 0;
            long estimated = free
                    ? 0
                    : (long) Math.ceil((promptEstimate + maxTokens) * model.getMultiplier());

            ChatProvider provider;
            try {
                provider = providerFactory.get(model);
            } catch (RuntimeException ex) {
                return Mono.error(ex);
            }

            if (!concurrencyLimiter.tryAcquire(user.userId(), properties.getMaxConcurrentPerUser())) {
                return Mono.error(new RateLimitException(
                        "Too many concurrent requests. Limit: " + properties.getMaxConcurrentPerUser()));
            }

            UUID conversationId = conversation == null ? null : conversation.getId();
            PreparedChat prepared = new PreparedChat(
                    user,
                    model,
                    provider,
                    new ProviderChatRequest(model.getId(), allMessages, request.temperature(),
                            request.topP(), maxTokens, request.stop(), request.streamEnabled()),
                    null,
                    requestId,
                    conversationId,
                    promptEstimate,
                    maxTokens,
                    free,
                    model.getMultiplier(),
                    System.nanoTime()
            );

            return billingClient.reserve(requestId, user.userId(), estimated, model.getId(), free)
                    .flatMap(reservation -> saveIncomingUserMessages(prepared, request.messages())
                            .thenReturn(prepared.withReservation(reservation)))
                    .onErrorResume(ex -> {
                        concurrencyLimiter.release(user.userId());
                        return billingClient.release(requestId).then(Mono.error(ex));
                    });
        });
    }

    public Flux<ServerSentEvent<String>> stream(UserContext user,
                                                ChatCompletionApiRequest request,
                                                UUID requestId) {
        return prepare(user, request, requestId).flatMapMany(this::streamPrepared);
    }

    private Flux<ServerSentEvent<String>> streamPrepared(PreparedChat prepared) {
        StringBuilder content = new StringBuilder();
        AtomicLong promptTokens = new AtomicLong(prepared.estimatedPromptTokens());
        AtomicLong completionTokens = new AtomicLong(0);
        AtomicBoolean finalized = new AtomicBoolean(false);

        Flux<ServerSentEvent<String>> upstream = prepared.provider()
                .stream(prepared.providerRequest(), prepared.model())
                .doOnNext(chunk -> {
                    if (chunk.content() != null && !chunk.content().isEmpty()) {
                        content.append(chunk.content());
                    }
                    if (chunk.promptTokens() != null && chunk.promptTokens() > 0) {
                        promptTokens.set(chunk.promptTokens());
                    }
                    if (chunk.completionTokens() != null && chunk.completionTokens() > 0) {
                        completionTokens.set(chunk.completionTokens());
                    }
                })
                .map(chunk -> chunkEvent(prepared, chunk));

        return upstream
                .concatWith(Flux.defer(() -> finalizeChat(prepared, content.toString(),
                        promptTokens.get(), completionTokens.get(), "COMPLETED", null, finalized)
                        .flatMapMany(usage -> Flux.just(usageEvent(prepared, usage), doneEvent()))))
                .onErrorResume(ex -> finalizeChat(prepared, content.toString(),
                                promptTokens.get(), completionTokens.get(), "FAILED", ex, finalized)
                        .flatMapMany(usage -> Flux.just(errorEvent(ex), doneEvent())))
                .doOnCancel(() -> finalizeChat(prepared, content.toString(),
                                promptTokens.get(), completionTokens.get(), "CANCELED", null, finalized)
                        .subscribe());
    }

    public Mono<ChatCompletionResponse> complete(UserContext user,
                                                 ChatCompletionApiRequest request,
                                                 UUID requestId) {
        return prepare(user, request, requestId).flatMap(prepared -> {
            AtomicBoolean finalized = new AtomicBoolean(false);
            return prepared.provider().complete(prepared.providerRequest(), prepared.model())
                    .flatMap(result -> finalizeChat(prepared, result.content(),
                                    result.promptTokens(), result.completionTokens(),
                                    "COMPLETED", null, finalized)
                            .map(usage -> response(prepared, result.content(), result.finishReason(), usage)))
                    .onErrorResume(ex -> finalizeChat(prepared, "", 0, 0,
                                    "FAILED", ex, finalized)
                            .then(Mono.error(ex)));
        });
    }

    private Mono<FinalUsage> finalizeChat(PreparedChat prepared,
                                          String content,
                                          long promptTokens,
                                          long completionTokens,
                                          String status,
                                          Throwable error,
                                          AtomicBoolean finalized) {
        if (!finalized.compareAndSet(false, true)) {
            return Mono.just(new FinalUsage(promptTokens, completionTokens, 0, 0));
        }

        long latencyMs = Math.max(0, (System.nanoTime() - prepared.startedAtNanos()) / 1_000_000);
        long actualPrompt = Math.max(promptTokens, prepared.estimatedPromptTokens());
        long actualCompletion = completionTokens > 0
                ? completionTokens
                : tokenEstimator.estimateText(content);
        long charged = prepared.free()
                ? 0
                : (long) Math.ceil((actualPrompt + actualCompletion) * prepared.multiplier());

        return billingClient.settle(prepared.requestId(), new SettleRequest(
                        actualPrompt, actualCompletion, charged, prepared.model().getId(),
                        latencyMs, status))
                .onErrorResume(ex -> {
                    log.warn("Billing settle failed for request {}: {}", prepared.requestId(), ex.getMessage());
                    return Mono.just(new SettleResponse(0, 0, 0));
                })
                .flatMap(settle -> {
                    FinalUsage usage = new FinalUsage(actualPrompt, actualCompletion,
                            settle.chargedTokens(), settle.balance());
                    return saveAssistantMessage(prepared, content, actualPrompt, actualCompletion, status)
                            .then(saveRequestLog(prepared, actualPrompt, actualCompletion,
                                    settle.chargedTokens(), latencyMs, status, error))
                            .then(conversationService.touch(prepared.conversationId())
                                    .onErrorResume(ex -> {
                                        log.warn("Cannot touch conversation: {}", ex.getMessage());
                                        return Mono.empty();
                                    }))
                            .thenReturn(usage);
                })
                .doFinally(signal -> {
                    concurrencyLimiter.release(prepared.user().userId());
                    recordMetrics(prepared, status, actualPrompt, actualCompletion, latencyMs);
                });
    }

    private Mono<Void> saveIncomingUserMessages(PreparedChat prepared, List<ChatMessageDto> messages) {
        if (prepared.conversationId() == null) {
            return Mono.empty();
        }
        return Flux.fromIterable(messages)
                .filter(message -> "user".equals(message.role()))
                .concatMap(message -> conversationService.saveMessage(
                        prepared.conversationId(),
                        prepared.user().userId(),
                        "user",
                        message.content(),
                        prepared.model().getId(),
                        0, 0, "COMPLETED"))
                .then();
    }

    private Mono<Void> saveAssistantMessage(PreparedChat prepared, String content,
                                            long promptTokens, long completionTokens, String status) {
        if (prepared.conversationId() == null || content == null || content.isBlank()) {
            return Mono.empty();
        }
        return conversationService.saveMessage(
                        prepared.conversationId(),
                        prepared.user().userId(),
                        "assistant",
                        content,
                        prepared.model().getId(),
                        promptTokens,
                        completionTokens,
                        status)
                .then()
                .onErrorResume(ex -> {
                    log.warn("Cannot save assistant message: {}", ex.getMessage());
                    return Mono.empty();
                });
    }

    private Mono<Void> saveRequestLog(PreparedChat prepared, long promptTokens, long completionTokens,
                                      long chargedTokens, long latencyMs, String status, Throwable error) {
        RequestLogEntity entity = RequestLogEntity.builder()
                .id(UUID.randomUUID())
                .requestId(prepared.requestId())
                .userId(prepared.user().userId())
                .model(prepared.model().getId())
                .provider(prepared.model().getProvider())
                .promptTokens(promptTokens)
                .completionTokens(completionTokens)
                .chargedTokens(chargedTokens)
                .latencyMs(latencyMs)
                .status(status)
                .errorCode(error == null ? null : error.getClass().getSimpleName())
                .build();
        return entityTemplate.insert(RequestLogEntity.class).using(entity)
                .then()
                .onErrorResume(ex -> {
                    log.warn("Cannot save request log: {}", ex.getMessage());
                    return Mono.empty();
                });
    }

    private void recordMetrics(PreparedChat prepared, String status,
                               long promptTokens, long completionTokens, long latencyMs) {
        meterRegistry.counter("nexus_ai_requests_total",
                "model", prepared.model().getId(),
                "provider", prepared.model().getProvider(),
                "status", status).increment();
        meterRegistry.counter("nexus_ai_tokens_total",
                "model", prepared.model().getId(),
                "type", "prompt").increment(promptTokens);
        meterRegistry.counter("nexus_ai_tokens_total",
                "model", prepared.model().getId(),
                "type", "completion").increment(completionTokens);
        Timer.builder("nexus_ai_request_duration_seconds")
                .tag("model", prepared.model().getId())
                .tag("provider", prepared.model().getProvider())
                .register(meterRegistry)
                .record(Duration.ofMillis(latencyMs));
    }

    private ServerSentEvent<String> chunkEvent(PreparedChat prepared, ProviderChunk chunk) {
        Map<String, Object> delta = new LinkedHashMap<>();
        if (chunk.role() != null) {
            delta.put("role", chunk.role());
        }
        if (chunk.content() != null) {
            delta.put("content", chunk.content());
        }
        Map<String, Object> choice = new LinkedHashMap<>();
        choice.put("index", 0);
        choice.put("delta", delta);
        choice.put("finish_reason", chunk.finishReason());

        Map<String, Object> payload = baseChunk(prepared);
        payload.put("choices", List.of(choice));
        if (chunk.promptTokens() != null || chunk.completionTokens() != null) {
            long prompt = chunk.promptTokens() == null ? 0 : chunk.promptTokens();
            long completion = chunk.completionTokens() == null ? 0 : chunk.completionTokens();
            payload.put("usage", Map.of(
                    "prompt_tokens", prompt,
                    "completion_tokens", completion,
                    "total_tokens", prompt + completion));
        }
        return sse(payload);
    }

    private ServerSentEvent<String> usageEvent(PreparedChat prepared, FinalUsage usage) {
        Map<String, Object> payload = baseChunk(prepared);
        payload.put("choices", List.of());
        payload.put("usage", Map.of(
                "prompt_tokens", usage.promptTokens(),
                "completion_tokens", usage.completionTokens(),
                "total_tokens", usage.promptTokens() + usage.completionTokens(),
                "charged_tokens", usage.chargedTokens()));
        return sse(payload);
    }

    private Map<String, Object> baseChunk(PreparedChat prepared) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", "chatcmpl-" + prepared.requestId());
        payload.put("object", "chat.completion.chunk");
        payload.put("created", Instant.now().getEpochSecond());
        payload.put("model", prepared.model().getId());
        return payload;
    }

    private ServerSentEvent<String> sse(Map<String, Object> payload) {
        return ServerSentEvent.<String>builder(objectMapper.writeValueAsString(payload)).build();
    }

    private ServerSentEvent<String> doneEvent() {
        return ServerSentEvent.<String>builder("[DONE]").build();
    }

    private ServerSentEvent<String> errorEvent(Throwable error) {
        String message = error.getMessage() == null ? "Provider error" : error.getMessage();
        return sse(OpenAiErrors.body(message, "server_error", "provider_error"));
    }

    private ChatCompletionResponse response(PreparedChat prepared, String content,
                                            String finishReason, FinalUsage usage) {
        return new ChatCompletionResponse(
                "chatcmpl-" + prepared.requestId(),
                "chat.completion",
                Instant.now().getEpochSecond(),
                prepared.model().getId(),
                List.of(new ChatCompletionResponse.Choice(0,
                        new ChatCompletionResponse.ResponseMessage("assistant", content),
                        finishReason == null ? "stop" : finishReason)),
                new ChatCompletionResponse.Usage(usage.promptTokens(), usage.completionTokens(),
                        usage.promptTokens() + usage.completionTokens())
        );
    }

    private void validate(ChatCompletionApiRequest request) {
        if (request.messages() == null || request.messages().isEmpty()) {
            throw new InvalidRequestException("messages must not be empty");
        }
        if (request.messages().size() > properties.getMaxMessages()) {
            throw new InvalidRequestException("Too many messages. Limit: " + properties.getMaxMessages());
        }
        for (ChatMessageDto message : request.messages()) {
            if (message.role() == null || !ROLES.contains(message.role())) {
                throw new InvalidRequestException("Invalid message role: " + message.role());
            }
        }
    }

    private String firstUserText(ChatCompletionApiRequest request) {
        for (int i = request.messages().size() - 1; i >= 0; i--) {
            ChatMessageDto message = request.messages().get(i);
            if ("user".equals(message.role())) {
                return tokenEstimator.contentToText(message.content());
            }
        }
        return "";
    }

    public record PreparedChat(
            UserContext user,
            ModelEntity model,
            ChatProvider provider,
            ProviderChatRequest providerRequest,
            ReserveResponse reservation,
            UUID requestId,
            UUID conversationId,
            long estimatedPromptTokens,
            int maxTokens,
            boolean free,
            double multiplier,
            long startedAtNanos
    ) {
        public PreparedChat withReservation(ReserveResponse value) {
            return new PreparedChat(user, model, provider, providerRequest, value, requestId,
                    conversationId, estimatedPromptTokens, maxTokens, free, multiplier, startedAtNanos);
        }
    }

    public record FinalUsage(long promptTokens, long completionTokens, long chargedTokens, long balance) {
    }

    private record ModelConversation(ModelEntity model, ConversationEntity conversation) {
    }
}
