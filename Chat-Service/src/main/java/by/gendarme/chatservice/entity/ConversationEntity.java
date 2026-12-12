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
@Table(value = "conversations", schema = "chat_service")
public class ConversationEntity {

    @Id
    @Column("id")
    private UUID id;

    @Column("user_id")
    private UUID userId;

    @Column("title")
    private String title;

    @Column("model")
    private String model;

    @Builder.Default
    @Column("archived")
    private boolean archived = false;

    @Builder.Default
    @Column("created_at")
    private Instant createdAt = Instant.now();

    @Builder.Default
    @Column("updated_at")
    private Instant updatedAt = Instant.now();
}
