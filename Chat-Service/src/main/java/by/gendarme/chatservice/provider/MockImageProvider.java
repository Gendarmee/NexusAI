package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.util.MockImageGenerator;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Component
public class MockImageProvider implements ImageProvider {

    @Override
    public String provider() {
        return "MOCK";
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public Mono<ImageResult> generate(ImageRequest request, ModelEntity model) {
        return Mono.fromSupplier(() -> {
            int count = Math.max(1, Math.min(request.n(), 4));
            int size = parseSize(request.size());
            List<String> images = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                images.add(MockImageGenerator.placeholderPngBase64(request.prompt() + "#" + i, size));
            }
            return new ImageResult(images);
        }).delayElement(Duration.ofMillis(300));
    }

    private int parseSize(String size) {
        if (size == null || size.isBlank()) {
            return 512;
        }
        String[] parts = size.split("x");
        try {
            return Integer.parseInt(parts[0]);
        } catch (NumberFormatException ex) {
            return 512;
        }
    }
}
