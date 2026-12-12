package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.exception.ProviderException;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Map;

@Component
public class OpenAiCompatibleClient {

    private final WebClient webClient;

    public OpenAiCompatibleClient(WebClient.Builder builder) {
        this.webClient = builder.build();
    }

    public Flux<String> streamChat(String baseUrl, String apiKey, Map<String, String> extraHeaders,
                                   Map<String, Object> body) {
        WebClient.RequestBodySpec spec = webClient.post()
                .uri(baseUrl + "/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM);
        applyHeaders(spec, apiKey, extraHeaders);
        return spec.bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("provider error")
                        .map(message -> new ProviderException("AI provider error: " + message)))
                .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {
                })
                .map(ServerSentEvent::data)
                .filter(data -> data != null && !data.isBlank())
                .takeUntil("[DONE]"::equals)
                .filter(data -> !"[DONE]".equals(data))
                .onErrorMap(ex -> !(ex instanceof ProviderException),
                        ex -> new ProviderException("AI provider stream failed", ex));
    }

    public Mono<String> completeChat(String baseUrl, String apiKey, Map<String, String> extraHeaders,
                                     Map<String, Object> body) {
        WebClient.RequestBodySpec spec = webClient.post()
                .uri(baseUrl + "/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON);
        applyHeaders(spec, apiKey, extraHeaders);
        return spec.bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("provider error")
                        .map(message -> new ProviderException("AI provider error: " + message)))
                .bodyToMono(String.class)
                .onErrorMap(ex -> !(ex instanceof ProviderException),
                        ex -> new ProviderException("AI provider request failed", ex));
    }

    public Mono<String> transcribe(String baseUrl, String apiKey, TranscriptionRequest request) {
        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("file", new ByteArrayResource(request.audio()) {
            @Override
            public String getFilename() {
                return request.filename() == null ? "audio.webm" : request.filename();
            }
        }).contentType(request.contentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM
                : MediaType.parseMediaType(request.contentType()));
        builder.part("model", request.model());
        if (request.language() != null && !request.language().isBlank()) {
            builder.part("language", request.language());
        }
        if (request.prompt() != null && !request.prompt().isBlank()) {
            builder.part("prompt", request.prompt());
        }
        builder.part("response_format", "json");

        WebClient.RequestBodySpec spec = webClient.post()
                .uri(baseUrl + "/audio/transcriptions")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .accept(MediaType.APPLICATION_JSON);
        applyHeaders(spec, apiKey, Map.of());
        return spec.body(BodyInserters.fromMultipartData(builder.build()))
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("provider error")
                        .map(message -> new ProviderException("STT provider error: " + message)))
                .bodyToMono(String.class)
                .onErrorMap(ex -> !(ex instanceof ProviderException),
                        ex -> new ProviderException("STT provider request failed", ex));
    }

    public Mono<byte[]> speech(String baseUrl, String apiKey, Map<String, Object> body) {
        WebClient.RequestBodySpec spec = webClient.post()
                .uri(baseUrl + "/audio/speech")
                .contentType(MediaType.APPLICATION_JSON);
        applyHeaders(spec, apiKey, Map.of());
        return spec.bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("provider error")
                        .map(message -> new ProviderException("TTS provider error: " + message)))
                .bodyToMono(byte[].class)
                .onErrorMap(ex -> !(ex instanceof ProviderException),
                        ex -> new ProviderException("TTS provider request failed", ex));
    }

    public Mono<String> embeddings(String baseUrl, String apiKey, Map<String, Object> body) {
        WebClient.RequestBodySpec spec = webClient.post()
                .uri(baseUrl + "/embeddings")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON);
        applyHeaders(spec, apiKey, Map.of());
        return spec.bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("provider error")
                        .map(message -> new ProviderException("Embedding provider error: " + message)))
                .bodyToMono(String.class)
                .onErrorMap(ex -> !(ex instanceof ProviderException),
                        ex -> new ProviderException("Embedding provider request failed", ex));
    }

    public Mono<String> images(String baseUrl, String apiKey, Map<String, Object> body) {
        WebClient.RequestBodySpec spec = webClient.post()
                .uri(baseUrl + "/images/generations")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON);
        applyHeaders(spec, apiKey, Map.of());
        return spec.bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("provider error")
                        .map(message -> new ProviderException("Image provider error: " + message)))
                .bodyToMono(String.class)
                .onErrorMap(ex -> !(ex instanceof ProviderException),
                        ex -> new ProviderException("Image provider request failed", ex));
    }

    private void applyHeaders(WebClient.RequestBodySpec spec, String apiKey, Map<String, String> extraHeaders) {
        if (apiKey != null && !apiKey.isBlank()) {
            spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey);
        }
        if (extraHeaders != null) {
            extraHeaders.forEach(spec::header);
        }
    }
}
