package by.gendarme.chatservice.controller;

import by.gendarme.chatservice.dto.ChatCompletionApiRequest;
import by.gendarme.chatservice.dto.EmbeddingApiRequest;
import by.gendarme.chatservice.dto.EmbeddingResponse;
import by.gendarme.chatservice.dto.ImageApiRequest;
import by.gendarme.chatservice.dto.ImageResponse;
import by.gendarme.chatservice.dto.ModelView;
import by.gendarme.chatservice.dto.OpenAiModel;
import by.gendarme.chatservice.dto.OpenAiModelList;
import by.gendarme.chatservice.dto.TtsApiRequest;
import by.gendarme.chatservice.dto.TranscriptionResponse;
import by.gendarme.chatservice.security.CurrentUser;
import by.gendarme.chatservice.security.UserContext;
import by.gendarme.chatservice.service.ChatOrchestrator;
import by.gendarme.chatservice.service.MediaService;
import by.gendarme.chatservice.service.ModelCatalogService;
import by.gendarme.shared.security.Headers;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.codec.multipart.FilePart;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@Tag(name = "OpenAI-compatible API", description = "Chat, speech, embeddings and images")
public class ChatController {

    private final ChatOrchestrator chatOrchestrator;
    private final MediaService mediaService;
    private final ModelCatalogService modelCatalogService;

    public ChatController(ChatOrchestrator chatOrchestrator,
                          MediaService mediaService,
                          ModelCatalogService modelCatalogService) {
        this.chatOrchestrator = chatOrchestrator;
        this.mediaService = mediaService;
        this.modelCatalogService = modelCatalogService;
    }

    @PostMapping("/v1/chat/completions")
    @Operation(summary = "Create a chat completion", description = "Set stream=true for Server-Sent Events.")
    public Mono<ResponseEntity<?>> chat(@CurrentUser UserContext user,
                                        @Valid @RequestBody ChatCompletionApiRequest request,
                                        @RequestHeader(value = Headers.REQUEST_ID, required = false) String requestIdHeader) {
        UUID requestId = requestId(requestIdHeader);
        if (request.streamEnabled()) {
            Flux<ServerSentEvent<String>> stream = chatOrchestrator.stream(user, request, requestId);
            return Mono.just(ResponseEntity.ok()
                    .contentType(MediaType.TEXT_EVENT_STREAM)
                    .header(Headers.REQUEST_ID, requestId.toString())
                    .body(stream));
        }
        return chatOrchestrator.complete(user, request, requestId)
                .map(response -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType("application/json;charset=UTF-8"))
                        .header(Headers.REQUEST_ID, requestId.toString())
                        .body(response));
    }

    @GetMapping("/v1/models")
    @Operation(summary = "List models in the OpenAI format")
    public Mono<OpenAiModelList> models() {
        return modelCatalogService.listEnabled()
                .map(OpenAiModel::from)
                .collectList()
                .map(OpenAiModelList::of);
    }

    @GetMapping("/api/v1/models")
    @Operation(summary = "List models with capabilities and pricing metadata")
    public Mono<List<ModelView>> modelCatalog() {
        return modelCatalogService.listEnabled().collectList();
    }

    @PostMapping(value = "/v1/audio/transcriptions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Transcribe audio (speech-to-text)")
    public Mono<TranscriptionResponse> transcribe(
            @CurrentUser UserContext user,
            @RequestPart("file") FilePart file,
            @RequestPart(value = "model", required = false) String model,
            @RequestPart(value = "language", required = false) String language,
            @RequestPart(value = "prompt", required = false) String prompt,
            @RequestHeader(value = Headers.REQUEST_ID, required = false) String requestIdHeader) {
        String selectedModel = model == null || model.isBlank() ? "nexus/whisper" : model;
        return mediaService.transcribe(user, requestId(requestIdHeader), selectedModel, file, language, prompt);
    }

    @PostMapping(value = "/v1/audio/speech", produces = {MediaType.APPLICATION_OCTET_STREAM_VALUE,
            "audio/mpeg", "audio/wav", "audio/ogg"})
    @Operation(summary = "Synthesize speech (text-to-speech)")
    public Mono<ResponseEntity<byte[]>> speech(@CurrentUser UserContext user,
                                               @Valid @RequestBody TtsApiRequest request,
                                               @RequestHeader(value = Headers.REQUEST_ID, required = false) String requestIdHeader) {
        return mediaService.speech(user, requestId(requestIdHeader), request)
                .map(result -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(result.contentType()))
                        .body(result.audio()));
    }

    @GetMapping("/v1/audio/voices")
    @Operation(summary = "List available voice names")
    public Mono<Map<String, Object>> voices() {
        return Mono.just(Map.of("voices", List.of("alloy", "echo", "fable", "onyx", "nova", "shimmer", "default")));
    }

    @PostMapping("/v1/embeddings")
    @Operation(summary = "Create embeddings")
    public Mono<EmbeddingResponse> embeddings(@CurrentUser UserContext user,
                                              @Valid @RequestBody EmbeddingApiRequest request,
                                              @RequestHeader(value = Headers.REQUEST_ID, required = false) String requestIdHeader) {
        return mediaService.embeddings(user, requestId(requestIdHeader), request);
    }

    @PostMapping("/v1/images/generations")
    @Operation(summary = "Generate images")
    public Mono<ImageResponse> images(@CurrentUser UserContext user,
                                      @Valid @RequestBody ImageApiRequest request,
                                      @RequestHeader(value = Headers.REQUEST_ID, required = false) String requestIdHeader) {
        return mediaService.images(user, requestId(requestIdHeader), request);
    }

    private UUID requestId(String header) {
        if (header == null || header.isBlank()) {
            return UUID.randomUUID();
        }
        try {
            return UUID.fromString(header);
        } catch (IllegalArgumentException ex) {
            return UUID.randomUUID();
        }
    }
}
