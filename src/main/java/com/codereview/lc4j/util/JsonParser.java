package com.codereview.lc4j.util;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
public final class JsonParser {

    private JsonParser() {}

    public static List<JSONObject> parseProblems(String llmJsonResponse) {
        try {
            JSONObject json = JSON.parseObject(llmJsonResponse);
            JSONArray problems = json.getJSONArray("problems");
            if (problems == null || problems.isEmpty()) return Collections.emptyList();
            List<JSONObject> result = new ArrayList<>();
            for (int i = 0; i < problems.size(); i++) result.add(problems.getJSONObject(i));
            return result;
        } catch (Exception e) {
            log.error("解析LLM审查结果失败", e);
            return Collections.emptyList();
        }
    }

    public static int parseScore(String llmJsonResponse) {
        try {
            JSONObject json = JSON.parseObject(llmJsonResponse);
            Integer score = json.getInteger("overallScore");
            return score != null ? score : 60;
        } catch (Exception e) {
            log.error("解析评分失败", e);
            return 60;
        }
    }

    public static String parseSummary(String llmJsonResponse) {
        try {
            JSONObject json = JSON.parseObject(llmJsonResponse);
            return json.getString("summary");
        } catch (Exception e) {
            log.error("解析总结失败", e);
            return "审查完成，解析总结失败";
        }
    }

    public static List<Float> parseEmbedding(String embeddingJson) {
        return JSON.parseArray(embeddingJson, Float.class);
    }

    public static String toEmbeddingJson(List<Float> vector) {
        return JSON.toJSONString(vector);
    }

    public static String toJson(Object obj) {
        return JSON.toJSONString(obj);
    }

    public static <T> T fromJson(String json, Class<T> clazz) {
        return JSON.parseObject(json, clazz);
    }

    public static String cleanResponse(String content) {
        if (content == null) return "{}";
        String trimmed = content.trim();
        if (trimmed.startsWith("```json")) trimmed = trimmed.substring(7);
        if (trimmed.startsWith("```")) trimmed = trimmed.substring(3);
        if (trimmed.endsWith("```")) trimmed = trimmed.substring(0, trimmed.length() - 3);
        return trimmed.trim();
    }
}
