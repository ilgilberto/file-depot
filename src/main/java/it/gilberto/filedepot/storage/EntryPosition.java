package it.gilberto.filedepot.storage;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "entry_positions", indexes = {
        @Index(name = "idx_position_parent_owner", columnList = "parent_id,owner_username,position_index")
})
public class EntryPosition {

    @Id
    @Column(name = "entry_id", nullable = false)
    private UUID entryId;

    @Column(name = "parent_id")
    private UUID parentId;

    @Column(name = "owner_username", nullable = false, length = 80)
    private String ownerUsername;

    @Column(name = "position_index", nullable = false)
    private int positionIndex;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected EntryPosition() {
    }

    public EntryPosition(UUID entryId, UUID parentId, String ownerUsername, int positionIndex) {
        this.entryId = entryId;
        this.parentId = parentId;
        this.ownerUsername = ownerUsername;
        this.positionIndex = positionIndex;
    }

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public UUID getEntryId() {
        return entryId;
    }

    public UUID getParentId() {
        return parentId;
    }

    public String getOwnerUsername() {
        return ownerUsername;
    }

    public int getPositionIndex() {
        return positionIndex;
    }

    public void moveTo(UUID parentId, int positionIndex) {
        this.parentId = parentId;
        this.positionIndex = positionIndex;
    }

    public void setPositionIndex(int positionIndex) {
        this.positionIndex = positionIndex;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
