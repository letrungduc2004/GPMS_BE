package com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.grade_capstone.repository.ThesisScoreRepository;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.EvaluationSheetCommandService;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.ThesisScoreService;
import com.example.tlu_gpms_system.features.grade_capstone.service.helper.EvaluationScoreCalculator;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.score_config.entity.ScoreWeightConfig;
import com.example.tlu_gpms_system.features.score_config.service.ScoreWeightConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ThesisScoreServiceImpl implements ThesisScoreService {

    private final ThesisScoreRepository thesisScoreRepository;
    private final EvaluationSheetCommandService evaluationSheetCommandService;
    // Cấu hình trọng số thuộc feature score_config: chỉ gọi qua service
    private final ScoreWeightConfigService scoreWeightConfigService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAdvisorScore(ThesisTopic topic, BigDecimal advisorScore) {
        // Lấy (và khóa đọc) cấu hình trọng số TRƯỚC khi khóa dòng điểm: cùng thứ tự khóa với thao tác cấu hình
        ScoreWeightConfig config = scoreWeightConfigService.findEffectiveForScoring(topic.getSemester()).orElse(null);
        ThesisScore thesisScore = lockOrCreate(topic);
        thesisScore.setAdvisorScore(advisorScore);
        applyWeights(thesisScore, config);
        thesisScoreRepository.save(thesisScore);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recalculateFinalScores(Collection<Long> semesterIds, ScoreWeightConfig config) {
        if (semesterIds == null || semesterIds.isEmpty()) {
            return;
        }
        List<ThesisScore> scores = thesisScoreRepository.findBySemesterIdsForUpdate(semesterIds);
        for (ThesisScore score : scores) {
            applyWeights(score, config);
        }
        thesisScoreRepository.saveAll(scores);
    }

    /**
     * Lưu bản chụp trọng số của cấu hình và tính lại điểm Tổng kết.
     * config = null (kỳ chưa có cấu hình) -> xóa trọng số, finalScore = null.
     */
    private void applyWeights(ThesisScore thesisScore, ScoreWeightConfig config) {
        thesisScore.setAdvisorWeight(config == null ? null : config.getAdvisorWeight());
        thesisScore.setExaminerWeight(config == null ? null : config.getExaminerWeight());
        thesisScore.setCouncilWeight(config == null ? null : config.getCouncilWeight());
        thesisScore.setFinalScore(EvaluationScoreCalculator.finalScore(
                thesisScore.getAdvisorScore(), thesisScore.getExaminerScore(), thesisScore.getCouncilScore(),
                thesisScore.getAdvisorWeight(), thesisScore.getExaminerWeight(), thesisScore.getCouncilWeight()));
    }

    /**
     * Lấy dòng điểm của đề tài và khóa lại; chưa có thì tạo trước rồi mới khóa.
     * - Kiểm tra bằng đọc thường (không khóa), vì FOR UPDATE trên dòng chưa có chỉ tạo gap lock,
     *   gap lock còn chặn luôn lệnh INSERT của chính transaction tạo dòng bên dưới.
     * - Tạo dòng trong transaction riêng (REQUIRES_NEW) và commit ngay; nếu request khác đã tạo trước thì
     *   bỏ qua lỗi trùng, transaction hiện tại vẫn dùng tiếp được.
     * - Khi khóa: FOR UPDATE luôn đọc bản mới nhất đã commit (không đọc snapshot), nên thấy được điểm phần khác vừa ghi.
     */
    private ThesisScore lockOrCreate(ThesisTopic topic) {
        if (!thesisScoreRepository.existsByThesisTopicId(topic.getId())) {
            try {
                evaluationSheetCommandService.createThesisScore(topic);
            } catch (DataIntegrityViolationException e) {
                log.debug("Dòng điểm tổng hợp của đề tài {} đã được request khác tạo trước", topic.getId());
            }
        }
        return thesisScoreRepository.findByThesisTopicIdForUpdate(topic.getId())
                .orElseThrow(() -> new AppException(ErrorCode.SYSTEM_ERROR));
    }
}
