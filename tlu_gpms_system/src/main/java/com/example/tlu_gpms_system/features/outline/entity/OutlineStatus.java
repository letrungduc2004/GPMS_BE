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
     * Đã nộp: Sinh viên đã nộp đề cương.
     */
    SUBMITTED("Đã nộp"),

    /**
     * Đã duyệt (Approved): Đề cương đã đạt yêu cầu và được thông qua.
     */
    APPROVED("Đã duyệt"),

    /**
     * Từ chối (Rejected): Đề cương bị từ chối / không đạt yêu cầu.
     */
    REJECTED("Từ chối");

    private final String description;
}
