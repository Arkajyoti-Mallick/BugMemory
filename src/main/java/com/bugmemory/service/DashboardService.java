package com.bugmemory.service;

import com.bugmemory.dto.ErrorResponse;
import com.bugmemory.entity.ErrorRecord;
import com.bugmemory.repository.ErrorRepository;
import com.bugmemory.repository.SolutionRepository;
import com.bugmemory.repository.TagRepository;
import com.bugmemory.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private final ErrorRepository errorRepository;
    private final SolutionRepository solutionRepository;
    private final TagRepository tagRepository;
    private final UserRepository userRepository;

    public DashboardService(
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

    @Transactional(readOnly = true)
    public Map<String, Object> getDashboardSummary() {
        long totalErrors = errorRepository.count();
        long resolvedErrors = errorRepository.countByResolved(true);
        long unresolvedErrors = errorRepository.countByResolved(false);
        double resolutionRate = totalErrors == 0 ? 0.0
                : Math.round((resolvedErrors * 10000.0) / totalErrors) / 100.0;

        long totalOccurrences = errorRepository.sumOccurrenceCount();
        long totalSolutions = solutionRepository.count();
        long verifiedSolutions = solutionRepository.countByVerifiedTrue();
        long totalUsers = userRepository.count();

        Map<String, Long> byLanguage = toCountMap(errorRepository.countByLanguage());
        Map<String, Long> bySeverity = toCountMap(errorRepository.countBySeverity());

        List<Map<String, Object>> topTags = tagRepository.findTopTagUsageCounts().stream()
                .limit(10)
                .map(row -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("tag", row[0]);
                    item.put("count", ((Number) row[1]).longValue());
                    return item;
                })
                .toList();

        List<ErrorRecord> allErrors = errorRepository.findAllWithDetails();

        List<ErrorResponse> topFrequentErrors = allErrors.stream()
                .sorted(Comparator.comparingInt(ErrorRecord::getOccurrenceCount).reversed())
                .limit(5)
                .map(ErrorResponse::from)
                .toList();

        List<ErrorResponse> recentErrors = allErrors.stream()
                .limit(5)
                .map(ErrorResponse::from)
                .toList();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalErrors", totalErrors);
        summary.put("resolvedErrors", resolvedErrors);
        summary.put("unresolvedErrors", unresolvedErrors);
        summary.put("resolutionRatePercent", resolutionRate);
        summary.put("totalOccurrences", totalOccurrences);
        summary.put("totalSolutions", totalSolutions);
        summary.put("verifiedSolutions", verifiedSolutions);
        summary.put("totalUsers", totalUsers);
        summary.put("errorsByLanguage", byLanguage);
        summary.put("errorsBySeverity", bySeverity);
        summary.put("topTags", topTags);
        summary.put("topFrequentErrors", topFrequentErrors);
        summary.put("recentErrors", recentErrors);
        return summary;
    }

    private Map<String, Long> toCountMap(List<Object[]> rows) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (Object[] row : rows) {
            if (row[0] != null) {
                map.put(row[0].toString(), ((Number) row[1]).longValue());
            }
        }
        return map;
    }
}
