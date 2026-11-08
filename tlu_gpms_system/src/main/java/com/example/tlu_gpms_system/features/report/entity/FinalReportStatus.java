package com.example.tlu_gpms_system.features.report.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Trạng thái của báo cáo tốt nghiệp cuối kỳ (Final Report).
 */
@Getter
@RequiredArgsConstructor
public enum FinalReportStatus {

    /**
     * Sinh viên đã nộp báo cáo cuối kỳ
     */
    PENDING("chờ duyệt"),

    /**
     * GVHD đã tải về báo cáo để xem xét
     */
    UNDER_REVIEW("GVHD đang xem xét"),

    /**
     * GVHD yêu cầu sinh viên chỉnh sửa, bổ sung
     */
    REQUEST_CHANGES("Yêu cầu chỉnh sửa"),

    /**
     * GVHD đã đánh giá / duyệt đạt yêu cầu
     */
    APPROVED("Đã duyệt đạt"),

    /**
     * Không đạt yêu cầu
     */
    REJECTED("Không đạt");

    private final String description;
}

