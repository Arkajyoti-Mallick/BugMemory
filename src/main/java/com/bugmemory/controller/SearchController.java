package com.bugmemory.controller;

import com.bugmemory.dto.SearchRequest;
import com.bugmemory.dto.SearchResponse;
import com.bugmemory.service.SearchService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/search")
public class SearchController {

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    @PostMapping
    public ResponseEntity<SearchResponse> search(@Valid @RequestBody SearchRequest request) {
        return ResponseEntity.ok(searchService.search(request));
    }

    @GetMapping
    public ResponseEntity<SearchResponse> searchByQuery(
            @RequestParam String query,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String framework,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) Boolean resolvedOnly,
            @RequestParam(defaultValue = "10") Integer limit
    ) {
        SearchRequest request = new SearchRequest();
        request.setQuery(query);
        request.setLanguage(language);
        request.setFramework(framework);
        request.setTag(tag);
        request.setResolvedOnly(resolvedOnly);
        request.setLimit(limit);
        return ResponseEntity.ok(searchService.search(request));
    }

    @GetMapping("/similar/{errorId}")
    public ResponseEntity<SearchResponse> findSimilar(
            @PathVariable Long errorId,
            @RequestParam(defaultValue = "5") int limit
    ) {
        return ResponseEntity.ok(searchService.findSimilarErrors(errorId, limit));
    }
}
