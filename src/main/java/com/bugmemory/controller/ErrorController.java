package com.bugmemory.controller;

import com.bugmemory.dto.ErrorRequest;
import com.bugmemory.dto.ErrorResponse;
import com.bugmemory.service.ErrorService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/errors")
public class ErrorController {

    private final ErrorService errorService;

    public ErrorController(ErrorService errorService) {
        this.errorService = errorService;
    }

    @PostMapping
    public ResponseEntity<ErrorResponse> createError(
            @Valid @RequestBody ErrorRequest request,
            Authentication authentication
    ) {
        String username = authentication != null ? authentication.getName() : null;
        ErrorResponse created = errorService.createError(request, username);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<ErrorResponse>> getAllErrors(
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) Boolean resolved
    ) {
        return ResponseEntity.ok(errorService.getAllErrors(language, tag, resolved));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ErrorResponse> getErrorById(@PathVariable Long id) {
        return ResponseEntity.ok(errorService.getErrorById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ErrorResponse> updateError(
            @PathVariable Long id,
            @Valid @RequestBody ErrorRequest request
    ) {
        return ResponseEntity.ok(errorService.updateError(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteError(@PathVariable Long id) {
        errorService.deleteError(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/occurrences")
    public ResponseEntity<ErrorResponse> incrementOccurrence(@PathVariable Long id) {
        return ResponseEntity.ok(errorService.incrementOccurrence(id));
    }

    @PostMapping("/{id}/solutions")
    public ResponseEntity<ErrorResponse> addSolution(
            @PathVariable Long id,
            @Valid @RequestBody ErrorRequest.SolutionRequest request,
            Authentication authentication
    ) {
        String username = authentication != null ? authentication.getName() : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(errorService.addSolution(id, request, username));
    }

    @PostMapping("/solutions/{solutionId}/upvote")
    public ResponseEntity<ErrorResponse.SolutionDto> upvoteSolution(@PathVariable Long solutionId) {
        return ResponseEntity.ok(errorService.upvoteSolution(solutionId));
    }

    @PatchMapping("/solutions/{solutionId}/verify")
    public ResponseEntity<ErrorResponse.SolutionDto> verifySolution(@PathVariable Long solutionId) {
        return ResponseEntity.ok(errorService.verifySolution(solutionId));
    }
}
