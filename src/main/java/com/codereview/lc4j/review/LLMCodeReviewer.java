package com.codereview.lc4j.review;

import com.alibaba.fastjson2.JSONObject;
import com.codereview.lc4j.agent.CodeReviewAssistant;
import com.codereview.lc4j.agent.OptimizationAssistant;
import com.codereview.lc4j.agent.ReportSummaryAssistant;
import com.codereview.lc4j.util.JsonParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * LLM 语义深度审查组件 —— LangChain4j 重写版。
 *
 * <p>核心变化：LLM 调用从手写 OkHttp HTTP 改为 AiServices 声明式接口。
 *
 * <pre>
 * 手写版: llmClient.chat(systemPrompt, userMessage) → 手写 JSON 解析
 * 框架版: codeReviewAssistant.review(code, specCtx, caseCtx) → 直接返回 String
 * </pre>
 */
@Slf4j
@Component
public class LLMCodeReviewer {

    private final CodeReviewAssistant reviewAssistant;
    private final OptimizationAssistant optimizationAssistant;
    private final ReportSummaryAssistant summaryAssistant;

    public LLMCodeReviewer(CodeReviewAssistant reviewAssistant,
                           OptimizationAssistant optimizationAssistant,
                           ReportSummaryAssistant summaryAssistant) {
        this.reviewAssistant = reviewAssistant;
        this.optimizationAssistant = optimizationAssistant;
        this.summaryAssistant = summaryAssistant;
    }

    /**
     * 执行 LLM 语义深度审查。
     *
     * <p>框架版：一次 AiServices 调用替代手写版 systemPrompt 拼接 + llmClient.chat() + cleanResponse + parseObject。</p>
     */
    public LLMReviewResult review(String code, String ragSpecContext, String ragCaseContext) {
        String specCtx = ragSpecContext != null && !ragSpecContext.isBlank() ? ragSpecContext : "暂无匹配的企业规范条文";
        String caseCtx = ragCaseContext != null && !ragCaseContext.isBlank() ? ragCaseContext : "暂无相似历史案例";

        try {
            String response = reviewAssistant.review(code, specCtx, caseCtx);
            String cleaned = JsonParser.cleanResponse(response);
            JSONObject result = JSONObject.parseObject(cleaned);

            int score = result.getIntValue("overallScore", 60);
            String summary = result.getString("summary");
            List<JSONObject> problems = JsonParser.parseProblems(cleaned);

            log.info("LLM审查完成: 评分={}, 问题数={}", score, problems.size());
            return new LLMReviewResult(score, summary, problems, response);
        } catch (Exception e) {
            log.error("LLM审查调用失败，返回降级结果", e);
            List<JSONObject> fallback = new ArrayList<>();
            JSONObject errorItem = new JSONObject();
            errorItem.put("lineNum", "N/A");
            errorItem.put("problemType", "BUG");
            errorItem.put("riskLevel", "MEDIUM");
            errorItem.put("problemDesc", "LLM审查超时，请检查大模型服务是否可用。基础规则审查结果见报告。");
            errorItem.put("riskEffect", "无法进行AI深度语义分析");
            errorItem.put("optimizeSuggest", "请确认LLM API配置正确后重试");
            errorItem.put("isFromLlm", false);
            fallback.add(errorItem);
            return new LLMReviewResult(0, "LLM审查失败，已降级为基础规则审查", fallback, "{}");
        }
    }

    /**
     * 生成审查报告总结 —— 框架版调用 ReportSummaryAssistant。
     */
    public String generateReviewSummary(int score, int high, int mid, int low, String problemsSummary) {
        try {
            return summaryAssistant.summarize(score, high, mid, low, problemsSummary);
        } catch (Exception e) {
            log.warn("生成审查总结失败", e);
            return "代码质量评分: " + score + "分, 高风险" + high + "个, 中风险" + mid + "个, 低风险" + low + "个";
        }
    }

    /**
     * 生成单个问题的优化代码 —— 框架版调用 OptimizationAssistant。
     */
    public String generateOptimizeCode(String originalCode, String problemDesc, String bestPractice) {
        try {
            return optimizationAssistant.optimize(originalCode, problemDesc,
                    bestPractice != null && !bestPractice.isBlank() ? bestPractice : "暂无匹配的最佳实践");
        } catch (Exception e) {
            log.warn("生成优化代码失败", e);
            return "{}";
        }
    }

    public record LLMReviewResult(int score, String summary, List<JSONObject> problems, String rawResponse) {}
}
