package com.codereview.lc4j.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codereview.lc4j.dto.request.ReviewSubmitRequest;
import com.codereview.lc4j.dto.vo.ReviewReportVO;
import com.codereview.lc4j.dto.vo.ReviewTaskVO;
import com.codereview.lc4j.entity.CodeReviewDetail;
import com.codereview.lc4j.entity.CodeReviewTask;
import com.codereview.lc4j.mapper.CodeReviewDetailMapper;
import com.codereview.lc4j.mapper.CodeReviewTaskMapper;
import com.codereview.lc4j.review.AgentOrchestrator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j @Service @RequiredArgsConstructor
public class CodeReviewTaskService {

    private final CodeReviewTaskMapper taskMapper;
    private final CodeReviewDetailMapper detailMapper;
    private final AgentOrchestrator orchestrator;

    public ReviewTaskVO submitReview(ReviewSubmitRequest req) {
        CodeReviewTask task = orchestrator.createTask(req.getCodeContent(), req.getCodeName(), req.getCodeType(), req.getSubmitBy());
        orchestrator.executeReview(task);
        return toVO(task);
    }

    public ReviewTaskVO getTaskById(Long id) {
        CodeReviewTask task = taskMapper.selectById(id);
        return task != null ? toVO(task) : null;
    }

    public List<ReviewTaskVO> listTasks(int page, int pageSize) {
        Page<CodeReviewTask> p = new Page<>(page, pageSize);
        LambdaQueryWrapper<CodeReviewTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(CodeReviewTask::getCreateTime);
        return taskMapper.selectPage(p, wrapper).getRecords().stream().map(this::toVO).collect(Collectors.toList());
    }

    public List<JSONObject> getTaskDetails(Long taskId) {
        List<CodeReviewDetail> details = detailMapper.selectList(
                new LambdaQueryWrapper<CodeReviewDetail>().eq(CodeReviewDetail::getTaskId, taskId).orderByAsc(CodeReviewDetail::getSortOrder));
        return details.stream().map(d -> (JSONObject) JSON.toJSON(d)).collect(Collectors.toList());
    }

    public ReviewReportVO getReport(Long taskId) {
        CodeReviewTask task = taskMapper.selectById(taskId);
        if (task == null || task.getReportJson() == null) return null;
        return buildReportFromDb(task);
    }

    private ReviewReportVO buildReportFromDb(CodeReviewTask task) {
        JSONObject reportJson = JSON.parseObject(task.getReportJson());
        List<JSONObject> problemDetails = getTaskDetails(task.getId());

        List<ReviewReportVO.ProblemItem> items = new ArrayList<>();
        for (JSONObject p : problemDetails) {
            items.add(ReviewReportVO.ProblemItem.builder()
                    .detailId(p.getLong("id")).riskLevel(p.getString("riskLevel")).problemType(p.getString("problemType"))
                    .lineNum(p.getString("lineNum")).problemCode(p.getString("problemCode"))
                    .problemDesc(p.getString("problemDesc")).riskEffect(p.getString("riskEffect"))
                    .optimizeSuggest(p.getString("optimizeSuggest")).fixCode(p.getString("fixCode"))
                    .ragRefTitle(p.getString("ragRefTitle")).build());
        }

        return ReviewReportVO.builder()
                .taskId(task.getId()).taskNo(task.getTaskNo()).codeName(task.getCodeName()).codeType(task.getCodeType())
                .codeScore(task.getCodeScore()).reviewSummary(task.getReviewSummary())
                .riskSummary(ReviewReportVO.RiskSummary.builder()
                        .high(task.getHighRiskCount() != null ? task.getHighRiskCount() : 0)
                        .medium(task.getMidRiskCount() != null ? task.getMidRiskCount() : 0)
                        .low(task.getLowRiskCount() != null ? task.getLowRiskCount() : 0)
                        .total(items.size()).build())
                .problems(items).ragReferences(new ArrayList<>()).optimizeSummary("详见各问题优化方案").build();
    }

    private ReviewTaskVO toVO(CodeReviewTask t) {
        return ReviewTaskVO.builder().id(t.getId()).taskNo(t.getTaskNo()).codeName(t.getCodeName())
                .codeType(t.getCodeType()).codeScore(t.getCodeScore()).highRiskCount(t.getHighRiskCount())
                .midRiskCount(t.getMidRiskCount()).lowRiskCount(t.getLowRiskCount())
                .ragHitCount(t.getRagHitCount()).reviewSummary(t.getReviewSummary())
                .taskStatus(t.getTaskStatus()).errorMsg(t.getErrorMsg()).submitBy(t.getSubmitBy())
                .createTime(t.getCreateTime()).updateTime(t.getUpdateTime()).build();
    }
}
