package com.switchos.user;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    @Query("select u from AppUser u where u.email = ?1 and u.deletedAt is null")
    Optional<AppUser> findLiveByEmail(String email);

    @Query("select u from AppUser u where u.googleSub = ?1 and u.deletedAt is null")
    Optional<AppUser> findLiveByGoogleSub(String googleSub);

    @Query("select u from AppUser u where u.id = ?1 and u.deletedAt is null")
    Optional<AppUser> findLive(UUID id);
}
