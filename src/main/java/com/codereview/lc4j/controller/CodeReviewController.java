package com.codereview.lc4j.controller;

import com.codereview.lc4j.dto.request.ReviewSubmitRequest;
import com.codereview.lc4j.dto.request.RuleSaveRequest;
import com.codereview.lc4j.dto.vo.Result;
import com.codereview.lc4j.dto.vo.ReviewReportVO;
import com.codereview.lc4j.dto.vo.ReviewStatisticsVO;
import com.codereview.lc4j.dto.vo.ReviewTaskVO;
import com.codereview.lc4j.entity.CodeReviewRule;
import com.codereview.lc4j.mapper.CodeReviewRuleMapper;
import com.codereview.lc4j.service.CodeReviewTaskService;
import com.codereview.lc4j.service.ReviewStatisticsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/agent/code/review")
@RequiredArgsConstructor
public class CodeReviewController {

    private final CodeReviewTaskService taskService;
    private final CodeReviewRuleMapper ruleMapper;
    private final ReviewStatisticsService statisticsService;

    @PostMapping("/submit")
    public Result<ReviewTaskVO> submit(@Valid @RequestBody ReviewSubmitRequest req) {
        return Result.ok(taskService.submitReview(req));
    }

    @GetMapping("/task/list")
    public Result<List<ReviewTaskVO>> listTasks(@RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "20") int pageSize) {
        return Result.ok(taskService.listTasks(page, pageSize));
    }

    @GetMapping("/task/{taskId}")
    public Result<ReviewTaskVO> getTask(@PathVariable Long taskId) {
        return Result.ok(taskService.getTaskById(taskId));
    }

    @GetMapping("/detail/{taskId}")
    public Result<List<?>> getDetails(@PathVariable Long taskId) {
        return Result.ok(taskService.getTaskDetails(taskId));
    }

    @GetMapping("/report/{taskId}")
    public Result<ReviewReportVO> getReport(@PathVariable Long taskId) {
        return Result.ok(taskService.getReport(taskId));
    }

    @PostMapping("/rule/save")
    public Result<CodeReviewRule> saveRule(@Valid @RequestBody RuleSaveRequest req) {
        CodeReviewRule rule = new CodeReviewRule();
        rule.setId(req.getId()); rule.setRuleName(req.getRuleName()); rule.setRuleType(req.getRuleType());
        rule.setRuleCategory(req.getRuleCategory()); rule.setRuleContent(req.getRuleContent());
        rule.setCheckPattern(req.getCheckPattern()); rule.setSeverity(req.getSeverity());
        rule.setLanguage(req.getLanguage()); rule.setExampleCode(req.getExampleCode());
        rule.setFixExample(req.getFixExample()); rule.setSortOrder(req.getSortOrder()); rule.setStatus(req.getStatus());
        if (rule.getId() != null) ruleMapper.updateById(rule);
        else ruleMapper.insert(rule);
        return Result.ok(rule);
    }

    @GetMapping("/rule/list")
    public Result<List<CodeReviewRule>> listRules() { return Result.ok(ruleMapper.selectList(null)); }

    @DeleteMapping("/rule/{ruleId}")
    public Result<Void> deleteRule(@PathVariable Long ruleId) { ruleMapper.deleteById(ruleId); return Result.ok(); }

    @GetMapping("/stat")
    public Result<ReviewStatisticsVO> statistics(@RequestParam(defaultValue = "7") int days) {
        return Result.ok(statisticsService.getStatistics(days));
    }
}
