package com.bugmemory.repository;

import com.bugmemory.entity.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TagRepository extends JpaRepository<Tag, Long> {

    Optional<Tag> findByNameIgnoreCase(String name);

    @Query("SELECT t.name, COUNT(e) FROM ErrorRecord e JOIN e.tags t GROUP BY t.name ORDER BY COUNT(e) DESC")
    List<Object[]> findTopTagUsageCounts();
}
