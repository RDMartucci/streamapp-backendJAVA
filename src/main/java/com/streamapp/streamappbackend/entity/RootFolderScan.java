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
@Table(name = "root_folder_scans", uniqueConstraints = {
        @UniqueConstraint(name = "uq_root_folder_scan", columnNames = {"user_id", "root_path_hash"})
})
public class RootFolderScan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "root_path", nullable = false, length = 1024)
    private String rootPath;

    @Column(name = "root_path_hash", nullable = false, length = 64)
    private String rootPathHash;

    @Column(name = "folder_count", nullable = false)
    private long folderCount;

    @Column(name = "scanned_at", nullable = false)
    private Instant scannedAt;

    @PrePersist
    @PreUpdate
    void updateTimestamp() {
        scannedAt = Instant.now();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getRootPath() { return rootPath; }
    public void setRootPath(String rootPath) { this.rootPath = rootPath; }
    public String getRootPathHash() { return rootPathHash; }
    public void setRootPathHash(String rootPathHash) { this.rootPathHash = rootPathHash; }
    public long getFolderCount() { return folderCount; }
    public void setFolderCount(long folderCount) { this.folderCount = folderCount; }
    public Instant getScannedAt() { return scannedAt; }
}
