package by.gendarme.chatservice.service;

import by.gendarme.chatservice.dto.ChatMessageDto;
import by.gendarme.chatservice.dto.ConversationDetailResponse;
import by.gendarme.chatservice.dto.ConversationResponse;
import by.gendarme.chatservice.dto.CreateConversationRequest;
import by.gendarme.chatservice.dto.MessageResponse;
import by.gendarme.chatservice.entity.ConversationEntity;
import by.gendarme.chatservice.entity.MessageEntity;
import by.gendarme.chatservice.exception.NotFoundException;
import by.gendarme.chatservice.repository.ConversationRepository;
import by.gendarme.chatservice.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final ObjectMapper objectMapper;
    private final R2dbcEntityTemplate entityTemplate;

    public Mono<ConversationResponse> create(UUID userId, CreateConversationRequest request) {
        Instant now = Instant.now();
        ConversationEntity conversation = ConversationEntity.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .title(request.title() == null || request.title().isBlank() ? "New chat" : request.title().trim())
                .model(request.model() == null || request.model().isBlank() ? "nexus/chat" : request.model())
                .createdAt(now)
                .updatedAt(now)
                .build();
        return entityTemplate.insert(ConversationEntity.class).using(conversation)
                .map(ConversationResponse::from);
    }

    public Flux<ConversationResponse> list(UUID userId) {
        return conversationRepository.findByUserIdAndArchivedFalseOrderByUpdatedAtDesc(userId)
                .map(ConversationResponse::from);
    }

    public Mono<ConversationDetailResponse> detail(UUID userId, UUID conversationId) {
        return conversationRepository.findByIdAndUserId(conversationId, userId)
                .switchIfEmpty(Mono.error(new NotFoundException("Conversation not found: " + conversationId)))
                .flatMap(conversation -> messageRepository
                        .findByConversationIdOrderByCreatedAtAsc(conversationId)
                        .map(this::toResponse)
                        .collectList()
                        .map(messages -> new ConversationDetailResponse(
                                ConversationResponse.from(conversation), messages)));
    }

    public Mono<Void> delete(UUID userId, UUID conversationId) {
        return conversationRepository.findByIdAndUserId(conversationId, userId)
                .switchIfEmpty(Mono.error(new NotFoundException("Conversation not found: " + conversationId)))
                .flatMap(conversation -> messageRepository.deleteByConversationId(conversationId)
                        .then(conversationRepository.deleteById(conversationId)));
    }

    public Mono<ConversationEntity> ensure(UUID userId, UUID conversationId, String model, String firstUserText) {
        if (conversationId == null) {
            return Mono.empty();
        }
        return conversationRepository.findByIdAndUserId(conversationId, userId)
                .switchIfEmpty(Mono.error(new NotFoundException("Conversation not found: " + conversationId)))
                .flatMap(conversation -> {
                    if (model != null && !model.isBlank()) {
                        conversation.setModel(model);
                    }
                    if (("New chat".equals(conversation.getTitle()) || conversation.getTitle() == null)
                            && firstUserText != null && !firstUserText.isBlank()) {
                        conversation.setTitle(firstUserText.length() > 80
                                ? firstUserText.substring(0, 80)
                                : firstUserText);
                    }
                    conversation.setUpdatedAt(Instant.now());
                    return conversationRepository.save(conversation);
                });
    }

    public Mono<List<ChatMessageDto>> history(UUID userId, UUID conversationId) {
        if (conversationId == null) {
            return Mono.just(List.of());
        }
        return conversationRepository.findByIdAndUserId(conversationId, userId)
                .switchIfEmpty(Mono.error(new NotFoundException("Conversation not found: " + conversationId)))
                .flatMap(conversation -> messageRepository
                        .findByConversationIdOrderByCreatedAtAsc(conversationId)
                        .map(message -> new ChatMessageDto(
                                message.getRole(),
                                parseContent(message.getContent()),
                                null,
                                null))
                        .collectList());
    }

    public Mono<MessageEntity> saveMessage(UUID conversationId, UUID userId, String role,
                                           Object content, String model,
                                           long promptTokens, long completionTokens, String status) {
        if (conversationId == null) {
            return Mono.empty();
        }
        MessageEntity entity = MessageEntity.builder()
                .id(UUID.randomUUID())
                .conversationId(conversationId)
                .userId(userId)
                .role(role)
                .content(writeContent(content))
                .model(model)
                .promptTokens(promptTokens)
                .completionTokens(completionTokens)
                .status(status)
                .createdAt(Instant.now())
                .build();
        return entityTemplate.insert(MessageEntity.class).using(entity);
    }

    public Mono<Void> touch(UUID conversationId) {
        if (conversationId == null) {
            return Mono.empty();
        }
        return conversationRepository.findById(conversationId)
                .flatMap(conversation -> {
                    conversation.setUpdatedAt(Instant.now());
                    return conversationRepository.save(conversation);
                })
                .then();
    }

    public String writeContent(Object content) {
        try {
            return objectMapper.writeValueAsString(content);
        } catch (Exception ex) {
            return "\"\"";
        }
    }

    public Object parseContent(String content) {
        if (content == null) {
            return "";
        }
        try {
            return objectMapper.readValue(content, Object.class);
        } catch (Exception ex) {
            return content;
        }
    }

    public List<ChatMessageDto> mergeHistory(List<ChatMessageDto> history, List<ChatMessageDto> incoming) {
        List<ChatMessageDto> all = new ArrayList<>(history == null ? List.of() : history);
        if (incoming != null) {
            all.addAll(incoming);
        }
        return all;
    }

    private MessageResponse toResponse(MessageEntity entity) {
        return MessageResponse.from(entity, parseContent(entity.getContent()));
    }
}
