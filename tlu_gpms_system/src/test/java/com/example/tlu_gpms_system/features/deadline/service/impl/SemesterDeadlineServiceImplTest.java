package com.example.tlu_gpms_system.features.deadline.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineBatchUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineItemUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.repository.DeadlineTemplateRepository;
import com.example.tlu_gpms_system.features.deadline.repository.SemesterDeadlineRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class SemesterDeadlineServiceImplTest {

    @Mock
    private SemesterDeadlineRepository semesterDeadlineRepository;

    @Mock
    private DeadlineTemplateRepository deadlineTemplateRepository;

    @Mock
    private SemesterService semesterService;

    @InjectMocks
    private SemesterDeadlineServiceImpl semesterDeadlineService;

    private Semester semester2026() {
        return Semester.builder()
                .id(1L)
                .academicYear("2026-2027")
                .startDate(LocalDate.of(2026, 9, 1))
                .endDate(LocalDate.of(2027, 1, 31))
                .status(SemesterStatus.ONGOING)
                .build();
    }

    @Test
    @UnitTestCase(
            id = "UTC395",
            method = "batchUpdateDeadlines",
            type = Type.NORMAL,
            precondition = "Học kỳ 01/09/2026 - 31/01/2027 đã có bản ghi SemesterDeadline của mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG (chung cả khoa)",
            input = "request cập nhật startDate 18/11/2026 10:00, endDate 18/11/2026 10:50 (nằm trong học kỳ)",
            returns = "void; cập nhật đúng startDate, endDate và lưu qua semesterDeadlineRepository.saveAll"
    )
    void UTC395_batchUpdateDeadlines_existingDeadlineWithinSemester_saveDates() {
        Semester semester = semester2026();

        DeadlineTemplate template = DeadlineTemplate.builder()
                .id(3L)
                .code(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG)
                .stage(DeadlineStage.GIAO_NHAN)
                .build();

        UUID deadlinePublicId = UUID.randomUUID();
        SemesterDeadline existingDeadline = SemesterDeadline.builder()
                .id(10L)
                .publicId(deadlinePublicId)
                .semester(semester)
                .template(template)
                .build();

        given(semesterService.resolveSemesterEntity(semester.getPublicId().toString())).willReturn(semester);
        given(semesterDeadlineRepository.findByPublicId(deadlinePublicId)).willReturn(Optional.of(existingDeadline));

        LocalDateTime start = LocalDateTime.of(2026, 11, 18, 10, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 18, 10, 50);

        DeadlineBatchUpdateRequest request = DeadlineBatchUpdateRequest.builder()
                .semesterId(semester.getPublicId())
                .deadlines(List.of(DeadlineItemUpdateRequest.builder()
                        .deadlineId(deadlinePublicId)
                        .templateId(template.getPublicId())
                        .startDate(start)
                        .endDate(end)
                        .build()))
                .build();

        semesterDeadlineService.batchUpdateDeadlines(request);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<SemesterDeadline>> captor = ArgumentCaptor.forClass(List.class);
        verify(semesterDeadlineRepository).saveAll(captor.capture());
        SemesterDeadline saved = captor.getValue().get(0);

        assertThat(saved.getStartDate()).isEqualTo(start);
        assertThat(saved.getEndDate()).isEqualTo(end);
    }

    @Test
    @UnitTestCase(
            id = "UTC637",
            method = "batchUpdateDeadlines",
            type = Type.ABNORMAL,
            precondition = "Học kỳ năm học 2026-2027, từ 01/09/2026 đến 31/01/2027",
            input = "request mốc DANG_KY_GVHD có startDate 18/11/2025 10:00, endDate 18/11/2025 10:03 (năm 2025, ngoài học kỳ)",
            returns = "AppException DEADLINE_OUT_OF_SEMESTER_RANGE; không gọi saveAll"
    )
    void UTC637_batchUpdateDeadlines_dateOutsideSemester_throwOutOfSemesterRange() {
        Semester semester = semester2026();
        given(semesterService.resolveSemesterEntity(semester.getPublicId().toString())).willReturn(semester);

        DeadlineBatchUpdateRequest request = DeadlineBatchUpdateRequest.builder()
                .semesterId(semester.getPublicId())
                .deadlines(List.of(DeadlineItemUpdateRequest.builder()
                        .templateId(UUID.randomUUID())
                        .startDate(LocalDateTime.of(2025, 11, 18, 10, 0))
                        .endDate(LocalDateTime.of(2025, 11, 18, 10, 3))
                        .build()))
                .build();

        assertThatThrownBy(() -> semesterDeadlineService.batchUpdateDeadlines(request))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.DEADLINE_OUT_OF_SEMESTER_RANGE);
        verify(semesterDeadlineRepository, never()).saveAll(anyList());
    }
}
