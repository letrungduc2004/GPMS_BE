package com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.grade_capstone.repository.ThesisScoreRepository;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.EvaluationSheetCommandService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.score_config.entity.ScoreWeightConfig;
import com.example.tlu_gpms_system.features.score_config.service.ScoreWeightConfigService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class ThesisScoreServiceImplTest {

    @Mock
    private ThesisScoreRepository thesisScoreRepository;
    @Mock
    private EvaluationSheetCommandService evaluationSheetCommandService;
    @Mock
    private ScoreWeightConfigService scoreWeightConfigService;

    @InjectMocks
    private ThesisScoreServiceImpl thesisScoreService;

    private static final Long TOPIC_ID = 50L;

    private final ThesisTopic topic = ThesisTopic.builder().id(TOPIC_ID).build();

    private ThesisScore score(String advisor, String examiner, String council) {
        return ThesisScore.builder().id(300L).thesisTopic(topic)
                .advisorScore(advisor != null ? new BigDecimal(advisor) : null)
                .examinerScore(examiner != null ? new BigDecimal(examiner) : null)
                .councilScore(council != null ? new BigDecimal(council) : null)
                .build();
    }

    // Cấu hình trọng số HD 30%, PB 30%, HĐ 40%
    private ScoreWeightConfig weightConfig() {
        return ScoreWeightConfig.builder().id(1L)
                .advisorWeight(new BigDecimal("30"))
                .examinerWeight(new BigDecimal("30"))
                .councilWeight(new BigDecimal("40"))
                .build();
    }

    // ===== updateAdvisorScore =====

    @Test
    @UnitTestCase(id = "UTC610", method = "updateAdvisorScore", type = Type.NORMAL,
            precondition = "Đề tài đã có dòng ThesisScore với examinerScore 7.0, councilScore 8.0, finalScore 7.9 (phần bảo vệ đã tính); "
                    + "kỳ có cấu hình trọng số HD 30 / PB 30 / HĐ 40",
            input = "topic = đề tài id 50; advisorScore = 8.4",
            returns = "Không tạo dòng mới; lấy cấu hình trọng số TRƯỚC khi khóa dòng, ghi advisorScore 8.4, "
                    + "giữ nguyên examinerScore 7.0 / councilScore 8.0, lưu trọng số 30/30/40, "
                    + "KHÔNG đổi finalScore (giữ 7.9, điểm Tổng kết theo QĐ1305 do phần bảo vệ tính); gọi save 1 lần")
    void UTC610_updateAdvisorScore_rowExists_lockAndKeepOtherScores() {
        ThesisScore existing = score(null, "7.0", "8.0");
        existing.setFinalScore(new BigDecimal("7.9"));
        when(scoreWeightConfigService.findEffectiveForScoring(any())).thenReturn(Optional.of(weightConfig()));
        when(thesisScoreRepository.existsByThesisTopicId(TOPIC_ID)).thenReturn(true);
        when(thesisScoreRepository.findByThesisTopicIdForUpdate(TOPIC_ID)).thenReturn(Optional.of(existing));

        thesisScoreService.updateAdvisorScore(topic, new BigDecimal("8.4"));

        verify(evaluationSheetCommandService, never()).createThesisScore(any());
        assertThat(existing.getAdvisorScore()).isEqualTo(new BigDecimal("8.4"));
        assertThat(existing.getExaminerScore()).isEqualTo(new BigDecimal("7.0"));
        assertThat(existing.getCouncilScore()).isEqualTo(new BigDecimal("8.0"));
        assertThat(existing.getAdvisorWeight()).isEqualTo(new BigDecimal("30"));
        assertThat(existing.getCouncilWeight()).isEqualTo(new BigDecimal("40"));
        assertThat(existing.getFinalScore()).isEqualTo(new BigDecimal("7.9"));
        InOrder order = inOrder(scoreWeightConfigService, thesisScoreRepository);
        order.verify(scoreWeightConfigService).findEffectiveForScoring(any());
        order.verify(thesisScoreRepository).findByThesisTopicIdForUpdate(TOPIC_ID);
        verify(thesisScoreRepository).save(existing);
    }

    @Test
    @UnitTestCase(id = "UTC611", method = "updateAdvisorScore", type = Type.NORMAL,
            precondition = "Đề tài chưa có dòng ThesisScore; sau khi tạo, findByThesisTopicIdForUpdate trả về dòng rỗng vừa tạo",
            input = "topic = đề tài id 50; advisorScore = 8.4",
            returns = "Gọi createThesisScore(topic) TRƯỚC rồi mới khóa dòng; advisorScore 8.4, finalScore vẫn null (không tính ở đây)")
    void UTC611_updateAdvisorScore_rowNotExists_createThenLock() {
        ThesisScore created = score(null, null, null);
        when(thesisScoreRepository.existsByThesisTopicId(TOPIC_ID)).thenReturn(false);
        when(thesisScoreRepository.findByThesisTopicIdForUpdate(TOPIC_ID)).thenReturn(Optional.of(created));

        thesisScoreService.updateAdvisorScore(topic, new BigDecimal("8.4"));

        InOrder order = inOrder(evaluationSheetCommandService, thesisScoreRepository);
        order.verify(evaluationSheetCommandService).createThesisScore(topic);
        order.verify(thesisScoreRepository).findByThesisTopicIdForUpdate(TOPIC_ID);
        assertThat(created.getAdvisorScore()).isEqualTo(new BigDecimal("8.4"));
        assertThat(created.getFinalScore()).isNull();
        verify(thesisScoreRepository).save(created);
    }

    @Test
    @UnitTestCase(id = "UTC612", method = "updateAdvisorScore", type = Type.NORMAL,
            precondition = "Đề tài chưa có dòng ThesisScore (theo đọc thường); createThesisScore ném DataIntegrityViolationException "
                    + "vì request khác (vd phần Phản biện) vừa tạo dòng với examinerScore 6.5",
            input = "topic = đề tài id 50; advisorScore = 8.4",
            returns = "Không ném lỗi; khóa dòng do request kia tạo, ghi advisorScore 8.4 và giữ examinerScore 6.5")
    void UTC612_updateAdvisorScore_createDuplicate_ignoreAndLockExistingRow() {
        ThesisScore createdByOther = score(null, "6.5", null);
        when(thesisScoreRepository.existsByThesisTopicId(TOPIC_ID)).thenReturn(false);
        doThrow(new DataIntegrityViolationException("Duplicate entry"))
                .when(evaluationSheetCommandService).createThesisScore(topic);
        when(thesisScoreRepository.findByThesisTopicIdForUpdate(TOPIC_ID)).thenReturn(Optional.of(createdByOther));

        thesisScoreService.updateAdvisorScore(topic, new BigDecimal("8.4"));

        assertThat(createdByOther.getAdvisorScore()).isEqualTo(new BigDecimal("8.4"));
        assertThat(createdByOther.getExaminerScore()).isEqualTo(new BigDecimal("6.5"));
        assertThat(createdByOther.getFinalScore()).isNull();
        verify(thesisScoreRepository).save(createdByOther);
    }

    @Test
    @UnitTestCase(id = "UTC613", method = "updateAdvisorScore", type = Type.ABNORMAL,
            precondition = "Đề tài chưa có dòng ThesisScore; createThesisScore chạy xong nhưng findByThesisTopicIdForUpdate vẫn trả về rỗng",
            input = "topic = đề tài id 50; advisorScore = 8.4",
            exception = "AppException: SYSTEM_ERROR (\"Hệ thống không phản hồi\")")
    void UTC613_updateAdvisorScore_rowMissingAfterCreate_throwAppException() {
        when(thesisScoreRepository.existsByThesisTopicId(TOPIC_ID)).thenReturn(false);
        when(thesisScoreRepository.findByThesisTopicIdForUpdate(TOPIC_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> thesisScoreService.updateAdvisorScore(topic, new BigDecimal("8.4")))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SYSTEM_ERROR);
        verify(thesisScoreRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC630", method = "updateAdvisorScore", type = Type.NORMAL,
            precondition = "Đề tài đã có dòng ThesisScore với examinerScore 7.0, councilScore 8.0; "
                    + "finalScore 7.9; kỳ CHƯA có cấu hình trọng số (findEffectiveForScoring trả rỗng)",
            input = "topic = đề tài id 50; advisorScore = 8.4",
            returns = "Ghi advisorScore 8.4; trọng số = null; finalScore giữ 7.9 (không phụ thuộc trọng số)")
    void UTC630_updateAdvisorScore_noWeightConfig_keepFinalScore() {
        ThesisScore existing = score(null, "7.0", "8.0");
        existing.setFinalScore(new BigDecimal("7.9"));
        when(scoreWeightConfigService.findEffectiveForScoring(any())).thenReturn(Optional.empty());
        when(thesisScoreRepository.existsByThesisTopicId(TOPIC_ID)).thenReturn(true);
        when(thesisScoreRepository.findByThesisTopicIdForUpdate(TOPIC_ID)).thenReturn(Optional.of(existing));

        thesisScoreService.updateAdvisorScore(topic, new BigDecimal("8.4"));

        assertThat(existing.getAdvisorScore()).isEqualTo(new BigDecimal("8.4"));
        assertThat(existing.getAdvisorWeight()).isNull();
        assertThat(existing.getFinalScore()).isEqualTo(new BigDecimal("7.9"));
        verify(thesisScoreRepository).save(existing);
    }

    // ===== refreshWeightSnapshots =====

    @Test
    @UnitTestCase(id = "UTC631", method = "refreshWeightSnapshots", type = Type.NORMAL,
            precondition = "Kỳ id 7 có 2 dòng điểm: dòng A đủ 3 điểm 8.4 / 7.0 / 8.0 và finalScore 7.9, dòng B chỉ có advisorScore 9.0",
            input = "semesterIds = [7]; config = trọng số HD 30 / PB 30 / HĐ 40",
            returns = "Khóa các dòng điểm của kỳ; cả 2 dòng lưu trọng số 30 / 30 / 40; "
                    + "finalScore giữ nguyên (A: 7.9, B: null); saveAll 1 lần")
    void UTC631_refreshWeightSnapshots_withConfig_applyWeights() {
        ThesisScore full = score("8.4", "7.0", "8.0");
        full.setFinalScore(new BigDecimal("7.9"));
        ThesisScore partial = score("9.0", null, null);
        List<ThesisScore> rows = List.of(full, partial);
        when(thesisScoreRepository.findBySemesterIdsForUpdate(List.of(7L))).thenReturn(rows);

        thesisScoreService.refreshWeightSnapshots(List.of(7L), weightConfig());

        assertThat(full.getExaminerWeight()).isEqualTo(new BigDecimal("30"));
        assertThat(full.getFinalScore()).isEqualTo(new BigDecimal("7.9"));
        assertThat(partial.getAdvisorWeight()).isEqualTo(new BigDecimal("30"));
        assertThat(partial.getFinalScore()).isNull();
        verify(thesisScoreRepository).saveAll(rows);
    }

    @Test
    @UnitTestCase(id = "UTC632", method = "refreshWeightSnapshots", type = Type.NORMAL,
            precondition = "Kỳ id 7 có dòng điểm đủ 3 điểm, đang có trọng số 30 / 30 / 40 và finalScore 7.8",
            input = "semesterIds = [7]; config = null (hủy áp dụng / kỳ rời khoảng cấu hình)",
            returns = "Xóa trọng số (null); finalScore giữ 7.8 (không phụ thuộc trọng số)")
    void UTC632_refreshWeightSnapshots_nullConfig_clearWeightsKeepFinalScore() {
        ThesisScore row = score("8.4", "7.0", "8.0");
        row.setAdvisorWeight(new BigDecimal("30"));
        row.setExaminerWeight(new BigDecimal("30"));
        row.setCouncilWeight(new BigDecimal("40"));
        row.setFinalScore(new BigDecimal("7.8"));
        when(thesisScoreRepository.findBySemesterIdsForUpdate(List.of(7L))).thenReturn(List.of(row));

        thesisScoreService.refreshWeightSnapshots(List.of(7L), null);

        assertThat(row.getAdvisorWeight()).isNull();
        assertThat(row.getExaminerWeight()).isNull();
        assertThat(row.getCouncilWeight()).isNull();
        assertThat(row.getFinalScore()).isEqualTo(new BigDecimal("7.8"));
        verify(thesisScoreRepository).saveAll(List.of(row));
    }

    @Test
    @UnitTestCase(id = "UTC633", method = "refreshWeightSnapshots", type = Type.BOUNDARY,
            input = "semesterIds = [] (không có kỳ nào bị ảnh hưởng); config = trọng số 30 / 30 / 40",
            returns = "Không truy vấn / khóa dòng điểm nào, không save")
    void UTC633_refreshWeightSnapshots_emptySemesters_doNothing() {
        thesisScoreService.refreshWeightSnapshots(List.of(), weightConfig());

        verify(thesisScoreRepository, never()).findBySemesterIdsForUpdate(any());
        verify(thesisScoreRepository, never()).saveAll(any());
    }
}
