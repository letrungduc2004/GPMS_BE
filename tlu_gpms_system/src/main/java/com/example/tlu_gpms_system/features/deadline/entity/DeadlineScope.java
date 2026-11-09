package com.example.tlu_gpms_system.features.deadline.entity;

/**
 * Phạm vi áp dụng của mốc thời hạn (Deadline):
 * - GLOBAL: Áp dụng chung cho toàn bộ chuyên ngành đào tạo (major_id = NULL)
 * - MAJOR_SPECIFIC: Áp dụng riêng biệt theo từng chuyên ngành đào tạo (major_id mang giá trị cụ thể)
 */
public enum DeadlineScope {
    GLOBAL,
    MAJOR_SPECIFIC
}

