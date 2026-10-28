package com.example.tlu_gpms_system.features.outline.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 6 Mốc tiến trình tuần tự của đồ án tốt nghiệp (Stage-Gate Pipeline).
 * Sinh viên bắt buộc phải hoàn thành giai đoạn trước mới được mở quyền làm giai đoạn kế tiếp.
 */
@Getter
@RequiredArgsConstructor
public enum ThesisStage {

    /**
     * Giai đoạn 1: Đã hoàn tất phân công GVHD chính thức (TBM đã chốt danh sách).
     */
    STAGE_1_ADVISOR_ASSIGNED("Đã phân công GVHD", 1),

    /**
     * Giai đoạn 2: Đã chốt tên đề tài chính thức.
     */
    STAGE_2_TOPIC_CONFIRMED("Đã chốt tên đề tài", 2),

    /**
     * Giai đoạn 3: Đề cương đã được GV nhận xét duyệt ĐẠT.
     */
    STAGE_3_OUTLINE_APPROVED("Đã duyệt đề cương", 3),

    /**
     * Giai đoạn 4: Báo cáo final đã được GVHD duyệt cho phép ra phản biện.
     */
    STAGE_4_REPORT_APPROVED("Đã duyệt báo cáo", 4),

    /**
     * Giai đoạn 5: Đạt yêu cầu phản biện (được phép ra bảo vệ trước Hội đồng).
     */
    STAGE_5_REVIEW_PASSED("Đạt phản biện", 5),

    /**
     * Giai đoạn 6: Đã hoàn thành bảo vệ trước Hội đồng.
     */
    STAGE_6_DEFENSE_COMPLETED("Đã bảo vệ hội đồng", 6);

    private final String description;
    private final int order;
}
