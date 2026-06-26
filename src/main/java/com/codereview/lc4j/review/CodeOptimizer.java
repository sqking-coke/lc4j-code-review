package com.codereview.lc4j.review;

import com.alibaba.fastjson2.JSONObject;
import com.codereview.lc4j.util.JsonParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 代码智能优化组件 —— LangChain4j 重写版。
 *
 * <p>核心变化：LLM 调用统一通过 LLMCodeReviewer，其内部使用 AiServices。
 */
@Slf4j
@Component
public class CodeOptimizer {

    private final LLMCodeReviewer llmReviewer;

    public CodeOptimizer(LLMCodeReviewer llmReviewer) {
        this.llmReviewer = llmReviewer;
    }

    public List<JSONObject> generateOptimizations(List<JSONObject> problems, String originalCode,
                                                   String bestPracticeContext) {
        List<JSONObject> optimized = new ArrayList<>();
        for (JSONObject problem : problems) {
            try {
                optimized.add(optimizeOne(problem, originalCode, bestPracticeContext));
            } catch (Exception e) {
                log.warn("单个问题优化失败: {}", problem.getString("problemDesc"), e);
                optimized.add(problem);
            }
        }
        log.info("代码优化完成: 处理{}条问题", optimized.size());
        return optimized;
    }

    private JSONObject optimizeOne(JSONObject problem, String originalCode, String bestPractice) {
        if (problem.getBooleanValue("isFromRule", false)
                && problem.getString("fixCode") != null
                && !problem.getString("fixCode").isBlank()) {
            return problem;
        }

        String problemDesc = problem.getString("problemDesc");
        String problemCode = problem.getString("problemCode");

        try {
            String optimizeResp = llmReviewer.generateOptimizeCode(
                    problemCode != null ? problemCode : originalCode, problemDesc, bestPractice);
            JSONObject optimizeJson = JSONObject.parseObject(JsonParser.cleanResponse(optimizeResp));

            if (optimizeJson != null) {
                if (optimizeJson.containsKey("refactoredCode")) {
                    problem.put("fixCode", optimizeJson.getString("refactoredCode"));
                }
                if (optimizeJson.containsKey("optimizePlan")) {
                    problem.put("optimizeSuggest", optimizeJson.getString("optimizePlan"));
                }
                if (optimizeJson.containsKey("bestPracticeRef")) {
                    problem.put("bestPracticeRef", optimizeJson.getString("bestPracticeRef"));
                }
            }
        } catch (Exception e) {
            log.warn("LLM优化代码生成失败: {}", e.getMessage());
        }
        return problem;
    }
}
