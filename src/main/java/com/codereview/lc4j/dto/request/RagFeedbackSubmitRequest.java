package com.codereview.lc4j.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

@Data
public class RagFeedbackSubmitRequest {
    @NotNull private Long taskId;
    @NotNull private Long detailId;
    private String reviewComment;
}
