package com.example.tlu_gpms_system.features.score_config.repository;

import com.example.tlu_gpms_system.features.score_config.entity.evaluate.EvaluationSheet;
import com.example.tlu_gpms_system.features.score_config.entity.enums.EvaluationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface EvaluationSheetRepository extends JpaRepository<EvaluationSheet, Long> {

    // Rubric đã có phiếu chấm nào dùng chưa (đã có thì không được sửa nội dung / đổi ngày / hủy áp dụng)
    boolean existsByTemplateId(Long templateId);

    /**
     * Học kỳ đã có phiếu chấm loại type chưa. JOIN sang ThesisTopic (feature outline) chỉ để đọc.
     */
    @Query("""
        SELECT COUNT(s) > 0 FROM EvaluationSheet s
        WHERE s.thesisTopic.semester.id = :semesterId AND s.type = :type
    """)
    boolean existsBySemesterIdAndType(@Param("semesterId") Long semesterId, @Param("type") EvaluationType type);
}
