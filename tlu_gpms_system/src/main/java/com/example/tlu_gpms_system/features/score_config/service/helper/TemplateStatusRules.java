package com.example.tlu_gpms_system.features.score_config.service.helper;

import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;

import java.time.LocalDate;

/**
 * Quy tắc trạng thái hiển thị và quyền thao tác của rubric.
 *
 * Trạng thái KHÔNG lưu DB, suy ra từ ngày áp dụng so với ngày hiện tại:
 * - DRAFT     : effectiveFrom = null
 * - SCHEDULED : effectiveFrom > hôm nay
 * - ACTIVE    : effectiveFrom <= hôm nay và (effectiveTo = null hoặc effectiveTo >= hôm nay)
 * - EXPIRED   : effectiveTo < hôm nay
 */
public final class TemplateStatusRules {

    private TemplateStatusRules() {
    }

    public static TemplateDisplayStatus resolveStatus(LocalDate effectiveFrom, LocalDate effectiveTo, LocalDate today) {
        if (effectiveFrom == null) {
            return TemplateDisplayStatus.DRAFT;
        }
        if (effectiveFrom.isAfter(today)) {
            return TemplateDisplayStatus.SCHEDULED;
        }
        if (effectiveTo != null && effectiveTo.isBefore(today)) {
            return TemplateDisplayStatus.EXPIRED;
        }
        return TemplateDisplayStatus.ACTIVE;
    }

    // Sửa nội dung: Nháp, hoặc Sắp áp dụng nhưng chưa có phiếu chấm nào dùng
    public static boolean canEdit(TemplateDisplayStatus status, boolean hasSheets) {
        return status == TemplateDisplayStatus.DRAFT
                || (status == TemplateDisplayStatus.SCHEDULED && !hasSheets);
    }

    // Áp dụng: chỉ rubric Nháp và đã hợp lệ (tổng trọng số = 100%, nhóm nào cũng có tiêu chí)
    public static boolean canApply(TemplateDisplayStatus status, boolean readyToApply) {
        return status == TemplateDisplayStatus.DRAFT && readyToApply;
    }

    // Đổi ngày áp dụng: Sắp áp dụng, là rubric mới nhất của loại và chưa có phiếu chấm
    public static boolean canChangeEffectiveFrom(TemplateDisplayStatus status, boolean isLatest, boolean hasSheets) {
        return status == TemplateDisplayStatus.SCHEDULED && isLatest && !hasSheets;
    }

    // Hủy áp dụng (quay về Nháp): cùng điều kiện với đổi ngày áp dụng
    public static boolean canCancelApply(TemplateDisplayStatus status, boolean isLatest, boolean hasSheets) {
        return canChangeEffectiveFrom(status, isLatest, hasSheets);
    }

    // Xóa: chỉ rubric Nháp
    public static boolean canDelete(TemplateDisplayStatus status) {
        return status == TemplateDisplayStatus.DRAFT;
    }
}
