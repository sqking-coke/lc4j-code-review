package com.codereview.lc4j.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

@Data
public class RagSearchRequest {
    @NotBlank private String queryText;
    private String retrievalMethod = "HYBRID";
    private Integer topK = 5;
}
