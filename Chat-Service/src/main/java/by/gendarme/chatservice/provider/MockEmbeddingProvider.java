package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.service.TokenEstimator;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Component
public class MockEmbeddingProvider implements EmbeddingProvider {

    private static final int DIMENSIONS = 384;

    private final TokenEstimator tokenEstimator;

    public MockEmbeddingProvider(TokenEstimator tokenEstimator) {
        this.tokenEstimator = tokenEstimator;
    }

    @Override
    public String provider() {
        return "MOCK";
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public Mono<EmbeddingResult> embed(EmbeddingRequest request, ModelEntity model) {
        List<String> inputs = inputs(request.input());
        List<List<Double>> embeddings = new ArrayList<>(inputs.size());
        long tokens = 0;
        for (String input : inputs) {
            tokens += tokenEstimator.estimateText(input);
            embeddings.add(vector(input));
        }
        long promptTokens = tokens;
        return Mono.just(new EmbeddingResult(embeddings, promptTokens));
    }

    private List<String> inputs(Object input) {
        if (input instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of(String.valueOf(input));
    }

    private List<Double> vector(String text) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Random random = new Random(ByteBuffer.wrap(hash).getLong());
            double[] values = new double[DIMENSIONS];
            double norm = 0;
            for (int i = 0; i < DIMENSIONS; i++) {
                values[i] = random.nextGaussian();
                norm += values[i] * values[i];
            }
            norm = Math.sqrt(norm);
            List<Double> result = new ArrayList<>(DIMENSIONS);
            for (double value : values) {
                result.add(Math.round(value / norm * 1_000_000d) / 1_000_000d);
            }
            return result;
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot generate embedding", ex);
        }
    }
}
