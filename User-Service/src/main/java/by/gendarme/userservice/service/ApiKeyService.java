package by.gendarme.userservice.service;

import by.gendarme.userservice.dto.ApiKeyResponse;
import by.gendarme.userservice.dto.ApiKeyValidationResponse;
import by.gendarme.userservice.dto.CreatedApiKeyResponse;
import by.gendarme.userservice.entity.ApiKeyEntity;
import by.gendarme.userservice.entity.UserProfileEntity;
import by.gendarme.userservice.exception.NotFoundException;
import by.gendarme.userservice.repository.ApiKeyRepository;
import by.gendarme.userservice.repository.UserProfileRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ApiKeyService {

    private static final String PREFIX = "nx_";
    private static final int PREFIX_LENGTH = 12;
    private static final int MAX_ACTIVE_KEYS = 20;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final ApiKeyRepository apiKeyRepository;
    private final UserProfileRepository userProfileRepository;
    private final byte[] pepper;

    public ApiKeyService(ApiKeyRepository apiKeyRepository,
                         UserProfileRepository userProfileRepository,
                         @Value("${nexus.api-key.pepper}") String pepper) {
        this.apiKeyRepository = apiKeyRepository;
        this.userProfileRepository = userProfileRepository;
        this.pepper = pepper.getBytes(StandardCharsets.UTF_8);
    }

    @Transactional
    public CreatedApiKeyResponse create(UUID userId, String name) {
        userProfileRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User profile not found: " + userId));

        long activeKeys = apiKeyRepository.countByUserIdAndRevokedAtIsNull(userId);
        if (activeKeys >= MAX_ACTIVE_KEYS) {
            throw new IllegalArgumentException("API key limit reached (" + MAX_ACTIVE_KEYS + ")");
        }

        String fullKey = generateKey();
        String prefix = fullKey.substring(0, PREFIX_LENGTH);
        String last4 = fullKey.substring(fullKey.length() - 4);

        ApiKeyEntity entity = ApiKeyEntity.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .name(name.trim())
                .prefix(prefix)
                .keyHash(hash(fullKey))
                .last4(last4)
                .build();
        ApiKeyEntity saved = apiKeyRepository.save(entity);

        return new CreatedApiKeyResponse(
                saved.getId(),
                saved.getName(),
                fullKey,
                saved.getPrefix(),
                saved.getLast4(),
                saved.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<ApiKeyResponse> list(UUID userId) {
        return apiKeyRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(ApiKeyResponse::from)
                .toList();
    }

    @Transactional
    public void revoke(UUID userId, UUID keyId) {
        ApiKeyEntity entity = apiKeyRepository.findByIdAndUserId(keyId, userId)
                .orElseThrow(() -> new NotFoundException("API key not found: " + keyId));
        if (entity.getRevokedAt() == null) {
            entity.setRevokedAt(Instant.now());
            apiKeyRepository.save(entity);
        }
    }

    @Transactional
    public ApiKeyValidationResponse validate(String rawKey) {
        if (rawKey == null || !rawKey.startsWith(PREFIX) || rawKey.length() < 20) {
            return ApiKeyValidationResponse.invalid();
        }

        String prefix = rawKey.substring(0, PREFIX_LENGTH);
        String candidateHash = hash(rawKey);
        List<ApiKeyEntity> candidates = apiKeyRepository.findByPrefix(prefix);
        Optional<ApiKeyEntity> match = candidates.stream()
                .filter(key -> constantTimeEquals(key.getKeyHash(), candidateHash))
                .findFirst();

        if (match.isEmpty()) {
            return ApiKeyValidationResponse.invalid();
        }

        ApiKeyEntity key = match.get();
        Instant now = Instant.now();
        if (key.getRevokedAt() != null || (key.getExpiresAt() != null && key.getExpiresAt().isBefore(now))) {
            return ApiKeyValidationResponse.invalid();
        }

        Optional<UserProfileEntity> profile = userProfileRepository.findById(key.getUserId())
                .filter(UserProfileEntity::isActive);
        if (profile.isEmpty()) {
            return ApiKeyValidationResponse.invalid();
        }

        key.setLastUsedAt(now);
        apiKeyRepository.save(key);

        Set<String> roles = Arrays.stream(profile.get().getRoles().split(","))
                .map(String::trim)
                .filter(role -> !role.isEmpty())
                .collect(Collectors.toSet());

        return new ApiKeyValidationResponse(
                true,
                profile.get().getId(),
                key.getId(),
                profile.get().getEmail(),
                profile.get().getDisplayName(),
                roles
        );
    }

    private String generateKey() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String key) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(pepper, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(key.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to hash API key", ex);
        }
    }

    private boolean constantTimeEquals(String left, String right) {
        if (left == null || right == null) {
            return false;
        }
        return MessageDigest.isEqual(
                left.getBytes(StandardCharsets.UTF_8),
                right.getBytes(StandardCharsets.UTF_8)
        );
    }
}
