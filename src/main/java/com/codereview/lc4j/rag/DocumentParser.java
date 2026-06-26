package com.codereview.lc4j.rag;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.text.TextContentRenderer;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 文档解析器 —— 纯工程代码，框架不替代（文件解析和 LLM 框架无关）。
 */
@Slf4j
@Component
public class DocumentParser {

    public String parse(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("文件为空");
        String fileName = file.getOriginalFilename();
        if (fileName == null) throw new IllegalArgumentException("文件名为空");

        String lowerName = fileName.toLowerCase();
        try {
            if (lowerName.endsWith(".md") || lowerName.endsWith(".markdown")) return parseMarkdown(file);
            if (lowerName.endsWith(".txt") || lowerName.endsWith(".java") || lowerName.endsWith(".py")
                    || lowerName.endsWith(".go") || lowerName.endsWith(".js") || lowerName.endsWith(".ts")
                    || lowerName.endsWith(".sql")) return parsePlainText(file);
            if (lowerName.endsWith(".pdf")) return parsePdf(file);
            if (lowerName.endsWith(".docx") || lowerName.endsWith(".doc")) return parseDocx(file);
            return parsePlainText(file);
        } catch (IOException e) {
            log.error("文档解析失败: {}", fileName, e);
            throw new RuntimeException("文档解析失败: " + e.getMessage(), e);
        }
    }

    private String parseMarkdown(MultipartFile file) throws IOException {
        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        Parser parser = Parser.builder().build();
        var document = parser.parse(content);
        return TextContentRenderer.builder().build().render(document);
    }

    private String parsePlainText(MultipartFile file) throws IOException {
        return new String(file.getBytes(), StandardCharsets.UTF_8);
    }

    private String parsePdf(MultipartFile file) throws IOException {
        var document = Loader.loadPDF(file.getBytes());
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setSortByPosition(true);
        return stripper.getText(document);
    }

    private String parseDocx(MultipartFile file) throws IOException {
        var doc = new XWPFDocument(file.getInputStream());
        StringBuilder sb = new StringBuilder();
        for (var para : doc.getParagraphs()) {
            String text = para.getText();
            if (text != null && !text.isBlank()) sb.append(text).append("\n");
        }
        doc.close();
        return sb.toString();
    }
}
