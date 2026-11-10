package com.example.tlu_gpms_system.features.score_config.service.impl;

import com.example.tlu_gpms_system.features.score_config.entity.rubric.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.entity.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationSheetRepository;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationTemplateRepository;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class EvaluationTemplateServiceImplTest {

    @Mock
    private EvaluationTemplateRepository evaluationTemplateRepository;

    @Mock
    private EvaluationSheetRepository evaluationSheetRepository;

    @InjectMocks
    private EvaluationTemplateServiceImpl evaluationTemplateService;

    // ===== findEffectiveTemplate =====

    @Test
    @UnitTestCase(id = "UTC361", method = "findEffectiveTemplate", type = Type.NORMAL,
            precondition = "evaluationTemplateRepository.findEffective(ADVISOR, 2027-02-01) trả rubric \"Rubric HD 2027\"",
            input = "type = ADVISOR; date = 2027-02-01",
            returns = "Optional chứa rubric \"Rubric HD 2027\"")
    void UTC361_findEffectiveTemplate_found_returnTemplate() {
        EvaluationTemplate rubric = EvaluationTemplate.builder()
                .id(1L).type(EvaluationType.ADVISOR).name("Rubric HD 2027").build();
        when(evaluationTemplateRepository.findEffective(EvaluationType.ADVISOR, LocalDate.of(2027, 2, 1)))
                .thenReturn(Optional.of(rubric));

        Optional<EvaluationTemplate> result =
                evaluationTemplateService.findEffectiveTemplate(EvaluationType.ADVISOR, LocalDate.of(2027, 2, 1));

        assertThat(result).containsSame(rubric);
    }

    @Test
    @UnitTestCase(id = "UTC362", method = "findEffectiveTemplate", type = Type.NORMAL,
            precondition = "Chưa có rubric EXAMINER nào hiệu lực tại 2027-02-01 (findEffective trả rỗng)",
            input = "type = EXAMINER; date = 2027-02-01",
            returns = "Optional rỗng")
    void UTC362_findEffectiveTemplate_notFound_returnEmpty() {
        when(evaluationTemplateRepository.findEffective(EvaluationType.EXAMINER, LocalDate.of(2027, 2, 1)))
                .thenReturn(Optional.empty());

        assertThat(evaluationTemplateService.findEffectiveTemplate(EvaluationType.EXAMINER, LocalDate.of(2027, 2, 1)))
                .isEmpty();
    }

    @Test
    @UnitTestCase(id = "UTC363", method = "findEffectiveTemplate", type = Type.ABNORMAL,
            input = "type = COUNCIL; date = null",
            returns = "Optional rỗng; không truy vấn repository")
    void UTC363_findEffectiveTemplate_nullDate_returnEmpty() {
        assertThat(evaluationTemplateService.findEffectiveTemplate(EvaluationType.COUNCIL, null)).isEmpty();

        verifyNoInteractions(evaluationTemplateRepository);
    }

    // ===== hasSheets =====

    @Test
    @UnitTestCase(id = "UTC364", method = "hasSheets", type = Type.NORMAL,
            precondition = "evaluationSheetRepository.existsBySemesterIdAndType(10, COUNCIL) trả true",
            input = "semesterId = 10; type = COUNCIL",
            returns = "true")
    void UTC364_hasSheets_sheetExists_returnTrue() {
        when(evaluationSheetRepository.existsBySemesterIdAndType(10L, EvaluationType.COUNCIL)).thenReturn(true);

        assertThat(evaluationTemplateService.hasSheets(10L, EvaluationType.COUNCIL)).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC365", method = "hasSheets", type = Type.ABNORMAL,
            input = "semesterId = null; type = ADVISOR",
            returns = "false; không truy vấn repository")
    void UTC365_hasSheets_nullSemesterId_returnFalse() {
        assertThat(evaluationTemplateService.hasSheets(null, EvaluationType.ADVISOR)).isFalse();

        verifyNoInteractions(evaluationSheetRepository);
    }
}
