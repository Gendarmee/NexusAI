package by.gendarme.userservice.repository;

import by.gendarme.userservice.entity.UserProfileEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserProfileRepository extends JpaRepository<UserProfileEntity, UUID> {

    Optional<UserProfileEntity> findByEmailIgnoreCase(String email);

    @Query("""
            select u from UserProfileEntity u
            where lower(u.email) like lower(concat('%', :query, '%'))
               or lower(u.displayName) like lower(concat('%', :query, '%'))
            """)
    Page<UserProfileEntity> search(@Param("query") String query, Pageable pageable);

    List<UserProfileEntity> findTop50ByProvisionedFalseOrderByCreatedAtAsc();

    @Modifying
    @Query("update UserProfileEntity u set u.provisioned = true where u.id = :id")
    int markProvisioned(@Param("id") UUID id);
}
