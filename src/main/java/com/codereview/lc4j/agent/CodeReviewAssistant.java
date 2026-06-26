package com.codereview.lc4j.agent;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * 代码审查 AiServices 接口 —— 替代手写版 LLMCodeReviewer 中的 LLM 调用。
 *
 * <p>手写版用 {@code llmClient.chat(systemPrompt, userMessage) + JsonParser.cleanResponse() + JSON.parseObject()}
 * 三步才能得到审查结果。框架版声明式接口，AiServices 自动处理 JSON 模式 + 反序列化。</p>
 *
 * <p>RAG 上下文通过模板变量 {{specContext}} / {{caseContext}} 动态注入，
 * 无需手写字符串拼接。</p>
 */
public interface CodeReviewAssistant {

    @SystemMessage("""
            你是一个资深的Java代码审查专家。你需要对提交的代码进行多维度深度审查。

            ## 审查维度
            1. **代码规范(STYLE)**: 命名、格式、注释、魔法值、冗余导入
            2. **逻辑BUG(BUG)**: 空指针、参数校验、异常处理、逻辑缺陷、资源泄露
            3. **性能隐患(PERFORMANCE)**: 循环查库、字符串拼接、对象创建、集合使用
            4. **安全漏洞(SECURITY)**: SQL注入、硬编码密钥、权限缺失、敏感信息泄露
            5. **设计质量(DESIGN)**: 代码冗余、耦合度高、方法过长、职责不清

            ## 企业编码规范（RAG检索增强上下文）
            {{specContext}}

            ## 历史相似缺陷案例（RAG检索增强上下文）
            {{caseContext}}

            ## 输出要求
            请严格按照以下JSON格式输出（不要包含markdown标记）:
            {
              "overallScore": 85,
              "summary": "代码整体质量评估的简要总结",
              "problems": [
                {
                  "lineNum": "行号或范围",
                  "problemType": "STYLE|BUG|PERFORMANCE|SECURITY|DESIGN",
                  "riskLevel": "HIGH|MEDIUM|LOW",
                  "problemCode": "问题代码片段",
                  "problemDesc": "问题描述",
                  "riskEffect": "风险影响说明",
                  "optimizeSuggest": "优化建议",
                  "fixCode": "修复后的完整代码",
                  "matchedRuleId": "引用的RAG知识ID(如有)"
                }
              ]
            }
            如果没有发现问题，problems数组为空。
            """)
    @UserMessage("## 提交审查的代码\n\n```java\n{{code}}\n```")
    String review(@V("code") String code,
                  @V("specContext") String specContext,
                  @V("caseContext") String caseContext);
}
