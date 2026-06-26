package com.codereview.lc4j.rag;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 智能文本分块组件 —— 纯工程代码，框架不替代（按段落边界切分策略）。
 */
@Slf4j
@Component
public class TextChunker {

    @Value("${rag.chunk-size:500}")
    private int chunkSize;
    @Value("${rag.chunk-overlap:80}")
    private int chunkOverlap;

    public List<String> chunk(String text) {
        if (text == null || text.isBlank()) return List.of();
        List<String> chunks = new ArrayList<>();
        String[] paragraphs = text.split("\n\n");

        StringBuilder current = new StringBuilder();
        int currentTokenEstimate = 0;

        for (String para : paragraphs) {
            String trimmed = para.trim();
            if (trimmed.isEmpty()) continue;
            int paraTokens = estimateTokens(trimmed);

            if (current.length() > 0 && currentTokenEstimate + paraTokens > chunkSize) {
                chunks.add(current.toString().trim());
                if (chunkOverlap > 0 && current.length() > chunkOverlap) {
                    String overlap = current.substring(Math.max(0, current.length() - chunkOverlap));
                    current = new StringBuilder(overlap);
                    currentTokenEstimate = estimateTokens(overlap);
                } else { current = new StringBuilder(); currentTokenEstimate = 0; }
            }
            if (!current.isEmpty()) current.append("\n\n");
            current.append(trimmed);
            currentTokenEstimate += paraTokens;
        }
        if (!current.isEmpty()) chunks.add(current.toString().trim());
        log.info("文本分块完成: 原文长度={}, 分块数={}", text.length(), chunks.size());
        return chunks;
    }

    private int estimateTokens(String text) {
        int chineseChars = 0, otherChars = 0;
        for (char c : text.toCharArray()) {
            if (Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
                    || Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS)
                chineseChars++;
            else otherChars++;
        }
        return chineseChars + (otherChars / 4) + 1;
    }
}
