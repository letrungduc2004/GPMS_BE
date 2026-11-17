package com.example.tlu_gpms_system.features.score_config.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.util.UUID;

// Số liệu cho hộp thoại xác nhận Áp dụng / Đổi ngày áp dụng rubric (A7)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationTemplateApplyPreviewResponse {

    // Ngày áp dụng đang xem trước
    @JsonFormat(pattern = "dd-MM-yyyy")
    LocalDate effectiveFrom;

    // Rubric liền trước cùng loại sẽ bị đóng (null nếu chưa có rubric nào áp dụng)
    UUID closingTemplatePublicId;

    String closingTemplateName;

    @JsonFormat(pattern = "dd-MM-yyyy")
    LocalDate closingTemplateEffectiveFrom;

    // Ngày kết thúc mới của rubric liền trước = effectiveFrom - 1 ngày
    @JsonFormat(pattern = "dd-MM-yyyy")
    LocalDate closingTemplateEffectiveTo;

    // Số học kỳ bắt đầu từ effectiveFrom, chưa có phiếu chấm loại này -> sẽ dùng rubric này
    long assignedSemesterCount;

    // Số học kỳ bắt đầu từ effectiveFrom nhưng đã có phiếu chấm loại này -> giữ rubric cũ
    long keptSemesterCount;
}
