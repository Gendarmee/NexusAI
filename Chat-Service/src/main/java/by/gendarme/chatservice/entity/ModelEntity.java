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
import java.util.Arrays;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(value = "models", schema = "chat_service")
public class ModelEntity {

    @Id
    @Column("id")
    private String id;

    @Column("name")
    private String name;

    @Column("description")
    private String description;

    @Column("provider")
    private String provider;

    @Column("upstream_model")
    private String upstreamModel;

    @Column("capabilities")
    private String capabilities;

    @Builder.Default
    @Column("context_length")
    private int contextLength = 0;

    @Builder.Default
    @Column("multiplier")
    private double multiplier = 1.0;

    @Builder.Default
    @Column("free")
    private boolean free = false;

    @Builder.Default
    @Column("enabled")
    private boolean enabled = true;

    @Builder.Default
    @Column("input_price_per_million")
    private double inputPricePerMillion = 0;

    @Builder.Default
    @Column("output_price_per_million")
    private double outputPricePerMillion = 0;

    @Builder.Default
    @Column("sort_order")
    private int sortOrder = 0;

    @Builder.Default
    @Column("created_at")
    private Instant createdAt = Instant.now();

    @Builder.Default
    @Column("updated_at")
    private Instant updatedAt = Instant.now();

    public List<String> capabilityList() {
        if (capabilities == null || capabilities.isBlank()) {
            return List.of();
        }
        return Arrays.stream(capabilities.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .toList();
    }

    public boolean supports(Capability capability) {
        return capabilityList().contains(capability.name());
    }
}
