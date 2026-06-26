package com.codereview.lc4j.review;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.codereview.lc4j.dto.vo.ReviewReportVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 审查报告生成组件 —— LangChain4j 重写版。
 *
 * <p>核心变化：LLM 调用通过 LLMCodeReviewer，其内部使用 AiServices。
 */
@Slf4j
@Component
public class ReportGenerator {

    private final LLMCodeReviewer llmReviewer;

    public ReportGenerator(LLMCodeReviewer llmReviewer) {
        this.llmReviewer = llmReviewer;
    }

    public ReviewReportVO generateReport(Long taskId, String taskNo, String codeName, String codeType,
                                          int score, String summary, List<JSONObject> problems,
                                          List<JSONObject> ragContexts) {
        int high = 0, mid = 0, low = 0;
        List<ReviewReportVO.ProblemItem> items = new ArrayList<>();

        for (JSONObject p : problems) {
            String riskLevel = p.getString("riskLevel");
            if ("HIGH".equalsIgnoreCase(riskLevel)) high++;
            else if ("MEDIUM".equalsIgnoreCase(riskLevel)) mid++;
            else low++;

            items.add(ReviewReportVO.ProblemItem.builder()
                    .detailId(p.getLong("detailId"))
                    .riskLevel(riskLevel)
                    .problemType(p.getString("problemType"))
                    .lineNum(p.getString("lineNum"))
                    .problemCode(p.getString("problemCode"))
                    .problemDesc(p.getString("problemDesc"))
                    .riskEffect(p.getString("riskEffect"))
                    .optimizeSuggest(p.getString("optimizeSuggest"))
                    .fixCode(p.getString("fixCode"))
                    .ragRefTitle(p.getString("ragRefTitle"))
                    .build());
        }

        List<ReviewReportVO.RagReference> ragRefs = new ArrayList<>();
        if (ragContexts != null) {
            for (JSONObject ctx : ragContexts) {
                ragRefs.add(ReviewReportVO.RagReference.builder()
                        .title(ctx.getString("title"))
                        .type(ctx.getString("type"))
                        .content(ctx.getString("content"))
                        .build());
            }
        }

        String reportSummary = summary;
        if (reportSummary == null || reportSummary.isBlank()) {
            String problemsSummary = items.stream()
                    .limit(5)
                    .map(i -> "[" + i.getRiskLevel() + "][" + i.getProblemType() + "] " + i.getProblemDesc())
                    .collect(Collectors.joining("\n"));
            reportSummary = llmReviewer.generateReviewSummary(score, high, mid, low, problemsSummary);
        }

        return ReviewReportVO.builder()
                .taskId(taskId).taskNo(taskNo).codeName(codeName).codeType(codeType)
                .codeScore(score).reviewSummary(reportSummary)
                .riskSummary(ReviewReportVO.RiskSummary.builder()
                        .high(high).medium(mid).low(low).total(high + mid + low).build())
                .problems(items).ragReferences(ragRefs).optimizeSummary("详见各问题优化方案").build();
    }

    public JSONObject toJson(ReviewReportVO report) {
        return (JSONObject) JSON.toJSON(report);
    }

    public JSONObject buildReportJson(ReviewReportVO report, List<JSONObject> rawProblems) {
        JSONObject json = new JSONObject();
        json.put("taskId", report.getTaskId());
        json.put("taskNo", report.getTaskNo());
        json.put("codeScore", report.getCodeScore());
        json.put("reviewSummary", report.getReviewSummary());
        json.put("riskSummary", JSON.toJSON(report.getRiskSummary()));
        JSONArray problemsJson = new JSONArray();
        for (ReviewReportVO.ProblemItem item : report.getProblems()) problemsJson.add(JSON.toJSON(item));
        json.put("problems", problemsJson);
        return json;
    }
}
