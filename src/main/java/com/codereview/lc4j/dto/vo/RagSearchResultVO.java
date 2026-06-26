package com.codereview.lc4j.dto.vo;

import lombok.*;
import java.math.*;
import java.util.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class RagSearchResultVO {
    private String queryText;
    private int totalHits;
    private int retrievalCostMs;
    private List<HitItem> hits;

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class HitItem {
        private Long chunkId; private Long docId; private String docName; private String docType;
        private String chunkContent; private String chunkSummary; private Double similarityScore;
        private BigDecimal qualityScore; private boolean isVerified;
    }
}
