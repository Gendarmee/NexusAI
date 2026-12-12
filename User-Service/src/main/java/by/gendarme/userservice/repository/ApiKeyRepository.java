package by.gendarme.userservice.repository;

import by.gendarme.userservice.entity.ApiKeyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApiKeyRepository extends JpaRepository<ApiKeyEntity, UUID> {

    List<ApiKeyEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<ApiKeyEntity> findByIdAndUserId(UUID id, UUID userId);

    List<ApiKeyEntity> findByPrefix(String prefix);

    long countByUserIdAndRevokedAtIsNull(UUID userId);
}
