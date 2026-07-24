package it.gilberto.filedepot.storage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface EntryPositionRepository extends JpaRepository<EntryPosition, UUID> {

    List<EntryPosition> findByEntryIdIn(Collection<UUID> entryIds);

    List<EntryPosition> findByParentIdIsNullAndOwnerUsername(String ownerUsername);

    List<EntryPosition> findByParentIdAndOwnerUsername(UUID parentId, String ownerUsername);

    @Modifying
    @Query("update EntryPosition position set position.ownerUsername = :newUsername where lower(position.ownerUsername) = lower(:oldUsername)")
    int renameOwner(@Param("oldUsername") String oldUsername, @Param("newUsername") String newUsername);

    @Modifying
    @Query("delete from EntryPosition position where lower(position.ownerUsername) = lower(:username)")
    int deleteByOwner(@Param("username") String username);
}
