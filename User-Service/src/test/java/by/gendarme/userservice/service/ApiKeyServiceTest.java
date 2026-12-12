package by.gendarme.userservice.service;

import by.gendarme.userservice.dto.CreatedApiKeyResponse;
import by.gendarme.userservice.entity.ApiKeyEntity;
import by.gendarme.userservice.entity.UserProfileEntity;
import by.gendarme.userservice.repository.ApiKeyRepository;
import by.gendarme.userservice.repository.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiKeyServiceTest {

    @Mock
    private ApiKeyRepository apiKeyRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    private ApiKeyService service;

    @BeforeEach
    void setUp() {
        service = new ApiKeyService(apiKeyRepository, userProfileRepository, "test-pepper");
    }

    @Test
    void createsHashedKeyAndReturnsSecretOnlyOnce() {
        UUID userId = UUID.randomUUID();
        when(userProfileRepository.findById(userId)).thenReturn(Optional.of(profile(userId)));
        when(apiKeyRepository.countByUserIdAndRevokedAtIsNull(userId)).thenReturn(0L);
        when(apiKeyRepository.save(any(ApiKeyEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CreatedApiKeyResponse created = service.create(userId, "CI");

        assertThat(created.key()).startsWith("nx_").hasSizeGreaterThan(40);
        assertThat(created.prefix()).isEqualTo(created.key().substring(0, 12));
        assertThat(created.last4()).isEqualTo(created.key().substring(created.key().length() - 4));

        ArgumentCaptor<ApiKeyEntity> captor = ArgumentCaptor.forClass(ApiKeyEntity.class);
        verify(apiKeyRepository).save(captor.capture());
        assertThat(captor.getValue().getKeyHash())
                .isNotEqualTo(created.key())
                .hasSize(64);
    }

    @Test
    void validatesKnownKeyAndReturnsProfileRoles() {
        UUID userId = UUID.randomUUID();
        when(userProfileRepository.findById(userId)).thenReturn(Optional.of(profile(userId)));
        when(apiKeyRepository.countByUserIdAndRevokedAtIsNull(userId)).thenReturn(0L);
        when(apiKeyRepository.save(any(ApiKeyEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CreatedApiKeyResponse created = service.create(userId, "CI");
        ArgumentCaptor<ApiKeyEntity> captor = ArgumentCaptor.forClass(ApiKeyEntity.class);
        verify(apiKeyRepository).save(captor.capture());
        ApiKeyEntity stored = captor.getValue();
        when(apiKeyRepository.findByPrefix(stored.getPrefix())).thenReturn(List.of(stored));

        var result = service.validate(created.key());

        assertThat(result.valid()).isTrue();
        assertThat(result.userId()).isEqualTo(userId);
        assertThat(result.roles()).contains("USER", "ADMIN");
    }

    @Test
    void rejectsUnknownKey() {
        var result = service.validate("nx_this-key-does-not-exist");
        assertThat(result.valid()).isFalse();
    }

    private UserProfileEntity profile(UUID userId) {
        return UserProfileEntity.builder()
                .id(userId)
                .email("demo@nexus.local")
                .displayName("Demo")
                .roles("USER,ADMIN")
                .active(true)
                .build();
    }
}
