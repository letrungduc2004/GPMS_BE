package com.example.tlu_gpms_system.features.defense.dto.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * Thư ký lưu nháp biên bản bảo vệ. Nội dung được để trống khi lưu nháp;
 * điều kiện bắt buộc chỉ kiểm tra lúc chốt biên bản (finalize).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseMinutesRequest {

    String presentationSummary;

    String qaContent;

    String councilConclusion;

    // null = chưa chọn (được khi lưu nháp, bị chặn khi chốt)
    Boolean revisionRequired;

    String revisionRequirement;
}
