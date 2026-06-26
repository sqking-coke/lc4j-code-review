package com.codereview.lc4j.review;

import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.codereview.lc4j.entity.CodeReviewRule;
import com.codereview.lc4j.mapper.CodeReviewRuleMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 基础硬规则校验组件 —— 纯后端正则匹配，不依赖 LLM，是整个审查体系的兜底保障层。
 * 框架不替代（规则引擎和 LLM 框架无关）。
 */
@Slf4j
@Component
public class RuleChecker {

    private final CodeReviewRuleMapper ruleMapper;

    public RuleChecker(CodeReviewRuleMapper ruleMapper) {
        this.ruleMapper = ruleMapper;
    }

    public List<JSONObject> check(String code) {
        List<JSONObject> problems = new ArrayList<>();
        List<CodeReviewRule> rules = ruleMapper.selectList(
                new LambdaQueryWrapper<CodeReviewRule>()
                        .eq(CodeReviewRule::getStatus, 1)
                        .eq(CodeReviewRule::getRuleCategory, "BASIC")
                        .orderByAsc(CodeReviewRule::getSortOrder));

        for (CodeReviewRule rule : rules) {
            try {
                problems.addAll(checkRule(code, rule));
            } catch (Exception e) {
                log.warn("规则校验异常: rule={}, error={}", rule.getRuleName(), e.getMessage());
            }
        }
        log.info("基础规则校验完成: 检查{}条规则, 发现{}个问题", rules.size(), problems.size());
        return problems;
    }

    private List<JSONObject> checkRule(String code, CodeReviewRule rule) {
        List<JSONObject> problems = new ArrayList<>();
        if (rule.getCheckPattern() == null || rule.getCheckPattern().isBlank()) return problems;

        try {
            Pattern pattern = Pattern.compile(rule.getCheckPattern());
            Matcher matcher = pattern.matcher(code);
            String[] lines = code.split("\n");

            while (matcher.find()) {
                int lineNum = findLineNumber(code, matcher.start());
                String problemLine = (lineNum > 0 && lineNum <= lines.length) ? lines[lineNum - 1].trim() : "";

                JSONObject problem = new JSONObject();
                problem.put("lineNum", String.valueOf(lineNum));
                problem.put("problemType", rule.getRuleType());
                problem.put("riskLevel", rule.getSeverity());
                problem.put("problemCode", problemLine);
                problem.put("problemDesc", rule.getRuleContent());
                problem.put("riskEffect", "违反" + rule.getRuleName() + "规则");
                problem.put("optimizeSuggest", rule.getFixExample() != null ? rule.getFixExample() : "");
                problem.put("fixCode", rule.getFixExample() != null ? rule.getFixExample() : "");
                problem.put("matchedRuleId", rule.getId());
                problem.put("matchedRuleName", rule.getRuleName());
                problem.put("isFromRule", true);
                problems.add(problem);
            }
        } catch (Exception e) {
            log.warn("规则[{}]正则匹配异常: {}", rule.getRuleName(), e.getMessage());
        }
        return problems;
    }

    private int findLineNumber(String code, int pos) {
        int lineNum = 1;
        for (int i = 0; i < pos && i < code.length(); i++) {
            if (code.charAt(i) == '\n') lineNum++;
        }
        return lineNum;
    }
}
