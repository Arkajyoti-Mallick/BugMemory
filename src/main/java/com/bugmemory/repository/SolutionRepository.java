package com.bugmemory.repository;

import com.bugmemory.entity.Solution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SolutionRepository extends JpaRepository<Solution, Long> {

    List<Solution> findByErrorRecordIdOrderByVerifiedDescUpvotesDescCreatedAtDesc(Long errorRecordId);

    long countByVerifiedTrue();
}
