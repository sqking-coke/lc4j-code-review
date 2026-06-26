package com.codereview.lc4j.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codereview.lc4j.entity.RagKnowledgeChunk;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface RagKnowledgeChunkMapper extends BaseMapper<RagKnowledgeChunk> {

    @Update("UPDATE rag_knowledge_chunk SET hit_count = COALESCE(hit_count, 0) + 1, last_hit_time = NOW() WHERE id = #{id}")
    void incrementHitCount(@Param("id") Long id);

    @Select("SELECT * FROM rag_knowledge_chunk WHERE doc_id = #{docId} ORDER BY chunk_index")
    List<RagKnowledgeChunk> selectByDocId(@Param("docId") Long docId);

    @Select("SELECT * FROM rag_knowledge_chunk WHERE is_verified = 1")
    List<RagKnowledgeChunk> selectVerifiedChunks();
}
