package com.bugmemory.repository;

import com.bugmemory.entity.ErrorRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ErrorRepository extends JpaRepository<ErrorRecord, Long> {

    List<ErrorRecord> findAllByOrderByUpdatedAtDesc();

    List<ErrorRecord> findByCreatedByUsernameOrderByUpdatedAtDesc(String username);

    List<ErrorRecord> findByResolvedOrderByUpdatedAtDesc(boolean resolved);

    List<ErrorRecord> findByTagsNameIgnoreCase(String tagName);

    long countByResolved(boolean resolved);

    @Query("SELECT e.language, COUNT(e) FROM ErrorRecord e WHERE e.language IS NOT NULL AND e.language <> '' GROUP BY e.language ORDER BY COUNT(e) DESC")
    List<Object[]> countByLanguage();

    @Query("SELECT e.severity, COUNT(e) FROM ErrorRecord e GROUP BY e.severity")
    List<Object[]> countBySeverity();

    @Query("SELECT COALESCE(SUM(e.occurrenceCount), 0) FROM ErrorRecord e")
    long sumOccurrenceCount();

    @Query("SELECT DISTINCT e FROM ErrorRecord e LEFT JOIN FETCH e.tags LEFT JOIN FETCH e.createdBy WHERE e.id = :id")
    Optional<ErrorRecord> findDetailedById(@Param("id") Long id);

    @Query("SELECT DISTINCT e FROM ErrorRecord e LEFT JOIN FETCH e.tags LEFT JOIN FETCH e.createdBy ORDER BY e.updatedAt DESC")
    List<ErrorRecord> findAllWithDetails();
}
