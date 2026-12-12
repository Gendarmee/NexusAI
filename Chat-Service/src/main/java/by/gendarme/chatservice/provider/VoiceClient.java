package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.exception.ProviderException;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;

@Component
public class VoiceClient {

    private final WebClient webClient;

    public VoiceClient(WebClient.Builder builder, ChatProperties properties) {
        this.webClient = builder.baseUrl(properties.getVoiceServiceUrl()).build();
    }

    public Mono<String> transcribe(TranscriptionRequest request) {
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
        return webClient.post()
                .uri("/transcribe")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(builder.build()))
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("voice service error")
                        .map(message -> new ProviderException("Local STT error: " + message)))
                .bodyToMono(String.class)
                .onErrorMap(ex -> !(ex instanceof ProviderException),
                        ex -> new ProviderException("Local voice service is unavailable", ex));
    }

    public Mono<byte[]> speak(TtsRequest request) {
        return webClient.post()
                .uri("/speak")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of(
                        "text", request.input(),
                        "voice", request.voice() == null ? "default" : request.voice(),
                        "format", request.format() == null ? "wav" : request.format()))
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("voice service error")
                        .map(message -> new ProviderException("Local TTS error: " + message)))
                .bodyToMono(byte[].class)
                .onErrorMap(ex -> !(ex instanceof ProviderException),
                        ex -> new ProviderException("Local voice service is unavailable", ex));
    }
}
