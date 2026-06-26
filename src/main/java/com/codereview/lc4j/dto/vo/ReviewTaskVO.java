package com.codereview.lc4j.dto.vo;

import lombok.*;
import java.time.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class ReviewTaskVO {
    private Long id;
    private String taskNo;
    private String codeName;
    private String codeType;
    private Integer codeScore;
    private Integer highRiskCount;
    private Integer midRiskCount;
    private Integer lowRiskCount;
    private Integer ragHitCount;
    private String reviewSummary;
    private Integer taskStatus;
    private String errorMsg;
    private String submitBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
