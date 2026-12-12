package by.gendarme.chatservice.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(value = "messages", schema = "chat_service")
public class MessageEntity {

    @Id
    @Column("id")
    private UUID id;

    @Column("conversation_id")
    private UUID conversationId;

    @Column("user_id")
    private UUID userId;

    @Column("role")
    private String role;

    /**
     * JSON-encoded message content: a JSON string for plain text, an array for
     * multimodal content.
     */
    @Column("content")
    private String content;

    @Column("model")
    private String model;

    @Builder.Default
    @Column("prompt_tokens")
    private long promptTokens = 0;

    @Builder.Default
    @Column("completion_tokens")
    private long completionTokens = 0;

    @Builder.Default
    @Column("status")
    private String status = MessageStatus.COMPLETED.name();

    @Builder.Default
    @Column("created_at")
    private Instant createdAt = Instant.now();
}
