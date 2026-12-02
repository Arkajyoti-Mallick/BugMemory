package com.bugmemory.service;

import com.bugmemory.dto.ErrorRequest;
import com.bugmemory.dto.ErrorResponse;
import com.bugmemory.entity.ErrorRecord;
import com.bugmemory.entity.Solution;
import com.bugmemory.entity.Tag;
import com.bugmemory.entity.User;
import com.bugmemory.repository.ErrorRepository;
import com.bugmemory.repository.SolutionRepository;
import com.bugmemory.repository.TagRepository;
import com.bugmemory.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class ErrorService {

    private static final Set<String> VALID_SEVERITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");

    private final ErrorRepository errorRepository;
    private final SolutionRepository solutionRepository;
    private final TagRepository tagRepository;
    private final UserRepository userRepository;

    public ErrorService(
            ErrorRepository errorRepository,
            SolutionRepository solutionRepository,
            TagRepository tagRepository,
            UserRepository userRepository
    ) {
        this.errorRepository = errorRepository;
        this.solutionRepository = solutionRepository;
        this.tagRepository = tagRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ErrorResponse createError(ErrorRequest request, String username) {
        ErrorRecord record = new ErrorRecord();
        applyRequestFields(record, request);

        if (username != null) {
            User user = userRepository.findByUsername(username).orElse(null);
            record.setCreatedBy(user);
        }

        if (request.getInitialSolution() != null) {
            Solution solution = buildSolution(request.getInitialSolution(), record.getCreatedBy());
            record.addSolution(solution);
            if (solution.isVerified()) {
                record.setResolved(true);
            }
        }

        ErrorRecord saved = errorRepository.save(record);
        return ErrorResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<ErrorResponse> getAllErrors(String language, String tag, Boolean resolved) {
        return errorRepository.findAllWithDetails().stream()
                .filter(e -> language == null || language.isBlank()
                        || (e.getLanguage() != null && e.getLanguage().equalsIgnoreCase(language)))
                .filter(e -> tag == null || tag.isBlank()
                        || e.getTags().stream().anyMatch(t -> t.getName().equalsIgnoreCase(tag)))
                .filter(e -> resolved == null || e.isResolved() == resolved)
                .map(ErrorResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ErrorResponse getErrorById(Long id) {
        ErrorRecord record = findErrorOrThrow(id);
        return ErrorResponse.from(record);
    }

    @Transactional
    public ErrorResponse updateError(Long id, ErrorRequest request) {
        ErrorRecord record = findErrorOrThrow(id);
        applyRequestFields(record, request);
        ErrorRecord updated = errorRepository.save(record);
        return ErrorResponse.from(updated);
    }

    @Transactional
    public void deleteError(Long id) {
        ErrorRecord record = findErrorOrThrow(id);
        for (Tag existing : new HashSet<>(record.getTags())) {
            existing.getErrors().remove(record);
        }
        record.getTags().clear();
        errorRepository.delete(record);
    }

    @Transactional
    public ErrorResponse incrementOccurrence(Long id) {
        ErrorRecord record = findErrorOrThrow(id);
        record.setOccurrenceCount(record.getOccurrenceCount() + 1);
        return ErrorResponse.from(errorRepository.save(record));
    }

    @Transactional
    public ErrorResponse addSolution(Long errorId, ErrorRequest.SolutionRequest request, String username) {
        ErrorRecord record = findErrorOrThrow(errorId);
        User author = username != null ? userRepository.findByUsername(username).orElse(null) : null;

        Solution solution = buildSolution(request, author);
        record.addSolution(solution);
        if (solution.isVerified()) {
            record.setResolved(true);
        }

        ErrorRecord saved = errorRepository.save(record);
        return ErrorResponse.from(saved);
    }

    @Transactional
    public ErrorResponse.SolutionDto upvoteSolution(Long solutionId) {
        Solution solution = solutionRepository.findById(solutionId)
                .orElseThrow(() -> new EntityNotFoundException("Solution not found with id: " + solutionId));
        solution.setUpvotes(solution.getUpvotes() + 1);
        return ErrorResponse.SolutionDto.from(solutionRepository.save(solution));
    }

    @Transactional
    public ErrorResponse.SolutionDto verifySolution(Long solutionId) {
        Solution solution = solutionRepository.findById(solutionId)
                .orElseThrow(() -> new EntityNotFoundException("Solution not found with id: " + solutionId));
        solution.setVerified(true);
        ErrorRecord parent = solution.getErrorRecord();
        if (parent != null && !parent.isResolved()) {
            parent.setResolved(true);
            errorRepository.save(parent);
        }
        return ErrorResponse.SolutionDto.from(solutionRepository.save(solution));
    }

    private ErrorRecord findErrorOrThrow(Long id) {
        return errorRepository.findDetailedById(id)
                .orElseThrow(() -> new EntityNotFoundException("Error record not found with id: " + id));
    }

    private void applyRequestFields(ErrorRecord record, ErrorRequest request) {
        record.setTitle(request.getTitle().trim());
        record.setErrorMessage(request.getErrorMessage().trim());
        record.setStackTrace(request.getStackTrace());
        record.setLanguage(request.getLanguage());
        record.setFramework(request.getFramework());
        record.setEnvironment(request.getEnvironment());
        record.setSeverity(normalizeSeverity(request.getSeverity()));

        if (request.getResolved() != null) {
            record.setResolved(request.getResolved());
        }

        if (request.getTags() != null) {
            Set<Tag> resolvedTags = new HashSet<>();
            for (String rawTag : request.getTags()) {
                if (rawTag == null || rawTag.isBlank()) {
                    continue;
                }
                String normalized = rawTag.trim().toLowerCase(Locale.ROOT);
                Tag tag = tagRepository.findByNameIgnoreCase(normalized)
                        .orElseGet(() -> tagRepository.save(new Tag(normalized)));
                resolvedTags.add(tag);
            }
            for (Tag existing : new HashSet<>(record.getTags())) {
                existing.getErrors().remove(record);
            }
            record.getTags().clear();
            for (Tag tag : resolvedTags) {
                record.addTag(tag);
            }
        }
    }

    private Solution buildSolution(ErrorRequest.SolutionRequest request, User author) {
        Solution solution = new Solution();
        solution.setDescription(request.getDescription().trim());
        solution.setCodeSnippet(request.getCodeSnippet());
        solution.setRootCause(request.getRootCause());
        solution.setVerified(Boolean.TRUE.equals(request.getVerified()));
        solution.setAuthor(author);
        return solution;
    }

    private String normalizeSeverity(String severity) {
        if (severity == null || severity.isBlank()) {
            return "MEDIUM";
        }
        String upper = severity.trim().toUpperCase(Locale.ROOT);
        if (!VALID_SEVERITIES.contains(upper)) {
            throw new IllegalArgumentException("Invalid severity '" + severity + "'. Allowed values: LOW, MEDIUM, HIGH, CRITICAL");
        }
        return upper;
    }
}
