package by.gendarme.chatservice.service;

import by.gendarme.chatservice.dto.ChatMessageDto;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TokenEstimatorTest {

    private final TokenEstimator estimator = new TokenEstimator();

    @Test
    void cyrillicCostsMoreThanLatinForTheSameLength() {
        String latin = "hello world this is a test message";
        String cyrillic = "привет мир это тестовое сообщение";

        assertThat(estimator.estimateText(cyrillic))
                .isGreaterThan(estimator.estimateText(latin));
    }

    @Test
    void countsMessagesAndMultimodalTextParts() {
        List<ChatMessageDto> messages = List.of(
                new ChatMessageDto("system", "You are a helpful assistant", null, null),
                new ChatMessageDto("user", List.of(
                        java.util.Map.of("type", "text", "text", "Describe this image"),
                        java.util.Map.of("type", "image_url", "image_url", "data:image/png;base64,xxx")
                ), null, null)
        );

        assertThat(estimator.estimateMessages(messages)).isGreaterThan(10);
    }

    @Test
    void emptyTextIsZero() {
        assertThat(estimator.estimateText("")).isZero();
        assertThat(estimator.estimateText(null)).isZero();
    }
}
