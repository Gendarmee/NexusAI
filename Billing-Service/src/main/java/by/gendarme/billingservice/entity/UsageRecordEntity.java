package by.gendarme.billingservice.entity;

import by.gendarme.billingservice.entity.enums.UsageStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "usage_records")
public class UsageRecordEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "request_id", nullable = false, unique = true)
    private UUID requestId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "model", nullable = false, length = 120)
    private String model;

    @Builder.Default
    @Column(name = "prompt_tokens", nullable = false)
    private long promptTokens = 0;

    @Builder.Default
    @Column(name = "completion_tokens", nullable = false)
    private long completionTokens = 0;

    @Builder.Default
    @Column(name = "total_tokens", nullable = false)
    private long totalTokens = 0;

    @Builder.Default
    @Column(name = "charged_tokens", nullable = false)
    private long chargedTokens = 0;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private UsageStatus status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
