package com.example.tlu_gpms_system.features.score_config.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Trạng thái hiển thị của rubric. Không lưu DB: tính ra từ effective_from / effective_to so với ngày hôm nay
 * (xem TemplateStatusRules), nên không cần job đổi trạng thái khi đến ngày.
 */
@Getter
@RequiredArgsConstructor
public enum TemplateDisplayStatus {

    // effective_from = null
    DRAFT("Nháp"),

    // effective_from > hôm nay
    SCHEDULED("Sắp áp dụng"),

    // effective_from <= hôm nay và (effective_to = null hoặc effective_to >= hôm nay)
    ACTIVE("Đang áp dụng"),

    // effective_to < hôm nay
    EXPIRED("Hết áp dụng");

    private final String description;
}
