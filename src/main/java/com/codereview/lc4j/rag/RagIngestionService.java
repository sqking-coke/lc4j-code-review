package com.codereview.lc4j.rag;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * RAG 文档入库服务 —— LangChain4j 重写版。
 *
 * <p>替代手写版 DocumentParser → TextChunker → EmbeddingService → VectorStoreService 四个类 ~300 行的入库流程。
 * 框架版一行 {@code ingestor.ingest(doc)} 自动完成分块→向量化→存储全流程。
 *
 * <p>如需要自定义分块策略（如按段落边界而非固定字数），仍可使用 TextChunker.chunk() + 手动逐块存入。
 */
@Slf4j
@Component
public class RagIngestionService {

    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;

    public RagIngestionService(EmbeddingModel embeddingModel, EmbeddingStore<TextSegment> embeddingStore) {
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
    }

    /**
     * 文档入库（一行搞定：分块 → 向量化 → 存储）。
     *
     * <p>等价于手写版 4 个类 ~300 行的入库流程。</p>
     */
    public void ingestDocument(String content, Map<String, String> metadata) {
        DocumentSplitter splitter = DocumentSplitters.recursive(500, 80);
        EmbeddingStoreIngestor ingestor = EmbeddingStoreIngestor.builder()
                .embeddingModel(embeddingModel)
                .embeddingStore(embeddingStore)
                .documentSplitter(splitter)
                .build();
        Document doc = Document.from(content);
        metadata.forEach((k, v) -> doc.metadata().put(k, v));
        ingestor.ingest(doc);
        log.info("文档入库完成: metadata={}", metadata);
    }
}
