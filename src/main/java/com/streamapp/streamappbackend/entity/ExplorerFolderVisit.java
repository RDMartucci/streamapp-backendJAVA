package com.streamapp.streamappbackend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(name = "explorer_folder_visits", uniqueConstraints = {
        @UniqueConstraint(name = "uq_explorer_folder_visit", columnNames = {"user_id", "folder_path_hash"})
})
public class ExplorerFolderVisit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "root_path", nullable = false, length = 1024)
    private String rootPath;

    @Column(name = "folder_path", nullable = false, length = 1024)
    private String folderPath;

    @Column(name = "folder_path_hash", nullable = false, length = 64)
    private String folderPathHash;

    @Column(name = "last_visited_at", nullable = false)
    private Instant lastVisitedAt;

    @PrePersist
    @PreUpdate
    void updateTimestamp() {
        lastVisitedAt = Instant.now();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getRootPath() { return rootPath; }
    public void setRootPath(String rootPath) { this.rootPath = rootPath; }
    public String getFolderPath() { return folderPath; }
    public void setFolderPath(String folderPath) { this.folderPath = folderPath; }
    public String getFolderPathHash() { return folderPathHash; }
    public void setFolderPathHash(String folderPathHash) { this.folderPathHash = folderPathHash; }
    public Instant getLastVisitedAt() { return lastVisitedAt; }
}
