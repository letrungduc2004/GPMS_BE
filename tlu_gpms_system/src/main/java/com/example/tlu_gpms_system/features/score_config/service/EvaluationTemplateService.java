package com.example.tlu_gpms_system.features.score_config.service;

import com.example.tlu_gpms_system.features.score_config.entity.rubric.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.entity.enums.EvaluationType;

import java.time.LocalDate;
import java.util.Optional;

public interface EvaluationTemplateService {

    // ----- Dùng nội bộ cho feature khác (semester), không gắn quyền: method gọi tới đã kiểm tra quyền -----

    /**
     * Rubric loại type có hiệu lực tại ngày date (thường là start_date của học kỳ).
     * Rỗng nếu chưa có rubric nào áp dụng vào ngày đó.
     */
    Optional<EvaluationTemplate> findEffectiveTemplate(EvaluationType type, LocalDate date);

    /**
     * Học kỳ đã có phiếu chấm loại type chưa. Đã có thì không được đổi rubric loại đó của học kỳ.
     */
    boolean hasSheets(Long semesterId, EvaluationType type);
}
