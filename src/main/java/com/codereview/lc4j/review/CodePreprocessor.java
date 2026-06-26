package com.codereview.lc4j.review;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 代码预处理组件 —— 纯工程代码，框架不替代。
 */
@Slf4j
@Component
public class CodePreprocessor {

    @Value("${review.max-code-length:50000}")
    private int maxCodeLength;

    @Value("${review.code-chunk-size:8000}")
    private int codeChunkSize;

    private static final Pattern MULTI_BLANK_LINE = Pattern.compile("(?m)\\n{3,}");
    private static final Pattern MULTI_SPACE = Pattern.compile("[ \\t]+");

    public String preprocess(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) throw new IllegalArgumentException("代码内容不能为空");
        if (rawCode.length() > maxCodeLength) throw new IllegalArgumentException("代码长度超过限制: " + maxCodeLength + "字符");

        String result = rawCode;
        result = result.replace("\r\n", "\n").replace("\r", "\n");
        result = MULTI_BLANK_LINE.matcher(result).replaceAll("\n\n");
        result = MULTI_SPACE.matcher(result).replaceAll(" ");
        result = result.strip();

        if (result.isBlank()) throw new IllegalArgumentException("代码内容经预处理后为空");
        log.debug("代码预处理完成: 原始长度={}, 处理后长度={}", rawCode.length(), result.length());
        return result;
    }

    public List<String> chunkCode(String code) {
        List<String> chunks = new ArrayList<>();
        if (code.length() <= codeChunkSize) { chunks.add(code); return chunks; }
        String[] lines = code.split("\n");
        StringBuilder chunk = new StringBuilder();
        for (String line : lines) {
            if (chunk.length() + line.length() + 1 > codeChunkSize && chunk.length() > 0) {
                chunks.add(chunk.toString()); chunk = new StringBuilder();
            }
            chunk.append(line).append("\n");
        }
        if (!chunk.isEmpty()) chunks.add(chunk.toString());
        log.debug("代码分片完成: 总分片数={}", chunks.size());
        return chunks;
    }

    public String extractCodeSnippet(String code, String lineNum) {
        if (lineNum == null || lineNum.isBlank()) return code;
        String[] lines = code.split("\n");
        try {
            if (lineNum.contains("-")) {
                String[] parts = lineNum.split("-");
                int start = Math.max(0, Integer.parseInt(parts[0].trim()) - 1);
                int end = Math.min(lines.length, Integer.parseInt(parts[1].trim()));
                StringBuilder sb = new StringBuilder();
                for (int i = start; i < end; i++) sb.append(lines[i]).append("\n");
                return sb.toString();
            } else {
                int line = Integer.parseInt(lineNum.trim()) - 1;
                if (line >= 0 && line < lines.length) return lines[line];
            }
        } catch (NumberFormatException e) { log.warn("行号解析失败: {}", lineNum); }
        return code;
    }
}
