package com.codereview.lc4j.agent;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * 代码优化 AiServices 接口 —— 替代手写版 CodeOptimizer 中的 LLM 调用。
 *
 * <p>手写版通过 LLMCodeReviewer.generateOptimizeCode() 调用 LLM，
 * 需要手写 Prompt 拼接 + JsonParser.cleanResponse()。
 * 框架版声明式接口，一行调用替代。</p>
 */
public interface OptimizationAssistant {

    @SystemMessage("你是一个Java代码优化专家，请严格按照JSON格式输出优化方案。")
    @UserMessage("""
            ## 原始代码
            ```java
            {{originalCode}}
            ```

            ## 发现的问题
            {{problemDesc}}

            ## 企业最佳实践（RAG检索）
            {{bestPractice}}

            ## 输出要求
            请按JSON格式输出优化方案（不要markdown标记）:
            {
              "optimizePlan": "整体优化思路",
              "refactoredCode": "重构后的完整代码",
              "changes": [
                {
                  "description": "变更说明",
                  "beforeCode": "修改前代码",
                  "afterCode": "修改后代码"
                }
              ],
              "bestPracticeRef": "引用的最佳实践"
            }
            """)
    String optimize(@V("originalCode") String originalCode,
                    @V("problemDesc") String problemDesc,
                    @V("bestPractice") String bestPractice);
}
