package com.example.tlu_gpms_system.features.score_config.repository;

import com.example.tlu_gpms_system.features.score_config.entity.rubric.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.entity.enums.EvaluationType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EvaluationTemplateRepository extends JpaRepository<EvaluationTemplate, Long> {

    Optional<EvaluationTemplate> findByPublicId(UUID publicId);

    /**
     * Rubric cùng loại có hiệu lực tại ngày date: effective_from <= date và (effective_to null hoặc >= date).
     * Rubric Nháp (effective_from null) bị loại. Các rubric cùng loại không chồng lấn nên tối đa 1 kết quả.
     */
    @Query("""
        SELECT t FROM EvaluationTemplate t
        WHERE t.type = :type
          AND t.effectiveFrom IS NOT NULL
          AND t.effectiveFrom <= :date
          AND (t.effectiveTo IS NULL OR t.effectiveTo >= :date)
    """)
    Optional<EvaluationTemplate> findEffective(@Param("type") EvaluationType type, @Param("date") LocalDate date);

    /**
     * Khóa toàn bộ rubric đã áp dụng cùng loại (SELECT ... FOR UPDATE), mới nhất đứng đầu.
     * Dùng khi Áp dụng / Đổi ngày / Hủy áp dụng để 2 thao tác đồng thời không tạo khoảng chồng lấn.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT t FROM EvaluationTemplate t
        WHERE t.type = :type AND t.effectiveFrom IS NOT NULL
        ORDER BY t.effectiveFrom DESC
    """)
    List<EvaluationTemplate> lockAppliedByType(@Param("type") EvaluationType type);
}
