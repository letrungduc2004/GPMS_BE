package com.example.tlu_gpms_system.features.deadline.entity;

/**
 * Phân loại 3 giai đoạn quản lý đồ án tốt nghiệp:
 * - GIAO_NHAN: Giai đoạn 1 - Giao nhận đồ án (Phạm vi: GLOBAL)
 * - THUC_HIEN: Giai đoạn 2 - Thực hiện đồ án (Phạm vi: GLOBAL)
 * - DANH_GIA: Giai đoạn 3 - Đánh giá đồ án (Phạm vi: MAJOR_SPECIFIC)
 */
public enum DeadlineStage {
    GIAO_NHAN,
    THUC_HIEN,
    DANH_GIA
}

