package com.codereview.lc4j.util;

import lombok.NoArgsConstructor;

/**
 * LLM Prompt 模板工程 —— 纯工具类，框架不替代。
 *
 * <p>注意：LangChain4j 重写后，审查 Prompt 已移至 {@link com.codereview.lc4j.agent.CodeReviewAssistant} 的
 * @SystemMessage 注解中。此处的 buildReviewPrompt / buildOptimizePrompt / buildReportSummaryPrompt
 * 保留作为工具方法，供需要动态拼接 Prompt 的特殊场景使用。</p>
 */
@NoArgsConstructor
public final class PromptTemplate {

    public static String buildReviewPrompt(String ragSpecContext, String ragCaseContext, String code) {
        String spec = ragSpecContext != null && !ragSpecContext.isBlank() ? ragSpecContext : "暂无匹配的企业规范条文";
        String caseCtx = ragCaseContext != null && !ragCaseContext.isBlank() ? ragCaseContext : "暂无相似历史案例";
        return "你是一个资深的Java代码审查专家。\n\n企业规范:\n" + spec + "\n\n历史案例:\n" + caseCtx
                + "\n\n## 提交审查的代码\n\n```java\n" + code + "\n```";
    }

    public static String buildOptimizePrompt(String originalCode, String problemDesc, String bestPractice) {
        String bp = bestPractice != null && !bestPractice.isBlank() ? bestPractice : "暂无匹配的最佳实践";
        return "原始代码:\n```java\n" + originalCode + "\n```\n\n问题:\n" + problemDesc + "\n\n最佳实践:\n" + bp;
    }

    public static String buildReportSummaryPrompt(int score, int high, int mid, int low, String problemsSummary) {
        return "代码评分: " + score + "分\n高风险: " + high + "个\n中风险: " + mid + "个\n低风险: " + low
                + "个\n问题摘要:\n" + problemsSummary + "\n请给出整体的代码质量评估和改进建议。";
    }
}
