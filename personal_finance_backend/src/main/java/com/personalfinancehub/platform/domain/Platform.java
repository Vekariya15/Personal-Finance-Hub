package com.personalfinancehub.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "platforms")
public class Platform {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 32)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private PlatformKind kind;

    @Column(name = "supports_equity", nullable = false)
    private boolean supportsEquity;

    @Column(name = "supports_mf", nullable = false)
    private boolean supportsMf;

    @Column(name = "supports_crypto", nullable = false)
    private boolean supportsCrypto;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Platform() {}

    public Platform(
            UUID userId,
            String code,
            String name,
            PlatformKind kind,
            boolean supportsEquity,
            boolean supportsMf,
            boolean supportsCrypto) {
        this.userId = userId;
        this.code = code;
        this.name = name;
        this.kind = kind;
        this.supportsEquity = supportsEquity;
        this.supportsMf = supportsMf;
        this.supportsCrypto = supportsCrypto;
        this.active = true;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public void update(
            String name,
            PlatformKind kind,
            Boolean supportsEquity,
            Boolean supportsMf,
            Boolean supportsCrypto,
            Boolean active) {
        if (name != null) {
            this.name = name;
        }
        if (kind != null) {
            this.kind = kind;
        }
        if (supportsEquity != null) {
            this.supportsEquity = supportsEquity;
        }
        if (supportsMf != null) {
            this.supportsMf = supportsMf;
        }
        if (supportsCrypto != null) {
            this.supportsCrypto = supportsCrypto;
        }
        if (active != null) {
            this.active = active;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public PlatformKind getKind() {
        return kind;
    }

    public boolean isSupportsEquity() {
        return supportsEquity;
    }

    public boolean isSupportsMf() {
        return supportsMf;
    }

    public boolean isSupportsCrypto() {
        return supportsCrypto;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
