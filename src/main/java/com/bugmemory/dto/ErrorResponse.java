package com.bugmemory.dto;

import com.bugmemory.entity.ErrorRecord;
import com.bugmemory.entity.Solution;
import com.bugmemory.entity.Tag;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public class ErrorResponse {

    private Long id;
    private String title;
    private String errorMessage;
    private String stackTrace;
    private String language;
    private String framework;
    private String environment;
    private String severity;
    private boolean resolved;
    private int occurrenceCount;
    private String createdBy;
    private List<String> tags;
    private List<SolutionDto> solutions;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static class SolutionDto {
        private Long id;
        private String description;
        private String codeSnippet;
        private String rootCause;
        private boolean verified;
        private int upvotes;
        private String author;
        private LocalDateTime createdAt;

        public static SolutionDto from(Solution solution) {
            SolutionDto dto = new SolutionDto();
            dto.setId(solution.getId());
            dto.setDescription(solution.getDescription());
            dto.setCodeSnippet(solution.getCodeSnippet());
            dto.setRootCause(solution.getRootCause());
            dto.setVerified(solution.isVerified());
            dto.setUpvotes(solution.getUpvotes());
            dto.setAuthor(solution.getAuthor() != null ? solution.getAuthor().getUsername() : "anonymous");
            dto.setCreatedAt(solution.getCreatedAt());
            return dto;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getCodeSnippet() {
            return codeSnippet;
        }

        public void setCodeSnippet(String codeSnippet) {
            this.codeSnippet = codeSnippet;
        }

        public String getRootCause() {
            return rootCause;
        }

        public void setRootCause(String rootCause) {
            this.rootCause = rootCause;
        }

        public boolean isVerified() {
            return verified;
        }

        public void setVerified(boolean verified) {
            this.verified = verified;
        }

        public int getUpvotes() {
            return upvotes;
        }

        public void setUpvotes(int upvotes) {
            this.upvotes = upvotes;
        }

        public String getAuthor() {
            return author;
        }

        public void setAuthor(String author) {
            this.author = author;
        }

        public LocalDateTime getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(LocalDateTime createdAt) {
            this.createdAt = createdAt;
        }
    }

    public static ErrorResponse from(ErrorRecord record) {
        ErrorResponse response = new ErrorResponse();
        response.setId(record.getId());
        response.setTitle(record.getTitle());
        response.setErrorMessage(record.getErrorMessage());
        response.setStackTrace(record.getStackTrace());
        response.setLanguage(record.getLanguage());
        response.setFramework(record.getFramework());
        response.setEnvironment(record.getEnvironment());
        response.setSeverity(record.getSeverity());
        response.setResolved(record.isResolved());
        response.setOccurrenceCount(record.getOccurrenceCount());
        response.setCreatedBy(record.getCreatedBy() != null ? record.getCreatedBy().getUsername() : "anonymous");
        response.setTags(record.getTags().stream()
                .map(Tag::getName)
                .sorted()
                .toList());
        response.setSolutions(record.getSolutions().stream()
                .sorted(Comparator.comparing(Solution::isVerified).reversed()
                        .thenComparing(Comparator.comparingInt(Solution::getUpvotes).reversed()))
                .map(SolutionDto::from)
                .toList());
        response.setCreatedAt(record.getCreatedAt());
        response.setUpdatedAt(record.getUpdatedAt());
        return response;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getStackTrace() {
        return stackTrace;
    }

    public void setStackTrace(String stackTrace) {
        this.stackTrace = stackTrace;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getFramework() {
        return framework;
    }

    public void setFramework(String framework) {
        this.framework = framework;
    }

    public String getEnvironment() {
        return environment;
    }

    public void setEnvironment(String environment) {
        this.environment = environment;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public boolean isResolved() {
        return resolved;
    }

    public void setResolved(boolean resolved) {
        this.resolved = resolved;
    }

    public int getOccurrenceCount() {
        return occurrenceCount;
    }

    public void setOccurrenceCount(int occurrenceCount) {
        this.occurrenceCount = occurrenceCount;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }

    public List<SolutionDto> getSolutions() {
        return solutions;
    }

    public void setSolutions(List<SolutionDto> solutions) {
        this.solutions = solutions;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
