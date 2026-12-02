package com.bugmemory.service;

import com.bugmemory.dto.ErrorResponse;
import com.bugmemory.dto.SearchRequest;
import com.bugmemory.dto.SearchResponse;
import com.bugmemory.entity.ErrorRecord;
import com.bugmemory.repository.ErrorRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SearchService {

    private final ErrorRepository errorRepository;
    private final TfIdfService tfIdfService;

    public SearchService(ErrorRepository errorRepository, TfIdfService tfIdfService) {
        this.errorRepository = errorRepository;
        this.tfIdfService = tfIdfService;
    }

    @Transactional(readOnly = true)
    public SearchResponse search(SearchRequest request) {
        if (request.getQuery() == null || request.getQuery().isBlank()) {
            throw new IllegalArgumentException("Search query must not be blank");
        }
        long startTime = System.currentTimeMillis();

        List<ErrorRecord> corpus = errorRepository.findAllWithDetails();
        List<ErrorRecord> candidates = corpus.stream()
                .filter(e -> request.getLanguage() == null || request.getLanguage().isBlank()
                        || (e.getLanguage() != null && e.getLanguage().equalsIgnoreCase(request.getLanguage())))
                .filter(e -> request.getFramework() == null || request.getFramework().isBlank()
                        || (e.getFramework() != null && e.getFramework().equalsIgnoreCase(request.getFramework())))
                .filter(e -> request.getTag() == null || request.getTag().isBlank()
                        || e.getTags().stream().anyMatch(t -> t.getName().equalsIgnoreCase(request.getTag())))
                .filter(e -> request.getResolvedOnly() == null || !request.getResolvedOnly() || e.isResolved())
                .toList();

        double minScore = request.getMinScore() != null ? request.getMinScore() : 0.01;
        int limit = request.getLimit() != null ? Math.min(Math.max(request.getLimit(), 1), 50) : 10;

        List<TfIdfService.ScoredError> ranked = tfIdfService.rankErrors(
                request.getQuery(),
                corpus,
                candidates,
                minScore,
                limit
        );

        List<SearchResponse.SearchResultItem> items = ranked.stream()
                .map(scored -> new SearchResponse.SearchResultItem(
                        ErrorResponse.from(scored.getErrorRecord()),
                        scored.getScore(),
                        scored.getMatchedTerms()
                ))
                .toList();

        long elapsed = System.currentTimeMillis() - startTime;
        return new SearchResponse(request.getQuery(), items.size(), elapsed, items);
    }

    @Transactional(readOnly = true)
    public SearchResponse findSimilarErrors(Long errorId, int limit) {
        long startTime = System.currentTimeMillis();

        ErrorRecord target = errorRepository.findDetailedById(errorId)
                .orElseThrow(() -> new EntityNotFoundException("Error record not found with id: " + errorId));

        String syntheticQuery = String.join(" ",
                target.getTitle() != null ? target.getTitle() : "",
                target.getErrorMessage() != null ? target.getErrorMessage() : "",
                target.getStackTrace() != null ? target.getStackTrace() : ""
        ).trim();

        List<ErrorRecord> corpus = errorRepository.findAllWithDetails();
        List<ErrorRecord> candidates = corpus.stream()
                .filter(e -> !e.getId().equals(errorId))
                .toList();

        int effectiveLimit = Math.min(Math.max(limit, 1), 50);
        List<TfIdfService.ScoredError> ranked = tfIdfService.rankErrors(
                syntheticQuery,
                corpus,
                candidates,
                0.01,
                effectiveLimit
        );

        List<SearchResponse.SearchResultItem> items = ranked.stream()
                .map(scored -> new SearchResponse.SearchResultItem(
                        ErrorResponse.from(scored.getErrorRecord()),
                        scored.getScore(),
                        scored.getMatchedTerms()
                ))
                .toList();

        long elapsed = System.currentTimeMillis() - startTime;
        return new SearchResponse("similar:error#" + errorId, items.size(), elapsed, items);
    }
}
