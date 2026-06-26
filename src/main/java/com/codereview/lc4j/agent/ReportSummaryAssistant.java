package com.codereview.lc4j.agent;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * 审查报告总结 AiServices 接口 —— 替代手写版 ReportGenerator 中的 LLM 调用。
 *
 * <p>手写版通过 LLMCodeReviewer.generateReviewSummary() 调用 LLM，
 * 需要手写 Prompt 拼接。框架版声明式接口，一行调用替代。</p>
 */
public interface ReportSummaryAssistant {

    @SystemMessage("你是一个代码质量评估报告撰写专家，请生成简洁专业的审查报告总结（200字以内）。")
    @UserMessage("""
            代码评分: {{score}}分
            高风险问题: {{high}}个
            中风险问题: {{mid}}个
            低风险问题: {{low}}个
            问题摘要:
            {{problemsSummary}}

            请给出整体的代码质量评估和改进建议。
            """)
    String summarize(@V("score") int score,
                     @V("high") int high,
                     @V("mid") int mid,
                     @V("low") int low,
                     @V("problemsSummary") String problemsSummary);
}
