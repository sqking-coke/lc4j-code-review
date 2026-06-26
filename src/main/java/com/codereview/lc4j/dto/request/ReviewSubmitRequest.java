package com.codereview.lc4j.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

@Data
public class ReviewSubmitRequest {
    @NotBlank @Size(max = 50000)
    private String codeContent;
    private String codeName;
    private String codeType = "Java";
    private String submitBy;
}
