package com.bugmemory.service;

import com.bugmemory.entity.ErrorRecord;
import com.bugmemory.entity.Tag;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class TfIdfService {

    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-zA-Z0-9]+");
    private static final Pattern CAMEL_CASE_SPLIT = Pattern.compile("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])");

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "by", "for", "from",
            "has", "he", "in", "is", "it", "its", "of", "on", "or", "that",
            "the", "to", "was", "were", "will", "with", "this", "line"
    );

    public static class ScoredError {
        private final ErrorRecord errorRecord;
        private final double score;
        private final List<String> matchedTerms;

        public ScoredError(ErrorRecord errorRecord, double score, List<String> matchedTerms) {
            this.errorRecord = errorRecord;
            this.score = score;
            this.matchedTerms = matchedTerms;
        }

        public ErrorRecord getErrorRecord() {
            return errorRecord;
        }

        public double getScore() {
            return score;
        }

        public List<String> getMatchedTerms() {
            return matchedTerms;
        }
    }

    public List<ScoredError> rankErrors(
            String query,
            List<ErrorRecord> corpus,
            List<ErrorRecord> candidates,
            double minScore,
            int limit
    ) {
        if (query == null || query.isBlank() || corpus.isEmpty() || candidates.isEmpty()) {
            return List.of();
        }

        List<String> queryTokens = tokenize(query);
        if (queryTokens.isEmpty()) {
            return List.of();
        }

        Map<ErrorRecord, List<String>> docTokensMap = new IdentityHashMap<>();
        Map<String, Integer> documentFrequency = new HashMap<>();

        for (ErrorRecord record : corpus) {
            List<String> tokens = tokenizeRecord(record);
            docTokensMap.put(record, tokens);

            Set<String> uniqueTerms = new HashSet<>(tokens);
            for (String term : uniqueTerms) {
                documentFrequency.merge(term, 1, Integer::sum);
            }
        }

        int totalDocs = corpus.size();
        Map<String, Double> queryVector = buildTfIdfVector(queryTokens, documentFrequency, totalDocs);
        if (queryVector.isEmpty()) {
            return List.of();
        }

        List<ScoredError> results = new ArrayList<>();
        for (ErrorRecord candidate : candidates) {
            List<String> docTokens = docTokensMap.getOrDefault(candidate, tokenizeRecord(candidate));
            Map<String, Double> docVector = buildTfIdfVector(docTokens, documentFrequency, totalDocs);

            double similarity = cosineSimilarity(queryVector, docVector);
            if (similarity >= minScore) {
                List<String> matchedTerms = extractMatchedTerms(queryVector, docVector);
                double roundedScore = Math.round(similarity * 10000.0) / 10000.0;
                results.add(new ScoredError(candidate, roundedScore, matchedTerms));
            }
        }

        results.sort(Comparator.comparingDouble(ScoredError::getScore).reversed()
                .thenComparing(se -> se.getErrorRecord().getOccurrenceCount(), Comparator.reverseOrder()));

        int maxResults = limit > 0 ? limit : 10;
        if (results.size() > maxResults) {
            return results.subList(0, maxResults);
        }
        return results;
    }

    public List<String> tokenizeRecord(ErrorRecord record) {
        StringBuilder sb = new StringBuilder();
        if (record.getTitle() != null) {
            sb.append(record.getTitle()).append(' ').append(record.getTitle()).append(' ');
        }
        if (record.getErrorMessage() != null) {
            sb.append(record.getErrorMessage()).append(' ').append(record.getErrorMessage()).append(' ');
        }
        if (record.getStackTrace() != null) {
            sb.append(record.getStackTrace()).append(' ');
        }
        if (record.getLanguage() != null) {
            sb.append(record.getLanguage()).append(' ');
        }
        if (record.getFramework() != null) {
            sb.append(record.getFramework()).append(' ');
        }
        if (record.getTags() != null) {
            for (Tag tag : record.getTags()) {
                sb.append(tag.getName()).append(' ').append(tag.getName()).append(' ');
            }
        }
        return tokenize(sb.toString());
    }

    public List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }

        List<String> tokens = new ArrayList<>();
        String[] rawParts = NON_ALPHANUMERIC.split(text);
        for (String raw : rawParts) {
            if (raw.isBlank()) {
                continue;
            }
            String fullLower = raw.toLowerCase(Locale.ROOT);
            if (isValidToken(fullLower)) {
                tokens.add(fullLower);
            }
            String[] camelParts = CAMEL_CASE_SPLIT.split(raw);
            if (camelParts.length > 1) {
                for (String sub : camelParts) {
                    String subLower = sub.toLowerCase(Locale.ROOT);
                    if (isValidToken(subLower) && !subLower.equals(fullLower)) {
                        tokens.add(subLower);
                    }
                }
            }
        }
        return tokens;
    }

    private boolean isValidToken(String token) {
        return token.length() >= 2 && !STOP_WORDS.contains(token);
    }

    private Map<String, Double> buildTfIdfVector(
            List<String> tokens,
            Map<String, Integer> documentFrequency,
            int totalDocs
    ) {
        if (tokens.isEmpty()) {
            return Map.of();
        }

        Map<String, Integer> termCounts = new HashMap<>();
        for (String token : tokens) {
            termCounts.merge(token, 1, Integer::sum);
        }

        Map<String, Double> vector = new HashMap<>();
        for (Map.Entry<String, Integer> entry : termCounts.entrySet()) {
            String term = entry.getKey();
            double tf = 1.0 + Math.log(entry.getValue());
            int df = documentFrequency.getOrDefault(term, 0);
            double idf = Math.log((totalDocs + 1.0) / (df + 1.0)) + 1.0;
            vector.put(term, tf * idf);
        }
        return vector;
    }

    private double cosineSimilarity(Map<String, Double> v1, Map<String, Double> v2) {
        if (v1.isEmpty() || v2.isEmpty()) {
            return 0.0;
        }

        double dotProduct = 0.0;
        for (Map.Entry<String, Double> entry : v1.entrySet()) {
            Double v2Val = v2.get(entry.getKey());
            if (v2Val != null) {
                dotProduct += entry.getValue() * v2Val;
            }
        }

        if (dotProduct == 0.0) {
            return 0.0;
        }

        double norm1 = 0.0;
        for (double val : v1.values()) {
            norm1 += val * val;
        }

        double norm2 = 0.0;
        for (double val : v2.values()) {
            norm2 += val * val;
        }

        double denominator = Math.sqrt(norm1) * Math.sqrt(norm2);
        return denominator == 0.0 ? 0.0 : dotProduct / denominator;
    }

    private List<String> extractMatchedTerms(Map<String, Double> queryVec, Map<String, Double> docVec) {
        return queryVec.entrySet().stream()
                .filter(e -> docVec.containsKey(e.getKey()))
                .sorted((a, b) -> Double.compare(
                        b.getValue() * docVec.get(b.getKey()),
                        a.getValue() * docVec.get(a.getKey())
                ))
                .limit(10)
                .map(Map.Entry::getKey)
                .toList();
    }
}
