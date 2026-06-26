package com.codereview.lc4j.rag;

import com.alibaba.fastjson2.JSONObject;
import com.codereview.lc4j.entity.RagKnowledgeChunk;
import com.codereview.lc4j.entity.RagKnowledgeDoc;
import com.codereview.lc4j.entity.RagRetrievalLog;
import com.codereview.lc4j.mapper.RagKnowledgeChunkMapper;
import com.codereview.lc4j.mapper.RagKnowledgeDocMapper;
import com.codereview.lc4j.mapper.RagRetrievalLogMapper;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * RAG 混合检索服务 —— LangChain4j 重写版。
 *
 * <p>核心变化：
 * <ul>
 *   <li>向量检索：手写版 VectorStoreService 小顶堆 O(N log K) → 框架版 EmbeddingStore.search() ANN 索引</li>
 *   <li>向量化：手写版 EmbeddingClient OkHttp → 框架版 EmbeddingModel.embed()</li>
 *   <li>关键词检索：仍手写（框架不替代分词+匹配算法）</li>
 *   <li>多路融合加权排序：仍手写（框架不管"怎么融、权重怎么定"）</li>
 * </ul>
 */
@Slf4j
@Component
public class RetrievalService {

    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;
    private final RagKnowledgeChunkMapper chunkMapper;
    private final RagKnowledgeDocMapper docMapper;
    private final RagRetrievalLogMapper retrievalLogMapper;

    @Value("${rag.vector-recall-topk:20}")
    private int vectorRecallTopK;
    @Value("${rag.keyword-recall-topk:10}")
    private int keywordRecallTopK;
    @Value("${rag.final-topk:5}")
    private int finalTopK;
    @Value("${rag.similarity-threshold:0.65}")
    private double similarityThreshold;
    @Value("${rag.fusion-weight-vector:0.5}")
    private double weightVector;
    @Value("${rag.fusion-weight-keyword:0.3}")
    private double weightKeyword;
    @Value("${rag.fusion-weight-tag:0.2}")
    private double weightTag;

    public RetrievalService(EmbeddingModel embeddingModel, EmbeddingStore<TextSegment> embeddingStore,
                           RagKnowledgeChunkMapper chunkMapper, RagKnowledgeDocMapper docMapper,
                           RagRetrievalLogMapper retrievalLogMapper) {
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
        this.chunkMapper = chunkMapper;
        this.docMapper = docMapper;
        this.retrievalLogMapper = retrievalLogMapper;
    }

    /**
     * 混合检索入口 —— 向量语义召回 + 关键词召回 → 融合排序。
     */
    public JSONObject hybridSearch(String code, int topK) {
        long startTime = System.currentTimeMillis();

        // ① 向量语义召回：EmbeddingModel.embed() + EmbeddingStore.search()
        List<EmbeddingMatch<TextSegment>> vectorMatches = vectorSearch(code);

        // ② 关键词召回：仍手写
        List<RagKnowledgeChunk> keywordResults = keywordSearch(code, keywordRecallTopK);

        // ③ 多路融合加权排序：仍手写
        List<ScoredChunk> fused = fusionResults(vectorMatches, keywordResults);

        // ④ 相似度过滤 + Top-K
        List<ScoredChunk> finalResults = fused.stream()
                .filter(s -> s.score >= similarityThreshold)
                .limit(topK).toList();

        for (ScoredChunk sc : finalResults) {
            chunkMapper.incrementHitCount(sc.chunkId);
        }

        int costMs = (int) (System.currentTimeMillis() - startTime);
        logRetrieval(null, code, "HYBRID", topK, finalResults, costMs);

        JSONObject result = new JSONObject();
        result.put("queryText", code);
        result.put("totalHits", finalResults.size());
        result.put("retrievalCostMs", costMs);
        result.put("hits", finalResults.stream().map(this::toHitJson).toList());

        log.info("RAG混合检索完成: 向量召回={}, 关键词召回={}, 融合后={}, 命中={}, 耗时={}ms",
                vectorMatches.size(), keywordResults.size(), fused.size(), finalResults.size(), costMs);
        return result;
    }

    /**
     * 向量语义召回 —— 框架版：EmbeddingModel + EmbeddingStore 替代 手写 OkHttp + 小顶堆。
     */
    private List<EmbeddingMatch<TextSegment>> vectorSearch(String text) {
        Embedding queryEmbedding = embeddingModel.embed(text).content();
        EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
                .queryEmbedding(queryEmbedding)
                .maxResults(vectorRecallTopK)
                .minScore(similarityThreshold)
                .build();
        return embeddingStore.search(request).matches();
    }

    /** 关键词检索 —— 仍手写（框架不替代分词+匹配算法） */
    private List<RagKnowledgeChunk> keywordSearch(String code, int topK) {
        List<String> keywords = extractKeywords(code);
        if (keywords.isEmpty()) return List.of();

        List<RagKnowledgeChunk> allChunks = chunkMapper.selectList(null);
        if (allChunks.isEmpty()) return List.of();

        return allChunks.stream()
                .map(chunk -> new AbstractMap.SimpleEntry<>(chunk, keywordScore(chunk.getChunkContent(), keywords)))
                .filter(e -> e.getValue() > 0)
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(topK).map(Map.Entry::getKey).collect(Collectors.toList());
    }

    private double keywordScore(String text, List<String> keywords) {
        if (text == null) return 0;
        String lower = text.toLowerCase();
        double score = 0;
        for (String kw : keywords) { if (lower.contains(kw.toLowerCase())) score += 1.0; }
        return score / keywords.size();
    }

