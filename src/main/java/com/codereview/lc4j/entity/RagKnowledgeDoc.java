package com.codereview.lc4j.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;
import java.time.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
@TableName("rag_knowledge_doc")
public class RagKnowledgeDoc {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String docName;
    private String docType;
    private String docLanguage;
    private String docFormat;
    private String docContent;
    private String docSummary;
    private Integer chunkCount;
    private String source;
    private String docTags;
    private Integer docStatus;
    private String vectorStore;
    private String createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
