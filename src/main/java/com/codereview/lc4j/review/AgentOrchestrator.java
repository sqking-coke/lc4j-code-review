package com.codereview.lc4j.review;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.codereview.lc4j.dto.vo.ReviewReportVO;
import com.codereview.lc4j.entity.CodeReviewDetail;
import com.codereview.lc4j.entity.CodeReviewTask;
import com.codereview.lc4j.mapper.CodeReviewDetailMapper;
import com.codereview.lc4j.mapper.CodeReviewTaskMapper;
import com.codereview.lc4j.rag.RetrievalService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Agent 核心调度器 —— LangChain4j 重写版。
 *
 * <p>核心变化：<strong>编排逻辑一行不改</strong>。8 步审查闭环保持不变，
 * LLM 调用通过 LLMCodeReviewer（内部已切换为 AiServices）执行。
 */
@Slf4j
@Component
public class AgentOrchestrator {

    private final CodeReviewTaskMapper taskMapper;
    private final CodeReviewDetailMapper detailMapper;
    private final CodePreprocessor preprocessor;
    private final RuleChecker ruleChecker;
    private final LLMCodeReviewer llmReviewer;
    private final CodeOptimizer codeOptimizer;
    private final ReportGenerator reportGenerator;
    private final RetrievalService retrievalService;

    @Value("${rag.final-topk:5}")
    private int ragTopK;

    public AgentOrchestrator(CodeReviewTaskMapper taskMapper, CodeReviewDetailMapper detailMapper,
                             CodePreprocessor preprocessor, RuleChecker ruleChecker,
                             LLMCodeReviewer llmReviewer, CodeOptimizer codeOptimizer,
                             ReportGenerator reportGenerator, RetrievalService retrievalService) {
        this.taskMapper = taskMapper;
        this.detailMapper = detailMapper;
        this.preprocessor = preprocessor;
        this.ruleChecker = ruleChecker;
        this.llmReviewer = llmReviewer;
        this.codeOptimizer = codeOptimizer;
        this.reportGenerator = reportGenerator;
        this.retrievalService = retrievalService;
    }

    @Async("reviewExecutor")
    public CompletableFuture<ReviewReportVO> executeReview(CodeReviewTask task) {
        try {
            log.info("===== Agent审查链路启动: taskNo={} =====", task.getTaskNo());

            String processed = preprocessor.preprocess(task.getOriginalCode());
            task.setPreprocessedCode(processed);
            taskMapper.updateById(task);

            List<JSONObject> ruleProblems = ruleChecker.check(processed);
            log.info("[Step2] 基础规则校验完成: 发现{}个问题", ruleProblems.size());

            List<JSONObject> ragContexts = new ArrayList<>();
            String ragSpecContext = null, ragCaseContext = null;
            try {
                JSONObject ragResult = retrievalService.hybridSearch(processed, ragTopK);
                ragContexts = retrievalService.buildRagContextList(ragResult);
                ragSpecContext = retrievalService.buildSpecContext(ragContexts);
                ragCaseContext = retrievalService.buildCaseContext(ragContexts);
                task.setRagHitCount(ragContexts.size());
                task.setRagContextJson(ragContexts.toString());
                log.info("[Step3] RAG检索完成: 命中{}条知识", ragContexts.size());
            } catch (Exception e) {
                log.warn("[Step3] RAG检索失败，降级为纯LLM审查: {}", e.getMessage());
                task.setRagHitCount(0);
            }

            LLMCodeReviewer.LLMReviewResult llmResult = llmReviewer.review(processed, ragSpecContext, ragCaseContext);
            task.setLlmReviewJson(llmResult.rawResponse());
            log.info("[Step4] LLM语义审查完成: 评分={}, 问题数={}", llmResult.score(), llmResult.problems().size());

            List<JSONObject> allProblems = mergeProblems(ruleProblems, llmResult.problems());
            log.info("[Step5] 问题聚合完成: 规则{}个 + LLM{}个 → 合并后{}个",
                    ruleProblems.size(), llmResult.problems().size(), allProblems.size());

            String bestPracticeContext = retrievalService.buildBestPracticeContext(ragContexts);
            List<JSONObject> optimizedProblems = codeOptimizer.generateOptimizations(allProblems, processed, bestPracticeContext);
            log.info("[Step6] 代码优化完成");

            ReviewReportVO report = reportGenerator.generateReport(
                    task.getId(), task.getTaskNo(), task.getCodeName(), task.getCodeType(),
                    llmResult.score() > 0 ? llmResult.score() : calculateRuleScore(ruleProblems),
                    llmResult.summary(), optimizedProblems, ragContexts);
            String reportJson = reportGenerator.toJson(report).toJSONString();
            log.info("[Step7] 报告生成完成");

            persistResults(task, allProblems, report, reportJson);
            updateTaskStatus(task, report, reportJson);
            log.info("===== Agent审查链路完成: taskNo={}, 评分={} =====", task.getTaskNo(), report.getCodeScore());

            return CompletableFuture.completedFuture(report);
        } catch (Exception e) {
            log.error("审查任务执行失败: taskNo={}", task.getTaskNo(), e);
            task.setTaskStatus(2);
            task.setErrorMsg(e.getMessage());
            task.setUpdateTime(LocalDateTime.now());
            taskMapper.updateById(task);
            throw new RuntimeException("审查任务失败: " + e.getMessage(), e);
        }
    }

