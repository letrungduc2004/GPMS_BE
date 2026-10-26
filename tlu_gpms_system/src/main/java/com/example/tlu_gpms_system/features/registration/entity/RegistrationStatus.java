package com.example.tlu_gpms_system.features.registration.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Trạng thái của đơn đăng ký Giảng viên Hướng dẫn (GVHD).
 * Phục vụ cho:
 * 1. Màn hình Sinh viên xem lịch sử và trạng thái đơn đăng ký.
 * 2. Màn hình Giảng viên lọc và duyệt/từ chối đơn đăng ký.
 */
@Getter
@RequiredArgsConstructor
public enum RegistrationStatus {

    /**
     * Chờ duyệt: Sinh viên đã gửi đơn, chờ GVHD phản hồi.
     */
    PENDING("Chờ duyệt"),

    /**
     * Đã duyệt: Giảng viên đồng ý tiếp nhận hướng dẫn đồ án.
     */
    APPROVED("Đã duyệt"),

    /**
     * Đã từ chối: Giảng viên từ chối tiếp nhận (kèm lý do từ chối).
     */
    REJECTED("Đã từ chối"),

    /**
     * Đã hủy: Sinh viên chủ động hủy đơn khi đơn vẫn đang ở trạng thái PENDING.
     */
    CANCELLED("Đã hủy");

    private final String description;
}
