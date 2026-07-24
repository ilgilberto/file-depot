package it.gilberto.filedepot.storage;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "file_entries", indexes = {
        @Index(name = "idx_file_entry_parent", columnList = "parent_id"),
        @Index(name = "idx_file_entry_owner_parent", columnList = "owner_username,parent_id")
})
public class FileEntry {

    @Id
    private UUID id;

    @Column(name = "parent_id")
    private UUID parentId;

    @Column(name = "owner_username", nullable = false, length = 80)
    private String ownerUsername;

    @Column(nullable = false, length = 180)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private EntryKind kind;

    @Column(name = "storage_key", length = 255)
    private String storageKey;

    @Column(name = "content_type", length = 160)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    protected FileEntry() {
    }

    private FileEntry(UUID parentId, String ownerUsername, String name, EntryKind kind, String storageKey,
                      String contentType, long sizeBytes) {
        this.id = UUID.randomUUID();
        this.parentId = parentId;
        this.ownerUsername = ownerUsername;
        this.name = name;
        this.kind = kind;
        this.storageKey = storageKey;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
    }

    public static FileEntry directory(UUID parentId, String ownerUsername, String name) {
        return new FileEntry(parentId, ownerUsername, name, EntryKind.DIRECTORY, null, null, 0);
    }

    public static FileEntry file(UUID parentId, String ownerUsername, String name, String storageKey,
                                 String contentType, long sizeBytes) {
        return new FileEntry(parentId, ownerUsername, name, EntryKind.FILE, storageKey, contentType, sizeBytes);
    }

    @PrePersist
    void initializeTimestamp() {
        if (uploadedAt == null) {
            uploadedAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getParentId() {
        return parentId;
    }

    public String getOwnerUsername() {
        return ownerUsername;
    }

    public void moveTo(UUID parentId) {
        this.parentId = parentId;
    }

    public String getName() {
        return name;
    }

    public void rename(String name) {
        this.name = name;
    }

    public EntryKind getKind() {
        return kind;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }

    public boolean isDirectory() {
        return kind == EntryKind.DIRECTORY;
    }
}
