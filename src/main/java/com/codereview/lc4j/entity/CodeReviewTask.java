package com.codereview.lc4j.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;
import java.time.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
@TableName("code_review_task")
public class CodeReviewTask {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String taskNo;
    private String codeName;
    private String codeType;
    private String originalCode;
    private String preprocessedCode;
    private Integer codeScore;
    private Integer highRiskCount;
    private Integer midRiskCount;
    private Integer lowRiskCount;
    private Integer ragHitCount;
    private String reviewSummary;
    private String ruleCheckJson;
    private String llmReviewJson;
    private String ragContextJson;
    private String reportJson;
    private Integer taskStatus;
    private String errorMsg;
    private String submitBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
