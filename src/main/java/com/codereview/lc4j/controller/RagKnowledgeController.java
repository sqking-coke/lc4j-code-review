package com.codereview.lc4j.controller;

import com.codereview.lc4j.dto.request.RagFeedbackSubmitRequest;
import com.codereview.lc4j.dto.request.RagSearchRequest;
import com.codereview.lc4j.dto.vo.RagSearchResultVO;
import com.codereview.lc4j.dto.vo.Result;
import com.codereview.lc4j.entity.RagKnowledgeDoc;
import com.codereview.lc4j.rag.KnowledgeFeedbackService;
import com.codereview.lc4j.service.RagKnowledgeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/agent/rag")
@RequiredArgsConstructor
public class RagKnowledgeController {

    private final RagKnowledgeService knowledgeService;
    private final KnowledgeFeedbackService feedbackService;

    @PostMapping("/doc/upload")
    public Result<RagKnowledgeDoc> uploadDoc(@RequestParam("file") MultipartFile file) {
        return Result.ok(knowledgeService.uploadDoc(file));
    }

    @GetMapping("/doc/list")
    public Result<List<RagKnowledgeDoc>> listDocs(@RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "20") int pageSize) {
        return Result.ok(knowledgeService.listDocs(page, pageSize));
    }

    @GetMapping("/doc/chunks/{docId}")
    public Result<List<?>> getChunks(@PathVariable Long docId) {
        return Result.ok(knowledgeService.getChunks(docId));
    }

    @DeleteMapping("/doc/{docId}")
    public Result<Void> deleteDoc(@PathVariable Long docId) {
        knowledgeService.deleteDoc(docId);
        return Result.ok();
    }

    @PostMapping("/doc/{docId}/reindex")
    public Result<Void> reindexDoc(@PathVariable Long docId) {
        knowledgeService.reindexDoc(docId);
        return Result.ok();
    }

    @PostMapping("/search/test")
    public Result<RagSearchResultVO> search(@Valid @RequestBody RagSearchRequest req) {
        return Result.ok(knowledgeService.search(req));
    }

    @PostMapping("/feedback")
    public Result<Void> feedback(@RequestParam Long chunkId, @RequestParam int score) {
        feedbackService.submitFeedback(chunkId, score);
        return Result.ok();
    }

    @PostMapping("/feedback/submit")
    public Result<Void> submitFeedback(@Valid @RequestBody RagFeedbackSubmitRequest req) {
        feedbackService.submitReviewCaseToKnowledge(req.getTaskId(), req.getDetailId());
        return Result.ok();
    }
}
