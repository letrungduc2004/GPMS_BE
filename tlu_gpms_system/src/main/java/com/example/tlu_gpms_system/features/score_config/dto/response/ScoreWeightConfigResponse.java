package com.example.tlu_gpms_system.features.score_config.dto.response;

import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Cấu hình trọng số 3 đầu điểm, dùng cho cả danh sách và chi tiết (mỗi cấu hình chỉ có vài field).
 * Trạng thái và cờ thao tác do Service tính theo ngày hiện tại và phiếu chấm đã nộp.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ScoreWeightConfigResponse {

    UUID publicId;
    String name;

    BigDecimal advisorWeight;
    BigDecimal examinerWeight;
    BigDecimal councilWeight;

    // null khi cấu hình là Nháp
    TemplateSemesterResponse fromSemester;

    // null = chưa xác định kỳ kết thúc
    TemplateSemesterResponse toSemester;

    // Nháp / Sắp áp dụng / Đang áp dụng / Hết áp dụng
    TemplateDisplayStatus displayStatus;
    String displayStatusName;

    // Phiên bản bản ghi, FE gửi lại khi sửa
    Long version;

    // Khoảng kỳ áp dụng đã có phiếu chấm nộp chính thức (đã khóa sửa trọng số)
    Boolean hasSubmittedSheets;

    Boolean canEdit;
    Boolean canApply;
    Boolean canChangeFromSemester;
    Boolean canChangeToSemester;
    Boolean canCancelApply;
    Boolean canDelete;

    String createdByName;
    String updatedByName;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
}
