package com.codereview.lc4j.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;
import java.time.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
@TableName("rag_retrieval_log")
public class RagRetrievalLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private String queryText;
    private String retrievalMethod;
    private Integer topK;
    private String resultChunkIds;
    private String similarityScores;
    private Integer retrievalCostMs;
    private Integer isHit;
    private Integer hitCount;
    private LocalDateTime createTime;
}
