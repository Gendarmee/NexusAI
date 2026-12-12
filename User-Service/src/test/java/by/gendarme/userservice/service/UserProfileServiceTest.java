package by.gendarme.userservice.service;

import by.gendarme.userservice.dto.UpdateProfileRequest;
import by.gendarme.userservice.entity.UserProfileEntity;
import by.gendarme.userservice.repository.UserProfileRepository;
import by.gendarme.userservice.security.UserContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserEventPublisher eventPublisher;

    private UserProfileService service;

    @BeforeEach
    void setUp() {
        service = new UserProfileService(userProfileRepository, eventPublisher);
    }

    @Test
    void createsProfileOnFirstLoginAndPublishesEvent() {
        UUID userId = UUID.randomUUID();
        UserContext context = new UserContext(userId, "Demo@Nexus.local", "Demo", Set.of("USER", "ADMIN"));
        when(userProfileRepository.findById(userId)).thenReturn(Optional.empty());
        when(userProfileRepository.save(any(UserProfileEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserProfileEntity profile = service.ensureProfile(context);

        assertThat(profile.getId()).isEqualTo(userId);
        assertThat(profile.getEmail()).isEqualTo("demo@nexus.local");
        assertThat(profile.getDisplayName()).isEqualTo("Demo");
        assertThat(profile.getRoles()).isEqualTo("ADMIN,USER");
        assertThat(profile.isActive()).isTrue();
        verify(eventPublisher).publish(userId);
    }

    @Test
    void updatesProfileFields() {
        UUID userId = UUID.randomUUID();
        UserProfileEntity existing = UserProfileEntity.builder()
                .id(userId)
                .email("demo@nexus.local")
                .displayName("Old")
                .roles("USER")
                .active(true)
                .provisioned(true)
                .build();
        when(userProfileRepository.findById(userId)).thenReturn(Optional.of(existing));
        when(userProfileRepository.save(any(UserProfileEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserProfileEntity updated = service.updateProfile(userId,
                new UpdateProfileRequest("New name", "https://example.com/a.png", "en", "UTC"));

        assertThat(updated.getDisplayName()).isEqualTo("New name");
        assertThat(updated.getAvatarUrl()).isEqualTo("https://example.com/a.png");
        assertThat(updated.getLocale()).isEqualTo("en");
        assertThat(updated.getTimezone()).isEqualTo("UTC");
    }
}
