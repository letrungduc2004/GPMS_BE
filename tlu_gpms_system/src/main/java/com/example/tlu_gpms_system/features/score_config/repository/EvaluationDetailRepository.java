package com.example.tlu_gpms_system.features.score_config.repository;

import com.example.tlu_gpms_system.features.score_config.entity.evaluate.EvaluationDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EvaluationDetailRepository extends JpaRepository<EvaluationDetail, Long> {

    List<EvaluationDetail> findAllByEvaluationSheetId(Long sheetId);
}