    private List<String> extractKeywords(String code) {
        Set<String> keywords = new LinkedHashSet<>();
        String[] words = code.split("[\\s(){}\\[\\].,;=+\\-*/<>!&|]+");
        for (String word : words) { if (word.length() >= 3 && !word.isBlank()) keywords.add(word); }
        return keywords.stream().limit(20).toList();
    }

    /** 多路召回融合排序 —— 仍手写 */
    private List<ScoredChunk> fusionResults(List<EmbeddingMatch<TextSegment>> vectorMatches,
                                             List<RagKnowledgeChunk> keywordResults) {
        Map<String, Double> scoreMap = new HashMap<>();
        Map<String, Long> idMap = new HashMap<>();

        double maxVectorScore = vectorMatches.stream().mapToDouble(EmbeddingMatch::score).max().orElse(1.0);
        for (EmbeddingMatch<TextSegment> vm : vectorMatches) {
            String id = vm.embeddingId();
            double normalized = vm.score() / maxVectorScore;
            scoreMap.merge(id, normalized * weightVector, Double::sum);
        }

        int maxKeywordRank = Math.max(keywordResults.size(), 1);
        for (int i = 0; i < keywordResults.size(); i++) {
            RagKnowledgeChunk chunk = keywordResults.get(i);
            String id = chunk.getId().toString();
            double kwScore = 1.0 - (double) i / maxKeywordRank;
            scoreMap.merge(id, kwScore * weightKeyword, Double::sum);
            idMap.put(id, chunk.getId());
        }

        // Build ScoredChunk with chunk IDs
        List<ScoredChunk> results = new ArrayList<>();
        for (Map.Entry<String, Double> e : scoreMap.entrySet()) {
            Long chunkId = idMap.getOrDefault(e.getKey(), Long.parseLong(e.getKey()));
            results.add(new ScoredChunk(chunkId, e.getValue()));
        }
        results.sort((a, b) -> Double.compare(b.score, a.score));
        return results;
    }

    private JSONObject toHitJson(ScoredChunk sc) {
        RagKnowledgeChunk chunk = chunkMapper.selectById(sc.chunkId);
        if (chunk == null) return new JSONObject();
        RagKnowledgeDoc doc = docMapper.selectById(chunk.getDocId());
        JSONObject hit = new JSONObject();
        hit.put("chunkId", chunk.getId()); hit.put("docId", chunk.getDocId());
        hit.put("docName", doc != null ? doc.getDocName() : "未知");
        hit.put("docType", doc != null ? doc.getDocType() : "未知");
        hit.put("chunkContent", chunk.getChunkContent()); hit.put("chunkSummary", chunk.getChunkSummary());
        hit.put("similarityScore", sc.score); hit.put("qualityScore", chunk.getQualityScore());
        hit.put("isVerified", chunk.getIsVerified() == 1);
        return hit;
    }

    private void logRetrieval(Long taskId, String query, String method, int topK,
                               List<ScoredChunk> results, int costMs) {
        RagRetrievalLog logEntry = RagRetrievalLog.builder()
                .taskId(taskId != null ? taskId : 0L).queryText(query).retrievalMethod(method)
                .topK(topK).resultChunkIds(results.stream().map(s -> String.valueOf(s.chunkId)).collect(Collectors.joining(",")))
                .similarityScores(results.stream().map(s -> String.format("%.4f", s.score)).collect(Collectors.joining(",")))
                .retrievalCostMs(costMs).isHit(results.isEmpty() ? 0 : 1).hitCount(results.size())
                .createTime(LocalDateTime.now()).build();
        retrievalLogMapper.insert(logEntry);
    }

    // ==================== 上下文组装 ====================

    public List<JSONObject> buildRagContextList(JSONObject searchResult) {
        var hits = searchResult.getJSONArray("hits");
        if (hits == null) return List.of();
        List<JSONObject> contexts = new ArrayList<>();
        for (int i = 0; i < hits.size(); i++) {
            JSONObject hit = hits.getJSONObject(i);
            JSONObject ctx = new JSONObject();
            ctx.put("title", hit.getString("docName")); ctx.put("type", hit.getString("docType"));
            ctx.put("content", hit.getString("chunkContent"));
            ctx.put("similarityScore", hit.getDouble("similarityScore"));
            ctx.put("chunkId", hit.getLong("chunkId")); ctx.put("isVerified", hit.getBoolean("isVerified"));
            contexts.add(ctx);
        }
        return contexts;
    }

    public String buildSpecContext(List<JSONObject> contexts) {
        return contexts.stream().filter(c -> "STANDARD".equals(c.getString("type")))
                .map(c -> "【规范】" + c.getString("title") + "\n" + c.getString("content"))
                .collect(Collectors.joining("\n\n---\n\n"));
    }

    public String buildCaseContext(List<JSONObject> contexts) {
        return contexts.stream()
                .filter(c -> "CASE".equals(c.getString("type")) || "PATTERN".equals(c.getString("type")))
                .map(c -> "【案例】" + c.getString("title") + "\n" + c.getString("content"))
                .collect(Collectors.joining("\n\n---\n\n"));
    }

    public String buildBestPracticeContext(List<JSONObject> contexts) {
        return contexts.stream().filter(c -> "PRACTICE".equals(c.getString("type")))
                .map(c -> "【最佳实践】" + c.getString("title") + "\n" + c.getString("content"))
                .collect(Collectors.joining("\n\n---\n\n"));
    }

    private record ScoredChunk(Long chunkId, double score) {}
}
