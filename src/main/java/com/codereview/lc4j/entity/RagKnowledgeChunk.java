package com.codereview.lc4j.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;
import java.math.*;
import java.time.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
@TableName("rag_knowledge_chunk")
public class RagKnowledgeChunk {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long docId;
    private Integer chunkIndex;
    private String chunkContent;
    private String chunkSummary;
    private Integer tokenCount;
    private String embedding;
    private String embeddingModel;
    private String metaTags;
    private Integer hitCount;
    private LocalDateTime lastHitTime;
    private BigDecimal qualityScore;
    private Integer isVerified;
    private Integer feedbackScore;
    private LocalDateTime createTime;
}