    private List<JSONObject> mergeProblems(List<JSONObject> ruleProblems, List<JSONObject> llmProblems) {
        List<JSONObject> merged = new ArrayList<>(ruleProblems);
        for (JSONObject llm : llmProblems) {
            llm.put("isFromLlm", true);
            if (llm.get("isFromRule") == null) llm.put("isFromRule", false);
            boolean duplicate = false;
            for (JSONObject existing : merged) {
                if (isSimilarProblem(existing, llm)) { duplicate = true; enrichExisting(existing, llm); break; }
            }
            if (!duplicate) merged.add(llm);
        }
        return merged;
    }

    private boolean isSimilarProblem(JSONObject a, JSONObject b) {
        String lineA = a.getString("lineNum"), lineB = b.getString("lineNum");
        String typeA = a.getString("problemType"), typeB = b.getString("problemType");
        if (lineA != null && lineA.equals(lineB) && typeA != null && typeA.equals(typeB)) return true;
        String descA = a.getString("problemDesc"), descB = b.getString("problemDesc");
        if (descA != null && descB != null && descA.length() > 10) {
            int minLen = Math.min(descA.length(), descB.length());
            int matchChars = 0;
            for (int i = 0; i < minLen; i++) { if (descA.charAt(i) == descB.charAt(i)) matchChars++; }
            return (double) matchChars / minLen > 0.7;
        }
        return false;
    }

    private void enrichExisting(JSONObject existing, JSONObject llm) {
        if (existing.getString("fixCode") == null || existing.getString("fixCode").isBlank())
            existing.put("fixCode", llm.getString("fixCode"));
        if (existing.getString("optimizeSuggest") == null || existing.getString("optimizeSuggest").isBlank())
            existing.put("optimizeSuggest", llm.getString("optimizeSuggest"));
    }

    private int calculateRuleScore(List<JSONObject> ruleProblems) {
        int score = 100;
        for (JSONObject p : ruleProblems) {
            String level = p.getString("riskLevel");
            if ("HIGH".equalsIgnoreCase(level)) score -= 10;
            else if ("MEDIUM".equalsIgnoreCase(level)) score -= 5;
            else score -= 2;
        }
        return Math.max(score, 0);
    }

    @Transactional
    private void persistResults(CodeReviewTask task, List<JSONObject> problems, ReviewReportVO report, String reportJson) {
        int sortOrder = 0;
        for (JSONObject p : problems) {
            CodeReviewDetail detail = CodeReviewDetail.builder()
                    .taskId(task.getId()).riskLevel(p.getString("riskLevel")).problemType(p.getString("problemType"))
                    .lineNum(p.getString("lineNum")).problemCode(p.getString("problemCode"))
                    .problemDesc(p.getString("problemDesc")).riskEffect(p.getString("riskEffect"))
                    .optimizeSuggest(p.getString("optimizeSuggest")).fixCode(p.getString("fixCode"))
                    .ragRefId(p.getLong("matchedRuleId")).ragRefTitle(p.getString("ragRefTitle"))
                    .ragRefType(p.getString("ragRefType"))
                    .isFromRule(p.getBooleanValue("isFromRule", false) ? 1 : 0)
                    .isFromLlm(p.getBooleanValue("isFromLlm", false) ? 1 : 0)
                    .sortOrder(sortOrder++).createTime(LocalDateTime.now()).build();
            detailMapper.insert(detail);
        }
    }

    private void updateTaskStatus(CodeReviewTask task, ReviewReportVO report, String reportJson) {
        task.setCodeScore(report.getCodeScore());
        task.setHighRiskCount(report.getRiskSummary().getHigh());
        task.setMidRiskCount(report.getRiskSummary().getMedium());
        task.setLowRiskCount(report.getRiskSummary().getLow());
        task.setReviewSummary(report.getReviewSummary());
        task.setReportJson(reportJson);
        task.setTaskStatus(1);
        task.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(task);
    }

    public CodeReviewTask createTask(String codeContent, String codeName, String codeType, String submitBy) {
        CodeReviewTask task = CodeReviewTask.builder()
                .taskNo("CR-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8))
                .codeName(codeName).codeType(codeType != null ? codeType : "Java").originalCode(codeContent)
                .taskStatus(0).submitBy(submitBy).createTime(LocalDateTime.now()).updateTime(LocalDateTime.now()).build();
        taskMapper.insert(task);
        return task;
    }
}
