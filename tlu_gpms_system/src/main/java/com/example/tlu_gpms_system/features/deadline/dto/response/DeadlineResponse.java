package com.example.tlu_gpms_system.features.deadline.dto.response;

import com.example.tlu_gpms_system.features.deadline.entity.DeadlineScope;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO trả về thông tin chi tiết của một mốc thời hạn đồ án.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DeadlineResponse {

    // publicId của bản ghi SemesterDeadline
    UUID deadlineId;

    // publicId của DeadlineTemplate
    UUID templateId;

    // Tên mốc sự kiện (VD: "Đăng ký GVHD", "Chấm phản biện",...)
    String name;

    // Mã định danh mốc
    String code;

    // Giai đoạn: GIAO_NHAN, THUC_HIEN, DANH_GIA
    DeadlineStage stage;

    // Phạm vi: GLOBAL hoặc MAJOR_SPECIFIC
    DeadlineScope scope;

    // Thứ tự hiển thị
    Integer orderIndex;

    // Mô tả hướng dẫn
    String description;

    // publicId chuyên ngành (null nếu là mốc GLOBAL)
    UUID majorId;

    // Tên chuyên ngành (null nếu là mốc GLOBAL)
    String majorName;

    // Thời gian mở mốc
    LocalDateTime startDate;

    // Thời gian kết thúc / Hạn chót
    LocalDateTime endDate;

    // Trạng thái mốc (NOT_STARTED, IN_PROGRESS, COMPLETED, EXTENDED)
    DeadlineStatus status;
}

