package by.gendarme.chatservice.provider;

import by.gendarme.chatservice.dto.ChatMessageDto;
import by.gendarme.chatservice.dto.ProviderChatRequest;
import by.gendarme.chatservice.dto.ProviderChatResult;
import by.gendarme.chatservice.dto.ProviderChunk;
import by.gendarme.chatservice.entity.ModelEntity;
import by.gendarme.chatservice.service.TokenEstimator;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Component
public class MockChatProvider implements ChatProvider {

    private final TokenEstimator tokenEstimator;

    public MockChatProvider(TokenEstimator tokenEstimator) {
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
    public Flux<ProviderChunk> stream(ProviderChatRequest request, ModelEntity model) {
        String text = response(request);
        long prompt = tokenEstimator.estimateMessages(request.messages());
        long completion = tokenEstimator.estimateText(text);
        List<String> chunks = chunk(text);
        return Flux.concat(
                Mono.just(new ProviderChunk("assistant", "", null, null, null)),
                Flux.fromIterable(chunks)
                        .delayElements(Duration.ofMillis(18))
                        .map(ProviderChunk::text),
                Mono.just(new ProviderChunk(null, "", "stop", prompt, completion))
        );
    }

    @Override
    public Mono<ProviderChatResult> complete(ProviderChatRequest request, ModelEntity model) {
        String text = response(request);
        long prompt = tokenEstimator.estimateMessages(request.messages());
        long completion = tokenEstimator.estimateText(text);
        return Mono.fromSupplier(() -> new ProviderChatResult(text, prompt, completion, "stop", null))
                .delayElement(Duration.ofMillis(250));
    }

    private String response(ProviderChatRequest request) {
        String last = lastUserText(request.messages());
        boolean russian = last.codePoints().anyMatch(cp -> cp >= 0x0400 && cp <= 0x04FF);
        String snippet = last.length() > 280 ? last.substring(0, 280) + "…" : last;
        if (russian) {
            return """
                    **NexusAI · mock-провайдер**

                    Я получил ваш запрос: «%s»

                    Это локальный демонстрационный ответ. Он работает без внешних API и нужен, чтобы весь продукт — чат, стриминг, баланс и история — можно было проверить сразу после `docker compose up`.

                    Чтобы получить ответ настоящей модели:
                    - добавьте `OPENROUTER_API_KEY` и выберите **Nexus Pro** (`nexus/chat-pro`);
                    - или запустите профиль `local-ai` и выберите **Nexus Local** (`nexus/local`).

                    ```json
                    {"model":"%s","provider":"mock","stream":true}
                    ```
                    """.formatted(snippet, request.model());
        }
        return """
                **NexusAI · mock provider**

                I received your message: "%s"

                This is a local demo response. It requires no external API key and lets you exercise the whole product — chat, streaming, token balance and history — right after `docker compose up`.

                To talk to a real model:
                - set `OPENROUTER_API_KEY` and pick **Nexus Pro** (`nexus/chat-pro`);
                - or start the `local-ai` profile and pick **Nexus Local** (`nexus/local`).

                ```json
                {"model":"%s","provider":"mock","stream":true}
                ```
                """.formatted(snippet, request.model());
    }

    private String lastUserText(List<ChatMessageDto> messages) {
        if (messages == null) {
            return "";
        }
        for (int i = messages.size() - 1; i >= 0; i--) {
            ChatMessageDto message = messages.get(i);
            if ("user".equals(message.role())) {
                return tokenEstimator.contentToText(message.content());
            }
        }
        return "";
    }

    private List<String> chunk(String text) {
        List<String> chunks = new ArrayList<>();
        int index = 0;
        while (index < text.length()) {
            int end = Math.min(index + 18, text.length());
            while (end < text.length() && !Character.isWhitespace(text.charAt(end))) {
                end++;
            }
            chunks.add(text.substring(index, end));
            index = end;
        }
        return chunks;
    }
}
