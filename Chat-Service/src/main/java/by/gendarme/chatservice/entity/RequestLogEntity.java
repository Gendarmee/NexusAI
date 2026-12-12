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
@Table(value = "request_logs", schema = "chat_service")
public class RequestLogEntity {

    @Id
    @Column("id")
    private UUID id;

    @Column("request_id")
    private UUID requestId;

    @Column("user_id")
    private UUID userId;

    @Column("model")
    private String model;

    @Column("provider")
    private String provider;

    @Builder.Default
    @Column("prompt_tokens")
    private long promptTokens = 0;

    @Builder.Default
    @Column("completion_tokens")
    private long completionTokens = 0;

    @Builder.Default
    @Column("charged_tokens")
    private long chargedTokens = 0;

    @Column("latency_ms")
    private Long latencyMs;

    @Column("status")
    private String status;

    @Column("error_code")
    private String errorCode;

    @Builder.Default
    @Column("created_at")
    private Instant createdAt = Instant.now();
}
