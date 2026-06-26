package com.codereview.lc4j.service;

import com.codereview.lc4j.dto.vo.ReviewStatisticsVO;
import com.codereview.lc4j.mapper.CodeReviewTaskMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Slf4j @Service @RequiredArgsConstructor
public class ReviewStatisticsService {

    private final CodeReviewTaskMapper taskMapper;

    public ReviewStatisticsVO getStatistics(int days) {
        String startTime = LocalDate.now().minusDays(days).toString() + " 00:00:00";
        var problemsByType = taskMapper.countProblemsByType(startTime);
        var dailyStats = taskMapper.getDailyReviewStats(startTime);
        var ranking = taskMapper.getReviewRanking(startTime, 10);

        int totalTasks = dailyStats.stream().mapToInt(m -> ((Number) m.get("cnt")).intValue()).sum();
        double avgScore = dailyStats.stream().mapToDouble(m -> {
            Object v = m.get("avg_score"); return v != null ? ((Number) v).doubleValue() : 0;
        }).average().orElse(0);
        int totalProblems = problemsByType.stream().mapToInt(m -> ((Number) m.get("cnt")).intValue()).sum();

        return ReviewStatisticsVO.builder()
                .totalTasks(totalTasks).averageScore(Math.round(avgScore * 10.0) / 10.0).totalProblems(totalProblems)
                .problemsByType(problemsByType).dailyStats(dailyStats).reviewerRanking(ranking).build();
    }
}
