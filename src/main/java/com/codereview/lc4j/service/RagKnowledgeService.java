package com.codereview.lc4j.service;

import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codereview.lc4j.dto.request.RagSearchRequest;
import com.codereview.lc4j.dto.vo.RagSearchResultVO;
import com.codereview.lc4j.entity.RagKnowledgeChunk;
import com.codereview.lc4j.entity.RagKnowledgeDoc;
import com.codereview.lc4j.mapper.RagKnowledgeChunkMapper;
import com.codereview.lc4j.mapper.RagKnowledgeDocMapper;
import com.codereview.lc4j.rag.DocumentParser;
import com.codereview.lc4j.rag.RagIngestionService;
import com.codereview.lc4j.rag.RetrievalService;
import com.codereview.lc4j.rag.TextChunker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j @Service @RequiredArgsConstructor
public class RagKnowledgeService {

    private final RagKnowledgeDocMapper docMapper;
    private final RagKnowledgeChunkMapper chunkMapper;
    private final DocumentParser documentParser;
    private final TextChunker textChunker;
    private final RetrievalService retrievalService;
    private final RagIngestionService ingestionService;

    @Transactional
    public RagKnowledgeDoc uploadDoc(MultipartFile file) {
        String content = documentParser.parse(file);
        String fileName = file.getOriginalFilename();
        String format = fileName != null && fileName.contains(".") ? fileName.substring(fileName.lastIndexOf('.') + 1) : "txt";

        RagKnowledgeDoc doc = RagKnowledgeDoc.builder()
                .docName(fileName).docType("STANDARD").docLanguage("Java").docFormat(format)
                .docContent(content).docSummary(content.length() > 200 ? content.substring(0, 200) : content)
                .chunkCount(0).source("手动上传").docStatus(0).createBy("ADMIN")
                .createTime(LocalDateTime.now()).updateTime(LocalDateTime.now()).build();
        docMapper.insert(doc);

        // 框架版：一行入库替代手写版 4 个类 ~300 行
        java.util.Map<String, String> metadata = java.util.Map.of("docId", doc.getId().toString(), "docType", "STANDARD");
        ingestionService.ingestDocument(content, metadata);

        List<String> chunks = textChunker.chunk(content);
        doc.setChunkCount(chunks.size());
        doc.setDocStatus(1);
        docMapper.updateById(doc);
        log.info("文档上传完成: docId={}, 分块数={}", doc.getId(), chunks.size());
        return doc;
    }

    public List<RagKnowledgeDoc> listDocs(int page, int pageSize) {
        Page<RagKnowledgeDoc> p = new Page<>(page, pageSize);
        LambdaQueryWrapper<RagKnowledgeDoc> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(RagKnowledgeDoc::getCreateTime);
        return docMapper.selectPage(p, wrapper).getRecords();
    }

    public List<RagKnowledgeChunk> getChunks(Long docId) {
        return chunkMapper.selectByDocId(docId);
    }

    @Transactional
    public void deleteDoc(Long docId) {
        chunkMapper.delete(new LambdaQueryWrapper<RagKnowledgeChunk>().eq(RagKnowledgeChunk::getDocId, docId));
        docMapper.deleteById(docId);
        log.info("文档删除完成: docId={}", docId);
    }

    @Transactional
    public void reindexDoc(Long docId) {
        RagKnowledgeDoc doc = docMapper.selectById(docId);
        if (doc == null) return;
        chunkMapper.delete(new LambdaQueryWrapper<RagKnowledgeChunk>().eq(RagKnowledgeChunk::getDocId, docId));
        java.util.Map<String, String> metadata = java.util.Map.of("docId", doc.getId().toString(), "docType", doc.getDocType());
        ingestionService.ingestDocument(doc.getDocContent(), metadata);
        log.info("文档重建索引完成: docId={}", docId);
    }

    public RagSearchResultVO search(RagSearchRequest req) {
        JSONObject result = retrievalService.hybridSearch(req.getQueryText(), req.getTopK());
        var hits = result.getJSONArray("hits");
        List<RagSearchResultVO.HitItem> hitItems = new ArrayList<>();
        if (hits != null) {
            for (int i = 0; i < hits.size(); i++) {
                JSONObject h = hits.getJSONObject(i);
                hitItems.add(RagSearchResultVO.HitItem.builder()
                        .chunkId(h.getLong("chunkId")).docId(h.getLong("docId"))
                        .docName(h.getString("docName")).docType(h.getString("docType"))
                        .chunkContent(h.getString("chunkContent")).chunkSummary(h.getString("chunkSummary"))
                        .similarityScore(h.getDouble("similarityScore"))
                        .qualityScore(h.getBigDecimal("qualityScore"))
                        .isVerified(h.getBooleanValue("isVerified")).build());
            }
        }
        return RagSearchResultVO.builder()
                .queryText(req.getQueryText()).totalHits(result.getIntValue("totalHits"))
                .retrievalCostMs(result.getIntValue("retrievalCostMs")).hits(hitItems).build();
    }
}
