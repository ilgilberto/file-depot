package it.gilberto.filedepot.storage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface FileEntryRepository extends JpaRepository<FileEntry, UUID> {

    List<FileEntry> findByParentIdIsNullAndOwnerUsername(String ownerUsername);

    List<FileEntry> findByParentIdAndOwnerUsername(UUID parentId, String ownerUsername);

    List<FileEntry> findByParentIdIsNull();

    List<FileEntry> findByParentId(UUID parentId);

    List<FileEntry> findByOwnerUsername(String ownerUsername);

    @Modifying
    @Query("update FileEntry entry set entry.ownerUsername = :newUsername where lower(entry.ownerUsername) = lower(:oldUsername)")
    int renameOwner(@Param("oldUsername") String oldUsername, @Param("newUsername") String newUsername);

    boolean existsByOwnerUsernameAndParentIdAndNameIgnoreCase(String ownerUsername, UUID parentId, String name);

    boolean existsByOwnerUsernameAndParentIdIsNullAndNameIgnoreCase(String ownerUsername, String name);
}
