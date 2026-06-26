package com.codereview.lc4j.dto.vo;

import lombok.*;
import java.util.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class ReviewReportVO {
    private Long taskId;
    private String taskNo;
    private String codeName;
    private String codeType;
    private Integer codeScore;
    private String reviewSummary;
    private RiskSummary riskSummary;
    private List<ProblemItem> problems;
    private List<RagReference> ragReferences;
    private String optimizeSummary;

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RiskSummary { private int high; private int medium; private int low; private int total; }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ProblemItem { private Long detailId; private String riskLevel; private String problemType; private String lineNum; private String problemCode; private String problemDesc; private String riskEffect; private String optimizeSuggest; private String fixCode; private String ragRefTitle; }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RagReference { private String title; private String type; private String content; }
}
