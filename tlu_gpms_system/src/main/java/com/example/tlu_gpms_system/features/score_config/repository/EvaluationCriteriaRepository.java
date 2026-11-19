package com.example.tlu_gpms_system.features.score_config.repository;

import com.example.tlu_gpms_system.features.score_config.entity.rubric.EvaluationCriteria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EvaluationCriteriaRepository extends JpaRepository<EvaluationCriteria, Long> {

    /**
     * Toàn bộ tiêu chí của 1 Rubric (kèm nhóm tiêu chí), sắp theo thứ tự nhóm rồi thứ tự tiêu chí.
     */
    @Query("""
        SELECT c FROM EvaluationCriteria c
        JOIN FETCH c.criteriaGroup g
        WHERE g.template.id = :templateId
        ORDER BY g.displayOrder ASC, c.displayOrder ASC
    """)
    List<EvaluationCriteria> findAllByTemplateIdWithGroup(@Param("templateId") Long templateId);
}
