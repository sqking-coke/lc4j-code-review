package com.codereview.lc4j.config;

import com.codereview.lc4j.agent.CodeReviewAssistant;
import com.codereview.lc4j.agent.OptimizationAssistant;
import com.codereview.lc4j.agent.ReportSummaryAssistant;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * LangChain4j 统一配置 —— 替代手写版 LLMClient（175行）+ EmbeddingClient（100行）+ VectorStoreService（169行）。
 *
 * <pre>
 * 框架替代总览:
 *   LLMClient (175行 → ChatLanguageModel 10行)               -94%
 *   EmbeddingClient (100行 → EmbeddingModel 10行)             -90%
 *   VectorStoreService (169行 → EmbeddingStore 5行)           -97%
 *   LLMCodeReviewer.LLM调用 (90行 → CodeReviewAssistant 40行)  -56%
 *   CodeOptimizer.LLM调用 (50行 → OptimizationAssistant 25行)  -50%
 *   ReportGenerator.LLM调用 (50行 → ReportSummaryAssistant 25行)-50%
 *
 * 不替代:
 *   多路召回融合算法 — RetrievalService 保留手写
 *   规则校验引擎 — RuleChecker 保留手写
 *   8步编排调度 — AgentOrchestrator 保留手写
 * </pre>
 */
@Slf4j
@Configuration
public class LLMConfig {

    // ==================== LLM 配置 ====================

    @Value("${llm.api-url}")
    private String llmApiUrl;

    @Value("${llm.api-key}")
    private String llmApiKey;

    @Value("${llm.model:deepseek-v4-flash}")
    private String llmModel;

    @Value("${llm.temperature:0.1}")
    private double temperature;

    @Value("${llm.max-tokens:8192}")
    private int maxTokens;

    @Value("${llm.timeout-seconds:180}")
    private long timeoutSeconds;

    @Value("${llm.max-retries:2}")
    private int maxRetries;

    // ==================== Embedding 配置 ====================

    @Value("${embedding.api-url}")
    private String embeddingApiUrl;

    @Value("${embedding.api-key}")
    private String embeddingApiKey;

    @Value("${embedding.model:bge-large-zh}")
    private String embeddingModel;

    // ==================== Bean 定义 ====================

    /**
     * ChatLanguageModel —— 底层 LLM 通道。
     *
     * <p>替代手写版 LLMClient（175行 OkHttp 手写 HTTP + 重试 + JSON 清洗）。
     * 审查场景温度设 0.1，追求确定性输出。</p>
     */
    @Bean
    public ChatLanguageModel chatLanguageModel() {
        log.info("初始化 ChatLanguageModel: url={}, model={}", llmApiUrl, llmModel);
        return OpenAiChatModel.builder()
                .baseUrl(llmApiUrl)
                .apiKey(llmApiKey)
                .modelName(llmModel)
                .temperature(temperature)
                .maxTokens(maxTokens)
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .maxRetries(maxRetries)
                .build();
    }

    /**
     * EmbeddingModel —— 文本向量化。
     *
     * <p>替代手写版 EmbeddingClient（100行 OkHttp 手写）。
     * 支持 BGE-large-zh（1024维，中文代码场景最优）。</p>
     */
    @Bean
    public EmbeddingModel embeddingModel() {
        log.info("初始化 EmbeddingModel: url={}, model={}", embeddingApiUrl, embeddingModel);
        return OpenAiEmbeddingModel.builder()
                .baseUrl(embeddingApiUrl)
                .apiKey(embeddingApiKey)
                .modelName(embeddingModel)
                .timeout(Duration.ofSeconds(60))
                .maxRetries(2)
                .build();
    }

    /**
     * EmbeddingStore —— 向量存储与检索。
     *
     * <p>替代手写版 VectorStoreService（169行，MySQL JSON 存向量 + ConcurrentHashMap 缓存 +
     * 小顶堆 O(N log K) 遍历搜索）。</p>
     *
     * <p>当前使用 InMemoryEmbeddingStore（开发/小规模），生产环境可切换为：
     * <pre>
     * PgVectorEmbeddingStore.builder()
     *     .host(pgHost).port(pgPort).database(pgDatabase)
     *     .user(pgUser).password(pgPassword)
     *     .table("code_review_embeddings")
     *     .dimension(1024)
     *     .indexType(IndexType.IVFFLAT)
     *     .build();
     * </pre>
     * ANN 索引比手写小顶堆快 10-100 倍。
     */
    @Bean
    public EmbeddingStore<TextSegment> embeddingStore() {
        log.info("初始化 InMemoryEmbeddingStore（开发模式）");
        return new InMemoryEmbeddingStore<>();
    }

    /**
     * CodeReviewAssistant —— AI 五维代码审查。
     *
     * <p>替代手写版 LLMCodeReviewer.review() 中的 LLM 调用（90行）。
     * AiServices 自动处理 JSON 模式 + 反序列化。</p>
     */
    @Bean
    public CodeReviewAssistant codeReviewAssistant(ChatLanguageModel model) {
        return AiServices.builder(CodeReviewAssistant.class)
                .chatLanguageModel(model)
                .build();
    }

    /**
     * OptimizationAssistant —— AI 代码优化建议。
     *
     * <p>替代手写版 CodeOptimizer 中的 LLM 调用（50行）。</p>
     */
    @Bean
    public OptimizationAssistant optimizationAssistant(ChatLanguageModel model) {
        return AiServices.builder(OptimizationAssistant.class)
                .chatLanguageModel(model)
                .build();
    }

    /**
     * ReportSummaryAssistant —— AI 审查报告总结。
     *
     * <p>替代手写版 ReportGenerator 中的 LLM 调用（50行）。</p>
     */
    @Bean
    public ReportSummaryAssistant reportSummaryAssistant(ChatLanguageModel model) {
        return AiServices.builder(ReportSummaryAssistant.class)
                .chatLanguageModel(model)
                .build();
    }
}
