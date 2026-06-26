package com.codereview.lc4j.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codereview.lc4j.entity.CodeReviewTask;
import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

@Mapper
public interface CodeReviewTaskMapper extends BaseMapper<CodeReviewTask> {

    @Select("SELECT problem_type, COUNT(*) as cnt FROM code_review_detail WHERE create_time >= #{startTime} GROUP BY problem_type")
    List<Map<String, Object>> countProblemsByType(@Param("startTime") String startTime);

    @Select("SELECT DATE(create_time) as date, COUNT(*) as cnt, AVG(code_score) as avg_score FROM code_review_task WHERE create_time >= #{startTime} AND task_status = 1 GROUP BY DATE(create_time) ORDER BY date DESC")
    List<Map<String, Object>> getDailyReviewStats(@Param("startTime") String startTime);

    @Select("SELECT submit_by, COUNT(*) as cnt, AVG(code_score) as avg_score FROM code_review_task WHERE create_time >= #{startTime} AND task_status = 1 GROUP BY submit_by ORDER BY cnt DESC LIMIT #{limit}")
    List<Map<String, Object>> getReviewRanking(@Param("startTime") String startTime, @Param("limit") int limit);
}
