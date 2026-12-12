package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.dto.ChatMessageDto;
import by.gendarme.chatservice.dto.ProviderChatRequest;
import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.service.TokenEstimator;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MockChatProviderTest {

    private final MockChatProvider provider = new MockChatProvider(new TokenEstimator());

    @Test
    void completesWithLocalDemoResponse() {
        ModelEntity model = ModelEntity.builder().id("nexus/chat").provider("MOCK").build();
        ProviderChatRequest request = new ProviderChatRequest(
                "nexus/chat",
                List.of(new ChatMessageDto("user", "Привет, NexusAI!", null, null)),
                null, null, 256, null, false);

        StepVerifier.create(provider.complete(request, model))
                .assertNext(result -> {
                    assertThat(result.content()).contains("NexusAI");
                    assertThat(result.promptTokens()).isPositive();
                    assertThat(result.completionTokens()).isPositive();
                    assertThat(result.finishReason()).isEqualTo("stop");
                })
                .verifyComplete();
    }
}
