package com.codereview.lc4j.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;
import java.time.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
@TableName("code_review_detail")
public class CodeReviewDetail {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private String riskLevel;
    private String problemType;
    private String lineNum;
    private String problemCode;
    private String problemDesc;
    private String riskEffect;
    private String optimizeSuggest;
    private String fixCode;
    private Long ragRefId;
    private String ragRefTitle;
    private String ragRefType;
    private Integer isFromRule;
    private Integer isFromLlm;
    private Integer sortOrder;
    private LocalDateTime createTime;
}
