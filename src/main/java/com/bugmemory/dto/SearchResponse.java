package com.bugmemory.dto;

import java.util.List;

public class SearchResponse {

    private String query;
    private int totalMatches;
    private long searchTimeMs;
    private List<SearchResultItem> results;

    public SearchResponse() {
    }

    public SearchResponse(String query, int totalMatches, long searchTimeMs, List<SearchResultItem> results) {
        this.query = query;
        this.totalMatches = totalMatches;
        this.searchTimeMs = searchTimeMs;
        this.results = results;
    }

    public static class SearchResultItem {
        private ErrorResponse error;
        private double similarityScore;
        private List<String> matchedTerms;

        public SearchResultItem() {
        }

        public SearchResultItem(ErrorResponse error, double similarityScore, List<String> matchedTerms) {
            this.error = error;
            this.similarityScore = similarityScore;
            this.matchedTerms = matchedTerms;
        }

        public ErrorResponse getError() {
            return error;
        }

        public void setError(ErrorResponse error) {
            this.error = error;
        }

        public double getSimilarityScore() {
            return similarityScore;
        }

        public void setSimilarityScore(double similarityScore) {
            this.similarityScore = similarityScore;
        }

        public List<String> getMatchedTerms() {
            return matchedTerms;
        }

        public void setMatchedTerms(List<String> matchedTerms) {
            this.matchedTerms = matchedTerms;
        }
    }

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

    public int getTotalMatches() {
        return totalMatches;
    }

    public void setTotalMatches(int totalMatches) {
        this.totalMatches = totalMatches;
    }

    public long getSearchTimeMs() {
        return searchTimeMs;
    }

    public void setSearchTimeMs(long searchTimeMs) {
        this.searchTimeMs = searchTimeMs;
    }

    public List<SearchResultItem> getResults() {
        return results;
    }

    public void setResults(List<SearchResultItem> results) {
        this.results = results;
    }
}
