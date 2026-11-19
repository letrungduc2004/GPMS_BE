package com.example.tlu_gpms_system.features.score_config.repository;

import com.example.tlu_gpms_system.features.score_config.entity.enums.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.score_config.entity.evaluate.EvaluationSheet;
import com.example.tlu_gpms_system.features.score_config.entity.enums.EvaluationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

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

    // Phiếu của 1 giảng viên cho 1 đề tài theo loại (tối đa 1 phiếu theo UK)
    Optional<EvaluationSheet> findByThesisTopicIdAndEvaluatorIdAndType(Long thesisTopicId, Long evaluatorId, EvaluationType type);

    // Toàn bộ phiếu theo loại và trạng thái của 1 đề tài
    List<EvaluationSheet> findAllByThesisTopicIdAndTypeAndStatus(Long thesisTopicId, EvaluationType type, EvaluationSheetStatus status);

    // Toàn bộ phiếu theo loại của nhiều đề tài (dùng cho màn danh sách, tránh N+1)
    @Query("SELECT s FROM EvaluationSheet s WHERE s.thesisTopic.id IN :topicIds AND s.type = :type")
    List<EvaluationSheet> findAllByTopicIdsAndType(@Param("topicIds") Collection<Long> topicIds, @Param("type") EvaluationType type);

    // Toàn bộ phiếu (mọi loại) của 1 đề tài
    List<EvaluationSheet> findAllByThesisTopicId(Long thesisTopicId);
}
