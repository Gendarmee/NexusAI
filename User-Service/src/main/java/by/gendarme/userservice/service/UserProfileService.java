package by.gendarme.userservice.service;

import by.gendarme.shared.security.Roles;
import by.gendarme.userservice.dto.UpdateProfileRequest;
import by.gendarme.userservice.entity.UserProfileEntity;
import by.gendarme.userservice.exception.NotFoundException;
import by.gendarme.userservice.repository.UserProfileRepository;
import by.gendarme.userservice.security.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserProfileService {

    private final UserProfileRepository userProfileRepository;
    private final UserEventPublisher eventPublisher;

    @Transactional
    public UserProfileEntity ensureProfile(UserContext context) {
        UserProfileEntity profile = userProfileRepository.findById(context.userId())
                .orElseGet(() -> newProfile(context));

        boolean created = profile.getCreatedAt() == null;
        boolean changed = false;

        if (context.email() != null && !context.email().isBlank()
                && !context.email().equalsIgnoreCase(profile.getEmail())) {
            profile.setEmail(context.email().trim().toLowerCase(Locale.ROOT));
            changed = true;
        }
        if (context.displayName() != null && !context.displayName().isBlank()
                && !context.displayName().equals(profile.getDisplayName())) {
            profile.setDisplayName(context.displayName().trim());
            changed = true;
        }
        String roles = normalizeRoles(context.roles());
        if (!roles.equals(profile.getRoles())) {
            profile.setRoles(roles);
            changed = true;
        }
        profile.setLastSeenAt(Instant.now());

        UserProfileEntity saved = userProfileRepository.save(profile);
        if (created || !saved.isProvisioned()) {
            publishAfterCommit(saved.getId());
        } else if (changed) {
            log.debug("Profile {} updated", saved.getId());
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public UserProfileEntity getRequired(UUID userId) {
        return userProfileRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User profile not found: " + userId));
    }

    @Transactional
    public UserProfileEntity updateProfile(UUID userId, UpdateProfileRequest request) {
        UserProfileEntity profile = getRequired(userId);
        if (request.displayName() != null && !request.displayName().isBlank()) {
            profile.setDisplayName(request.displayName().trim());
        }
        if (request.avatarUrl() != null) {
            profile.setAvatarUrl(request.avatarUrl().isBlank() ? null : request.avatarUrl().trim());
        }
        if (request.locale() != null && !request.locale().isBlank()) {
            profile.setLocale(request.locale().trim());
        }
        if (request.timezone() != null && !request.timezone().isBlank()) {
            profile.setTimezone(request.timezone().trim());
        }
        return userProfileRepository.save(profile);
    }

    @Transactional(readOnly = true)
    public Page<UserProfileEntity> list(String query, Pageable pageable) {
        if (query == null || query.isBlank()) {
            return userProfileRepository.findAll(pageable);
        }
        return userProfileRepository.search(query.trim(), pageable);
    }

    @Transactional
    public UserProfileEntity updateRoles(UUID userId, Set<String> roles) {
        UserProfileEntity profile = getRequired(userId);
        profile.setRoles(normalizeRoles(roles));
        return userProfileRepository.save(profile);
    }

    @Transactional(readOnly = true)
    public long totalUsers() {
        return userProfileRepository.count();
    }

    private UserProfileEntity newProfile(UserContext context) {
        String email = context.email() == null || context.email().isBlank()
                ? context.userId() + "@keycloak.local"
                : context.email().trim().toLowerCase(Locale.ROOT);
        String displayName = context.displayName();
        if (displayName == null || displayName.isBlank()) {
            displayName = email.substring(0, email.indexOf('@'));
        }
        return UserProfileEntity.builder()
                .id(context.userId())
                .email(email)
                .displayName(displayName)
                .locale("ru")
                .timezone("Europe/Moscow")
                .roles(normalizeRoles(context.roles()))
                .active(true)
                .provisioned(false)
                .build();
    }

    private String normalizeRoles(Set<String> roles) {
        Set<String> normalized = (roles == null ? Set.<String>of() : roles).stream()
                .filter(role -> role != null && !role.isBlank())
                .map(role -> role.startsWith("ROLE_") ? role.substring(5) : role)
                .map(role -> role.toUpperCase(Locale.ROOT))
                .filter(role -> role.equals(Roles.USER) || role.equals(Roles.ADMIN))
                .collect(Collectors.toCollection(TreeSet::new));
        if (normalized.isEmpty()) {
            normalized.add(Roles.USER);
        }
        return String.join(",", normalized);
    }

    private void publishAfterCommit(UUID userId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    eventPublisher.publish(userId);
                }
            });
        } else {
            eventPublisher.publish(userId);
        }
    }
}
