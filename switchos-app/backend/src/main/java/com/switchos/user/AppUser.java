package com.switchos.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String email;

    private String name;

    @Column(name = "auth_provider", nullable = false)
    private String authProvider;

    @Column(name = "google_sub")
    private String googleSub;

    @Column(nullable = false)
    private String role = "user";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected AppUser() {
    }

    public static AppUser viaEmail(String email) {
        AppUser user = new AppUser();
        user.email = email;
        user.authProvider = "email";
        return user;
    }

    public static AppUser viaGoogle(String email, String name, String googleSub) {
        AppUser user = new AppUser();
        user.email = email;
        user.name = name;
        user.googleSub = googleSub;
        user.authProvider = "google";
        return user;
    }

    public void linkGoogle(String googleSub, String name) {
        this.googleSub = googleSub;
        if (this.name == null) {
            this.name = name;
        }
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getName() {
        return name;
    }

    public String getRole() {
        return role;
    }

    public boolean isAdmin() {
        return "admin".equals(role);
    }
}
