package com.example.tlu_gpms_system.features.semester.dto.response;

import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.util.UUID;

// Một dòng rubric của học kỳ theo loại phiếu (B1). Học kỳ chưa có rubric loại này thì các field rubric = null
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SemesterEvaluationTemplateResponse {

    EvaluationType evaluationType;
    String evaluationTypeName;

    UUID templatePublicId;
    String templateName;

    @JsonFormat(pattern = "dd-MM-yyyy")
    LocalDate effectiveFrom;

    @JsonFormat(pattern = "dd-MM-yyyy")
    LocalDate effectiveTo;

    TemplateDisplayStatus displayStatus;
    String displayStatusName;

    // true khi học kỳ chưa có phiếu chấm loại này -> được đổi rubric (B2)
    Boolean canChange;
}
