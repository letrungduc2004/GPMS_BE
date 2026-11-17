package com.example.tlu_gpms_system.features.semester.dto.request;

import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

// Đổi tay rubric của học kỳ cho một loại phiếu (B2)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SemesterEvaluationTemplateRequest {

    @NotNull(message = "EVALUATION_TYPE_NULL")
    EvaluationType evaluationType;

    @NotNull(message = "EVALUATION_TEMPLATE_PUBLIC_ID_REQUIRED")
    UUID templatePublicId;
}
