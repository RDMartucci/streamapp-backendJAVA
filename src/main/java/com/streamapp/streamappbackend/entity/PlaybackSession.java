package com.streamapp.streamappbackend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "playback_sessions")
public class PlaybackSession {

    @Id
    @Column(length = 36)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 1024)
    private String path;

    @Column(nullable = false, length = 10)
    private String player;

    @Column(nullable = false)
    private boolean started;

    @Column(name = "position_seconds", nullable = false)
    private long positionSeconds;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public String getPlayer() { return player; }
    public void setPlayer(String player) { this.player = player; }
    public boolean isStarted() { return started; }
    public void setStarted(boolean started) { this.started = started; }
    public long getPositionSeconds() { return positionSeconds; }
    public void setPositionSeconds(long positionSeconds) { this.positionSeconds = positionSeconds; }
    public Instant getUpdatedAt() { return updatedAt; }
}
