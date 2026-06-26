package com.codereview.lc4j.dto.vo;

import lombok.*;
import java.util.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class ReviewStatisticsVO {
    private int totalTasks;
    private double averageScore;
    private int totalProblems;
    private List<Map<String, Object>> problemsByType;
    private List<Map<String, Object>> dailyStats;
    private List<Map<String, Object>> reviewerRanking;
}
