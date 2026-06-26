package com.codereview.lc4j.rag;

import com.codereview.lc4j.entity.CodeReviewDetail;
import com.codereview.lc4j.entity.CodeReviewTask;
import com.codereview.lc4j.entity.RagKnowledgeChunk;
import com.codereview.lc4j.entity.RagKnowledgeDoc;
import com.codereview.lc4j.mapper.CodeReviewDetailMapper;
import com.codereview.lc4j.mapper.CodeReviewTaskMapper;
import com.codereview.lc4j.mapper.RagKnowledgeChunkMapper;
import com.codereview.lc4j.mapper.RagKnowledgeDocMapper;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 知识回流与自学习服务 —— LangChain4j 重写版。
 *
 * <p>核心变化：向量化从 EmbeddingClient OkHttp → EmbeddingModel.embed()。
 * 回流策略（评分≥80、人工审核）完全保留——这是业务逻辑，不是框架的事。
 */
@Slf4j
@Component
public class KnowledgeFeedbackService {

    private final CodeReviewTaskMapper taskMapper;
    private final CodeReviewDetailMapper detailMapper;
    private final RagKnowledgeChunkMapper chunkMapper;
    private final RagKnowledgeDocMapper docMapper;
    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;

    public KnowledgeFeedbackService(CodeReviewTaskMapper taskMapper, CodeReviewDetailMapper detailMapper,
                                     RagKnowledgeChunkMapper chunkMapper, RagKnowledgeDocMapper docMapper,
                                     EmbeddingModel embeddingModel, EmbeddingStore<TextSegment> embeddingStore) {
        this.taskMapper = taskMapper;
        this.detailMapper = detailMapper;
        this.chunkMapper = chunkMapper;
        this.docMapper = docMapper;
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
    }

    @Transactional
    public void submitFeedback(Long chunkId, int feedbackScore) {
        RagKnowledgeChunk chunk = chunkMapper.selectById(chunkId);
        if (chunk != null) {
            chunk.setFeedbackScore(feedbackScore);
            BigDecimal current = chunk.getQualityScore() != null ? chunk.getQualityScore() : BigDecimal.valueOf(3.0);
            if (feedbackScore > 0)
                chunk.setQualityScore(current.add(BigDecimal.valueOf(0.1)).min(BigDecimal.valueOf(5.00)));
            else
                chunk.setQualityScore(current.subtract(BigDecimal.valueOf(0.1)).max(BigDecimal.ZERO));
            chunkMapper.updateById(chunk);
            log.info("知识反馈已记录: chunkId={}, newQualityScore={}", chunkId, chunk.getQualityScore());
        }
    }

    @Transactional
    public void submitReviewCaseToKnowledge(Long taskId, Long detailId) {
        CodeReviewTask task = taskMapper.selectById(taskId);
        CodeReviewDetail detail = detailMapper.selectById(detailId);
        if (task == null || detail == null) { log.warn("知识回流失败: task或detail不存在"); return; }
        if (task.getCodeScore() != null && task.getCodeScore() < 80) {
            log.info("审查评分低于80，跳过自动回流: taskId={}, score={}", taskId, task.getCodeScore()); return;
        }

        RagKnowledgeDoc doc = RagKnowledgeDoc.builder()
                .docName("审查案例回流-" + task.getTaskNo()).docType("CASE")
                .docLanguage(task.getCodeType()).docFormat("txt")
                .docContent(buildCaseContent(task, detail))
                .docSummary(truncate(detail.getProblemDesc(), 200))
                .source("审查回流").docStatus(0).createBy("SYSTEM")
                .createTime(LocalDateTime.now()).updateTime(LocalDateTime.now()).build();
        docMapper.insert(doc);

        String chunkText = buildChunkText(detail);
        // 框架版：EmbeddingModel.embed() 替代手写 EmbeddingClient OkHttp
        Embedding embedding = embeddingModel.embed(chunkText).content();

        RagKnowledgeChunk chunk = RagKnowledgeChunk.builder()
                .docId(doc.getId()).chunkIndex(0).chunkContent(chunkText)
                .chunkSummary(truncate(detail.getProblemDesc(), 300))
                .tokenCount(chunkText.length() / 2)
                .embeddingModel("bge-large-zh")
                .qualityScore(BigDecimal.valueOf(4.0))
                .isVerified(0).createTime(LocalDateTime.now()).build();
        chunkMapper.insert(chunk);

        // 框架版：EmbeddingStore.add() 替代 hand-written JSON 序列化 + MySQL 存储
        TextSegment segment = TextSegment.from(chunkText);
        embeddingStore.add(embedding, segment);

        doc.setChunkCount(1); doc.setDocStatus(1);
        docMapper.updateById(doc);
        log.info("审查案例回流入库完成: taskId={}, docId={}, chunkId={}", taskId, doc.getId(), chunk.getId());
    }

    private String buildCaseContent(CodeReviewTask task, CodeReviewDetail detail) {
        StringBuilder sb = new StringBuilder();
        sb.append("## 问题类型\n").append(detail.getProblemType()).append("\n\n");
        sb.append("## 风险等级\n").append(detail.getRiskLevel()).append("\n\n");
        sb.append("## 问题描述\n").append(detail.getProblemDesc()).append("\n\n");
        if (detail.getProblemCode() != null) sb.append("## 问题代码\n```java\n").append(detail.getProblemCode()).append("\n```\n\n");
        if (detail.getFixCode() != null) sb.append("## 修复代码\n```java\n").append(detail.getFixCode()).append("\n```\n\n");
        if (detail.getOptimizeSuggest() != null) sb.append("## 优化建议\n").append(detail.getOptimizeSuggest()).append("\n");
        return sb.toString();
    }

    private String buildChunkText(CodeReviewDetail detail) {
        StringBuilder sb = new StringBuilder();
        sb.append("问题类型: ").append(detail.getProblemType()).append("\n");
        sb.append("风险等级: ").append(detail.getRiskLevel()).append("\n");
        sb.append("问题描述: ").append(detail.getProblemDesc()).append("\n");
        if (detail.getProblemCode() != null) sb.append("问题代码: ").append(detail.getProblemCode()).append("\n");
        if (detail.getFixCode() != null) sb.append("修复代码: ").append(detail.getFixCode()).append("\n");
        return sb.toString();
    }

    private String truncate(String text, int maxLen) {
        if (text == null) return "";
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "...";
    }
}
