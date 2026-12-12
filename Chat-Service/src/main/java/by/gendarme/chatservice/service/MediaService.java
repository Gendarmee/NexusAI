package by.gendarme.chatservice.service;

import by.gendarme.chatservice.client.BillingClient;
import by.gendarme.chatservice.client.SettleRequest;
import by.gendarme.chatservice.client.SettleResponse;
import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.dto.EmbeddingApiRequest;
import by.gendarme.chatservice.dto.EmbeddingResponse;
import by.gendarme.chatservice.dto.ImageApiRequest;
import by.gendarme.chatservice.dto.ImageResponse;
import by.gendarme.chatservice.dto.TtsApiRequest;
import by.gendarme.chatservice.dto.TranscriptionResponse;
import by.gendarme.chatservice.entity.Capability;
import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.exception.InvalidRequestException;
import by.gendarme.chatservice.provider.EmbeddingProviderFactory;
import by.gendarme.chatservice.provider.EmbeddingRequest;
import by.gendarme.chatservice.provider.EmbeddingResult;
import by.gendarme.chatservice.provider.ImageProviderFactory;
import by.gendarme.chatservice.provider.ImageRequest;
import by.gendarme.chatservice.provider.ImageResult;
import by.gendarme.chatservice.provider.SpeechToTextProviderFactory;
import by.gendarme.chatservice.provider.TextToSpeechProviderFactory;
import by.gendarme.chatservice.provider.TranscriptionRequest;
import by.gendarme.chatservice.provider.TranscriptionResult;
import by.gendarme.chatservice.provider.TtsRequest;
import by.gendarme.chatservice.provider.TtsResult;
import by.gendarme.chatservice.security.UserContext;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.MediaType;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class MediaService {

    private final ModelCatalogService modelCatalogService;
    private final SpeechToTextProviderFactory sttFactory;
    private final TextToSpeechProviderFactory ttsFactory;
    private final EmbeddingProviderFactory embeddingFactory;
    private final ImageProviderFactory imageFactory;
    private final BillingClient billingClient;
    private final TokenEstimator tokenEstimator;
    private final MeterRegistry meterRegistry;
    private final ChatProperties properties;

    public MediaService(ModelCatalogService modelCatalogService,
                        SpeechToTextProviderFactory sttFactory,
                        TextToSpeechProviderFactory ttsFactory,
                        EmbeddingProviderFactory embeddingFactory,
                        ImageProviderFactory imageFactory,
                        BillingClient billingClient,
                        TokenEstimator tokenEstimator,
                        MeterRegistry meterRegistry,
                        ChatProperties properties) {
        this.modelCatalogService = modelCatalogService;
        this.sttFactory = sttFactory;
        this.ttsFactory = ttsFactory;
        this.embeddingFactory = embeddingFactory;
        this.imageFactory = imageFactory;
        this.billingClient = billingClient;
        this.tokenEstimator = tokenEstimator;
        this.meterRegistry = meterRegistry;
        this.properties = properties;
    }

    public Mono<TranscriptionResponse> transcribe(UserContext user, UUID requestId,
                                                  String modelId, FilePart file,
                                                  String language, String prompt) {
        long started = System.nanoTime();
        return modelCatalogService.require(modelId, Capability.STT)
                .flatMap(model -> readFile(file).flatMap(audio -> {
                    long estimated = Math.max(50, audio.length / 16_000L);
                    boolean free = model.isFree() || model.getMultiplier() <= 0;
                    return billingClient.reserve(requestId, user.userId(),
                                    free ? 0 : Math.round(estimated * model.getMultiplier()),
                                    model.getId(), free)
                            .flatMap(reservation -> sttFactory.get(model)
                                    .transcribe(new TranscriptionRequest(audio, file.filename(),
                                            contentType(file), language, prompt, model.getUpstreamModel()), model)
                                    .flatMap(result -> {
                                        long completion = tokenEstimator.estimateText(result.text());
                                        long charged = free ? 0 : (long) Math.ceil(
                                                (estimated + completion) * model.getMultiplier());
                                        return settle(requestId, estimated, completion, charged,
                                                model.getId(), started, "COMPLETED")
                                                .map(settle -> new TranscriptionResponse(
                                                        result.text(), result.language(),
                                                        result.duration(), model.getId()));
                                    })
                                    .onErrorResume(ex -> billingClient.release(requestId).then(Mono.error(ex))));
                }));
    }

    public Mono<TtsResult> speech(UserContext user, UUID requestId, TtsApiRequest request) {
        long started = System.nanoTime();
        return modelCatalogService.require(request.model(), Capability.TTS)
                .flatMap(model -> {
                    long estimated = tokenEstimator.estimateText(request.input());
                    boolean free = model.isFree() || model.getMultiplier() <= 0;
                    return billingClient.reserve(requestId, user.userId(),
                                    free ? 0 : Math.round(estimated * model.getMultiplier()),
                                    model.getId(), free)
                            .flatMap(reservation -> ttsFactory.get(model)
                                    .synthesize(new TtsRequest(request.input(), request.voice(),
                                            request.responseFormat()), model)
                                    .flatMap(result -> {
                                        long charged = free ? 0 : (long) Math.ceil(
                                                estimated * model.getMultiplier());
                                        return settle(requestId, estimated, 0, charged,
                                                model.getId(), started, "COMPLETED")
                                                .thenReturn(result);
                                    })
                                    .onErrorResume(ex -> billingClient.release(requestId).then(Mono.error(ex))));
                });
    }

    public Mono<EmbeddingResponse> embeddings(UserContext user, UUID requestId, EmbeddingApiRequest request) {
        long started = System.nanoTime();
        return modelCatalogService.require(request.model(), Capability.EMBEDDINGS)
                .flatMap(model -> {
                    long estimated = estimateInput(request.input());
                    boolean free = model.isFree() || model.getMultiplier() <= 0;
                    return billingClient.reserve(requestId, user.userId(),
                                    free ? 0 : Math.round(estimated * model.getMultiplier()),
                                    model.getId(), free)
                            .flatMap(reservation -> embeddingFactory.get(model)
                                    .embed(new EmbeddingRequest(request.input(), model.getUpstreamModel()), model)
                                    .flatMap(result -> {
                                        long charged = free ? 0 : (long) Math.ceil(
                                                result.promptTokens() * model.getMultiplier());
                                        return settle(requestId, result.promptTokens(), 0, charged,
                                                model.getId(), started, "COMPLETED")
                                                .map(settle -> toEmbeddingResponse(result, model.getId()));
                                    })
                                    .onErrorResume(ex -> billingClient.release(requestId).then(Mono.error(ex))));
                });
    }

    public Mono<ImageResponse> images(UserContext user, UUID requestId, ImageApiRequest request) {
        long started = System.nanoTime();
        return modelCatalogService.require(request.model(), Capability.IMAGE)
                .flatMap(model -> {
                    int count = request.n() == null ? 1 : Math.max(1, Math.min(request.n(), 4));
                    long estimated = 1000L * count;
                    boolean free = model.isFree() || model.getMultiplier() <= 0;
                    return billingClient.reserve(requestId, user.userId(),
                                    free ? 0 : Math.round(estimated * model.getMultiplier()),
                                    model.getId(), free)
                            .flatMap(reservation -> imageFactory.get(model)
                                    .generate(new ImageRequest(request.prompt(), count,
                                            request.size(), model.getUpstreamModel()), model)
                                    .flatMap(result -> {
                                        long charged = free ? 0 : (long) Math.ceil(
                                                estimated * model.getMultiplier());
                                        return settle(requestId, estimated, 0, charged,
                                                model.getId(), started, "COMPLETED")
                                                .map(settle -> toImageResponse(result));
                                    })
                                    .onErrorResume(ex -> billingClient.release(requestId).then(Mono.error(ex))));
                });
    }

    private Mono<SettleResponse> settle(UUID requestId, long promptTokens, long completionTokens,
                                        long charged, String modelId, long startedNanos, String status) {
        long latency = Math.max(0, (System.nanoTime() - startedNanos) / 1_000_000);
        return billingClient.settle(requestId, new SettleRequest(
                        promptTokens, completionTokens, charged, modelId, latency, status))
                .doOnNext(ignored -> meterRegistry.counter("nexus_ai_requests_total",
                        "model", modelId, "status", status).increment())
                .onErrorResume(ex -> {
                    log.warn("Billing settle failed for media request {}: {}", requestId, ex.getMessage());
                    return Mono.just(new SettleResponse(0, 0, 0));
                });
    }

    private Mono<byte[]> readFile(FilePart file) {
        int maxBytes = (int) Math.min(properties.getMaxAudioBytes(), Integer.MAX_VALUE);
        return DataBufferUtils.join(file.content(), maxBytes)
                .map(buffer -> {
                    byte[] bytes = new byte[buffer.readableByteCount()];
                    buffer.read(bytes);
                    DataBufferUtils.release(buffer);
                    return bytes;
                })
                .switchIfEmpty(Mono.error(new InvalidRequestException("Uploaded file is empty")));
    }

    private String contentType(FilePart file) {
        MediaType mediaType = file.headers().getContentType();
        return mediaType == null ? "application/octet-stream" : mediaType.toString();
    }

    private long estimateInput(Object input) {
        if (input instanceof List<?> list) {
            return list.stream().mapToLong(item -> tokenEstimator.estimateText(String.valueOf(item))).sum();
        }
        return tokenEstimator.estimateText(String.valueOf(input));
    }

    private EmbeddingResponse toEmbeddingResponse(EmbeddingResult result, String model) {
        List<EmbeddingResponse.EmbeddingData> data = new ArrayList<>();
        for (int i = 0; i < result.embeddings().size(); i++) {
            data.add(new EmbeddingResponse.EmbeddingData("embedding", i, result.embeddings().get(i)));
        }
        return new EmbeddingResponse("list", data, model,
                new EmbeddingResponse.Usage(result.promptTokens(), result.promptTokens()));
    }

    private ImageResponse toImageResponse(ImageResult result) {
        List<ImageResponse.ImageData> data = result.base64Images().stream()
                .map(base64 -> new ImageResponse.ImageData(base64, null, null))
                .toList();
        return new ImageResponse(System.currentTimeMillis() / 1000, data);
    }
}
