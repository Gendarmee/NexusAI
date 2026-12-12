package by.gendarme.chatservice.provider;

import java.util.List;

public record EmbeddingResult(List<List<Double>> embeddings, long promptTokens) {
}
