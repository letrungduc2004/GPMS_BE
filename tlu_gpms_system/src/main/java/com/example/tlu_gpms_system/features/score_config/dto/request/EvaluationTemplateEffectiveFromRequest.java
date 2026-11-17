package com.example.tlu_gpms_system.features.score_config.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;

// Ngày áp dụng rubric: dùng cho Áp dụng (A8) và Đổi ngày áp dụng (A9)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationTemplateEffectiveFromRequest {

    @NotNull(message = "EVALUATION_EFFECTIVE_FROM_NULL")
    @JsonFormat(pattern = "yyyy-MM-dd")
    LocalDate effectiveFrom;
}
