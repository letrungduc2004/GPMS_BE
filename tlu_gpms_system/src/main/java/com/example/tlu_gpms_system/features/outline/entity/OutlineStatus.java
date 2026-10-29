package com.example.tlu_gpms_system.features.outline.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Trạng thái của đề cương tốt nghiệp.
 */
@Getter
@RequiredArgsConstructor
public enum OutlineStatus {

    /**
     * Bản nháp: Sinh viên đang soạn thảo, chưa nộp chính thức.
     */
    DRAFT("Bản nháp"),

    /**
     * Đã nộp: Sinh viên đã nộp đề cương, đang chờ phân công hoặc chờ GV nhận xét.
     */
    SUBMITTED("Đã nộp"),

    /**
     * Đang nhận xét: Giáo viên nhận xét đang tiến hành đánh giá đề cương.
     */
    UNDER_REVIEW("Đang nhận xét"),

    /**
     * Yêu cầu chỉnh sửa: Giáo viên nhận xét yêu cầu sinh viên sửa đổi và nộp lại bản mới.
     */
    REQUEST_CHANGES("Yêu cầu chỉnh sửa"),

    /**
     * Đã duyệt: Đề cương đã đạt yêu cầu và được thông qua.
     */
    APPROVED("Đã duyệt"),

    /**
     * Từ chối: Đề cương bị từ chối hoặc không đạt chuẩn.
     */
    REJECTED("Không duyệt");

    private final String description;
}

