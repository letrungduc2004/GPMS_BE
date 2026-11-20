package com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.grade_capstone.repository.ThesisScoreRepository;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.EvaluationSheetCommandService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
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

    // ===== updateAdvisorScore =====

    @Test
    @UnitTestCase(id = "UTC610", method = "updateAdvisorScore", type = Type.NORMAL,
            precondition = "Đề tài đã có dòng ThesisScore với examinerScore 7.0, councilScore 8.0, finalScore 7.9 (phần bảo vệ đã tính)",
            input = "topic = đề tài id 50; advisorScore = 8.4",
            returns = "Không tạo dòng mới; khóa dòng TRƯỚC khi lưu, ghi advisorScore 8.4, "
                    + "giữ nguyên examinerScore 7.0 / councilScore 8.0, "
                    + "KHÔNG đổi finalScore (giữ 7.9, điểm Tổng kết theo QĐ1305 do phần bảo vệ tính); gọi save 1 lần")
    void UTC610_updateAdvisorScore_rowExists_lockAndKeepOtherScores() {
        ThesisScore existing = score(null, "7.0", "8.0");
        existing.setFinalScore(new BigDecimal("7.9"));
        when(thesisScoreRepository.existsByThesisTopicId(TOPIC_ID)).thenReturn(true);
        when(thesisScoreRepository.findByThesisTopicIdForUpdate(TOPIC_ID)).thenReturn(Optional.of(existing));

        thesisScoreService.updateAdvisorScore(topic, new BigDecimal("8.4"));

        verify(evaluationSheetCommandService, never()).createThesisScore(any());
        assertThat(existing.getAdvisorScore()).isEqualTo(new BigDecimal("8.4"));
        assertThat(existing.getExaminerScore()).isEqualTo(new BigDecimal("7.0"));
        assertThat(existing.getCouncilScore()).isEqualTo(new BigDecimal("8.0"));
        assertThat(existing.getFinalScore()).isEqualTo(new BigDecimal("7.9"));
        InOrder order = inOrder(thesisScoreRepository);
        order.verify(thesisScoreRepository).findByThesisTopicIdForUpdate(TOPIC_ID);
        order.verify(thesisScoreRepository).save(existing);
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
            precondition = "Đề tài đã có dòng ThesisScore với advisorScore cũ 7.0 (GVHD chấm lại), examinerScore 7.0, "
                    + "councilScore 8.0, finalScore 7.9",
            input = "topic = đề tài id 50; advisorScore = 8.4",
            returns = "Ghi đè advisorScore thành 8.4; finalScore giữ 7.9 (điểm Tổng kết do phần bảo vệ tính lại, không tính ở đây)")
    void UTC630_updateAdvisorScore_regrade_overwriteAdvisorKeepFinalScore() {
        ThesisScore existing = score("7.0", "7.0", "8.0");
        existing.setFinalScore(new BigDecimal("7.9"));
        when(thesisScoreRepository.existsByThesisTopicId(TOPIC_ID)).thenReturn(true);
        when(thesisScoreRepository.findByThesisTopicIdForUpdate(TOPIC_ID)).thenReturn(Optional.of(existing));

        thesisScoreService.updateAdvisorScore(topic, new BigDecimal("8.4"));

        assertThat(existing.getAdvisorScore()).isEqualTo(new BigDecimal("8.4"));
        assertThat(existing.getFinalScore()).isEqualTo(new BigDecimal("7.9"));
        verify(thesisScoreRepository).save(existing);
    }
}
