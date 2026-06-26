package com.codereview.lc4j.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;
import java.time.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
@TableName("code_review_rule")
public class CodeReviewRule {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String ruleName;
    private String ruleType;
    private String ruleCategory;
    private String ruleContent;
    private String checkPattern;
    private String severity;
    private String language;
    private String exampleCode;
    private String fixExample;
    private Integer sortOrder;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
