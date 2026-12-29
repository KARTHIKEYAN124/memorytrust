package com.memorytrust.core.repository;

import com.memorytrust.core.entity.MemoryVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MemoryVersionRepository extends JpaRepository<MemoryVersion, Long> {

    @Query("SELECT mv FROM MemoryVersion mv WHERE mv.memory.id = :memoryId ORDER BY mv.versionNumber DESC")
    List<MemoryVersion> findByMemoryIdOrderByVersionDesc(@Param("memoryId") Long memoryId);

    @Query("SELECT mv FROM MemoryVersion mv WHERE mv.memory.id = :memoryId AND mv.isCurrentVersion = true")
    Optional<MemoryVersion> findCurrentVersion(@Param("memoryId") Long memoryId);

    @Query("SELECT MAX(mv.versionNumber) FROM MemoryVersion mv WHERE mv.memory.id = :memoryId")
    Optional<Integer> getMaxVersionNumber(@Param("memoryId") Long memoryId);
}
