package com.codereview.lc4j.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

@Data
public class RuleSaveRequest {
    private Long id;
    @NotBlank private String ruleName;
    @NotBlank private String ruleType;
    private String ruleCategory = "BASIC";
    @NotBlank private String ruleContent;
    private String checkPattern;
    private String severity = "MEDIUM";
    private String language = "Java";
    private String exampleCode;
    private String fixExample;
    private Integer sortOrder = 0;
    private Integer status = 1;
}
