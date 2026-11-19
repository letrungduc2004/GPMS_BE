package com.example.tlu_gpms_system.features.semester.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationTemplateService;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterConfigRequest;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterConfigResponse;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterRequest;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterResponse;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.entity.SemesterConfig;
import com.example.tlu_gpms_system.features.semester.mapper.SemesterMapping;
import com.example.tlu_gpms_system.features.semester.repository.SemesterConfigRepository;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class SemesterServiceImplTest {

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private SemesterConfigRepository semesterConfigRepository;

    @Mock
    private SemesterMapping semesterMapping;

    @Mock
    private EvaluationTemplateService evaluationTemplateService;

    @InjectMocks
    private SemesterServiceImpl semesterService;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        SemesterConfig defaultConfig = SemesterConfig.builder()
                .id(1L)
                .term1StartMonth(8)
                .term1StartDay(1)
                .term1EndMonth(1)
                .term1EndDay(31)
                .term2StartMonth(2)
                .term2StartDay(1)
                .term2EndMonth(7)
                .term2EndDay(31)
                .build();
        lenient().when(semesterConfigRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.of(defaultConfig));
        lenient().when(semesterConfigRepository.save(any(SemesterConfig.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    // =========================================================================
    // 1. autoSyncSemesters
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC001", method = "autoSyncSemesters", type = Type.NORMAL,
            precondition = "Database chưa có học kỳ nào",
            input = "Ngày hiện tại chạy đồng bộ",
            returns = "Tự động tạo học kỳ hiện tại (ONGOING) và học kỳ tiếp theo (UPCOMING)")
    void UTC001_autoSyncSemesters_whenEmpty_shouldCreateCurrentAndNext() {
        when(semesterRepository.findByName(any())).thenReturn(Optional.empty());
        when(semesterRepository.findSemesterByDate(any())).thenReturn(Optional.empty());
        when(semesterRepository.findOverlappingSemesters(any(), any(), any())).thenReturn(List.of());
        when(semesterRepository.findAll()).thenReturn(List.of());

        semesterService.autoSyncSemesters();

        // Kiểm tra lưu ít nhất 2 học kỳ (kỳ hiện tại và kỳ tiếp theo)
        ArgumentCaptor<Semester> captor = ArgumentCaptor.forClass(Semester.class);
        verify(semesterRepository, atLeast(2)).save(captor.capture());

        List<Semester> saved = captor.getAllValues();
        Semester current = saved.get(0);
        Semester next = saved.get(1);

        assertThat(current.getName()).contains("Học kỳ");
        assertThat(current.getStatus()).isEqualTo(SemesterStatus.ONGOING);

        assertThat(next.getName()).contains("Học kỳ");
        assertThat(next.getStatus()).isEqualTo(SemesterStatus.UPCOMING);
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "autoSyncSemesters", type = Type.NORMAL,
            precondition = "Đã có học kỳ tồn tại và người dùng đã chỉnh sửa ngày kết thúc",
            input = "Chạy đồng bộ tự động",
            returns = "Không ghi đè ngày tùy chỉnh của người dùng, chỉ cập nhật trạng thái")
    void UTC002_autoSyncSemesters_shouldPreserveUserCustomDates() {
        Semester existing = Semester.builder()
                .id(1L)
                .publicId(UUID.randomUUID())
                .name("Học kỳ 1 năm học 2026-2027")
                .startDate(LocalDate.of(2026, 8, 15)) // Ngày tùy chỉnh
                .endDate(LocalDate.of(2027, 1, 20))   // Ngày tùy chỉnh
                .status(SemesterStatus.ONGOING)
                .build();

        when(semesterRepository.findByName(existing.getName())).thenReturn(Optional.of(existing));
        when(semesterRepository.findAll()).thenReturn(List.of(existing));

        semesterService.autoSyncSemesters();

        // Không thay đổi ngày của học kỳ đã có
        assertThat(existing.getStartDate()).isEqualTo(LocalDate.of(2026, 8, 15));
        assertThat(existing.getEndDate()).isEqualTo(LocalDate.of(2027, 1, 20));
    }

    // =========================================================================
    // 2. update
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC003", method = "update", type = Type.NORMAL,
            precondition = "Học kỳ tồn tại trong database",
            input = "Khoảng thời gian hợp lệ, không trùng lặp",
            returns = "Cập nhật thành công và tự động tính lại trạng thái")
    void UTC003_update_validDates_shouldUpdateAndRecalculateStatus() {
        UUID publicId = UUID.randomUUID();
        Semester existing = Semester.builder()
                .id(1L)
                .publicId(publicId)
                .name("Học kỳ 1 năm học 2026-2027")
                .startDate(LocalDate.of(2026, 8, 1))
                .endDate(LocalDate.of(2027, 1, 31))
                .status(SemesterStatus.ONGOING)
                .build();

        when(semesterRepository.findByPublicId(publicId)).thenReturn(Optional.of(existing));
        when(semesterRepository.findOverlappingSemesters(eq(publicId), any(), any())).thenReturn(List.of());

        LocalDate newStart = LocalDate.now().minusDays(5);
        LocalDate newEnd = LocalDate.now().plusDays(20);

        SemesterRequest request = SemesterRequest.builder()
                .startDate(newStart)
                .endDate(newEnd)
                .build();

        semesterService.update(publicId, request);

        assertThat(existing.getStartDate()).isEqualTo(newStart);
        assertThat(existing.getEndDate()).isEqualTo(newEnd);
        assertThat(existing.getStatus()).isEqualTo(SemesterStatus.ONGOING);
        verify(semesterRepository).save(existing);
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "update", type = Type.ABNORMAL,
            precondition = "Học kỳ tồn tại",
            input = "startDate sau endDate (2027-02-10 > 2027-02-01)",
            exception = "AppException: INVALID_SEMESTER_DATES")
    void UTC004_update_startDateAfterEndDate_throwInvalidSemesterDates() {
        UUID publicId = UUID.randomUUID();
        Semester existing = Semester.builder()
                .id(1L)
                .publicId(publicId)
                .name("Học kỳ 2 năm học 2026-2027")
                .startDate(LocalDate.of(2027, 2, 1))
                .endDate(LocalDate.of(2027, 7, 31))
                .build();

        when(semesterRepository.findByPublicId(publicId)).thenReturn(Optional.of(existing));

        SemesterRequest request = SemesterRequest.builder()
                .startDate(LocalDate.of(2027, 7, 31))
                .endDate(LocalDate.of(2027, 2, 1)) // Ngược
                .build();

        assertThatThrownBy(() -> semesterService.update(publicId, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_SEMESTER_DATES);
    }

    @Test
    @UnitTestCase(id = "UTC005", method = "update", type = Type.ABNORMAL,
            precondition = "Khoảng thời gian chỉnh sửa bị đè lên học kỳ khác",
            input = "startDate và endDate giao với học kỳ khác",
            exception = "AppException: SEMESTER_DATE_OVERLAP")
    void UTC005_update_overlappingDates_throwSemesterDateOverlap() {
        UUID publicId = UUID.randomUUID();
        Semester existing = Semester.builder()
                .id(1L)
                .publicId(publicId)
                .name("Học kỳ 1 năm học 2026-2027")
                .startDate(LocalDate.of(2026, 8, 1))
                .endDate(LocalDate.of(2027, 1, 31))
                .build();

        Semester other = Semester.builder()
                .id(2L)
                .publicId(UUID.randomUUID())
                .name("Học kỳ 2 năm học 2026-2027")
                .startDate(LocalDate.of(2027, 2, 1))
                .endDate(LocalDate.of(2027, 7, 31))
                .build();

        when(semesterRepository.findByPublicId(publicId)).thenReturn(Optional.of(existing));
        when(semesterRepository.findOverlappingSemesters(eq(publicId), any(), any()))
                .thenReturn(List.of(other));

        SemesterRequest request = SemesterRequest.builder()
                .startDate(LocalDate.of(2026, 8, 1))
                .endDate(LocalDate.of(2027, 2, 15)) // Trùng lấn vào kỳ 2
                .build();

        assertThatThrownBy(() -> semesterService.update(publicId, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SEMESTER_DATE_OVERLAP);
    }

    // =========================================================================
    // 3. calculateStatus (Tính toán trạng thái)
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC006", method = "calculateStatus", type = Type.NORMAL,
            precondition = "Các mốc thời gian khác nhau so với ngày kiểm tra",
            input = "LocalDate date",
            returns = "Trạng thái UPCOMING, ONGOING, hoặc COMPLETED chính xác")
    void UTC006_calculateStatus_variousDates_shouldReturnCorrectStatus() {
        Semester semester = Semester.builder()
                .startDate(LocalDate.of(2026, 8, 1))
                .endDate(LocalDate.of(2027, 1, 31))
                .build();

        // Trước ngày bắt đầu -> UPCOMING
        assertThat(semester.calculateStatus(LocalDate.of(2026, 7, 31)))
                .isEqualTo(SemesterStatus.UPCOMING);

        // Đúng ngày bắt đầu -> ONGOING
        assertThat(semester.calculateStatus(LocalDate.of(2026, 8, 1)))
                .isEqualTo(SemesterStatus.ONGOING);

        // Giữa kỳ -> ONGOING
        assertThat(semester.calculateStatus(LocalDate.of(2026, 10, 25)))
                .isEqualTo(SemesterStatus.ONGOING);

        // Đúng ngày kết thúc -> ONGOING
        assertThat(semester.calculateStatus(LocalDate.of(2027, 1, 31)))
                .isEqualTo(SemesterStatus.ONGOING);

        // Sau ngày kết thúc -> COMPLETED
        assertThat(semester.calculateStatus(LocalDate.of(2027, 2, 1)))
                .isEqualTo(SemesterStatus.COMPLETED);
    }

    // =========================================================================
    // 4. getCurrentSemester
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC007", method = "getCurrentSemester", type = Type.NORMAL,
            precondition = "Có học kỳ đang diễn ra",
            input = "Không có",
            returns = "SemesterResponse của kỳ đang ONGOING")
    void UTC007_getCurrentSemester_foundOngoing_shouldReturnResponse() {
        Semester ongoing = Semester.builder()
                .id(1L)
                .publicId(UUID.randomUUID())
                .name("Học kỳ 1 năm học 2026-2027")
                .startDate(LocalDate.now().minusDays(10))
                .endDate(LocalDate.now().plusDays(20))
                .status(SemesterStatus.ONGOING)
                .build();

        SemesterResponse response = SemesterResponse.builder()
                .name(ongoing.getName())
                .statusCode(SemesterStatus.ONGOING)
                .build();

        when(semesterRepository.findSemesterByDate(any())).thenReturn(Optional.of(ongoing));
        when(semesterMapping.toResponse(ongoing)).thenReturn(response);

        SemesterResponse result = semesterService.getCurrentSemester();

        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo(ongoing.getName());
    }

    // =========================================================================
    // 5. SemesterConfig (Cấu hình khung thời gian tự động đổi 1 lần áp dụng nhiều năm)
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC008", method = "updateSemesterConfig", type = Type.NORMAL,
            precondition = "Đổi kỳ 1 bắt đầu từ tháng 9 thay vì tháng 8",
            input = "SemesterConfigRequest với term1StartMonth = 9",
            returns = "Lưu cấu hình thành công, các năm học sau tự động bắt đầu từ tháng 9")
    void UTC008_updateSemesterConfig_shouldApplyToSubsequentSemesters() {
        SemesterConfig config = SemesterConfig.builder()
                .id(1L)
                .term1StartMonth(8)
                .term1StartDay(1)
                .term1EndMonth(1)
                .term1EndDay(31)
                .term2StartMonth(2)
                .term2StartDay(1)
                .term2EndMonth(7)
                .term2EndDay(31)
                .build();

        when(semesterConfigRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.of(config));
        when(semesterRepository.findByName(any())).thenReturn(Optional.empty());
        when(semesterRepository.findSemesterByDate(any())).thenReturn(Optional.empty());
        when(semesterRepository.findOverlappingSemesters(any(), any(), any())).thenReturn(List.of());
        when(semesterRepository.findAll()).thenReturn(List.of());

        SemesterConfigRequest request = SemesterConfigRequest.builder()
                .term1StartMonth(9) // Đổi sang tháng 9
                .term1StartDay(1)
                .term1EndMonth(1)
                .term1EndDay(31)
                .term2StartMonth(2)
                .term2StartDay(1)
                .term2EndMonth(7)
                .term2EndDay(31)
                .build();

        SemesterConfigResponse response = semesterService.updateSemesterConfig(request);

        assertThat(response.getTerm1StartMonth()).isEqualTo(9);
        assertThat(config.getTerm1StartMonth()).isEqualTo(9);
        verify(semesterConfigRepository).save(config);

        // Kiểm tra sau khi đổi, học kỳ tạo ra có ngày bắt đầu vào tháng 9
        ArgumentCaptor<Semester> captor = ArgumentCaptor.forClass(Semester.class);
        verify(semesterRepository, atLeastOnce()).save(captor.capture());
        Semester created = captor.getAllValues().get(0);
        assertThat(created.getStartDate().getMonthValue()).isEqualTo(9);
    }

    @Test
    @UnitTestCase(id = "UTC009", method = "update", type = Type.NORMAL,
            precondition = "Chỉnh sửa học kỳ 1 và tích chọn lưu cho các năm tiếp theo",
            input = "SemesterRequest với applyToFutureSemesters = true, startDate tháng 9",
            returns = "Cập nhật học kỳ và tự động cập nhật SemesterConfig")
    void UTC009_update_withApplyToFutureSemesters_shouldUpdateGlobalConfig() {
        UUID publicId = UUID.randomUUID();
        Semester existing = Semester.builder()
                .id(1L)
                .publicId(publicId)
                .name("Học kỳ 1 năm học 2026-2027")
                .startDate(LocalDate.of(2026, 8, 1))
                .endDate(LocalDate.of(2027, 1, 31))
                .status(SemesterStatus.ONGOING)
                .build();

        SemesterConfig config = SemesterConfig.builder()
                .id(1L)
                .term1StartMonth(8)
                .term1StartDay(1)
                .term1EndMonth(1)
                .term1EndDay(31)
                .term2StartMonth(2)
                .term2StartDay(1)
                .term2EndMonth(7)
                .term2EndDay(31)
                .build();

        when(semesterRepository.findByPublicId(publicId)).thenReturn(Optional.of(existing));
        when(semesterRepository.findOverlappingSemesters(eq(publicId), any(), any())).thenReturn(List.of());
        when(semesterConfigRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.of(config));

        SemesterRequest request = SemesterRequest.builder()
                .startDate(LocalDate.of(2026, 9, 5)) // Đổi sang ngày 05/09
                .endDate(LocalDate.of(2027, 1, 25))
                .applyToFutureSemesters(true)        // Áp dụng cho các năm sau
                .build();

        semesterService.update(publicId, request);

        // Kiểm tra config đã tự động cập nhật theo mốc mới của học kỳ 1
        assertThat(config.getTerm1StartMonth()).isEqualTo(9);
        assertThat(config.getTerm1StartDay()).isEqualTo(5);
        assertThat(config.getTerm1EndMonth()).isEqualTo(1);
        assertThat(config.getTerm1EndDay()).isEqualTo(25);
        verify(semesterConfigRepository).save(config);
    }

    // =========================================================================
    // 6. Gán rubric cho học kỳ (autoSyncSemesters, update, syncEvaluationTemplate)
    // =========================================================================

    private static EvaluationTemplate template(long id, EvaluationType type, String name) {
        return EvaluationTemplate.builder().id(id).type(type).name(name).build();
    }

    private static Semester semesterOf(long id, String name) {
        return Semester.builder().id(id).name(name)
                .startDate(LocalDate.of(2027, 8, 1)).endDate(LocalDate.of(2028, 1, 31)).build();
    }

    @Test
    @UnitTestCase(id = "UTC352", method = "autoSyncSemesters", type = Type.NORMAL,
            precondition = "Database chưa có học kỳ; mỗi loại phiếu đều có rubric có khoảng học kỳ chứa kỳ mới",
            input = "Ngày hiện tại chạy đồng bộ",
            returns = "void; 2 học kỳ được tạo đều gán đủ 3 rubric ADVISOR / EXAMINER / COUNCIL đúng loại; "
                    + "findEffectiveTemplate được gọi với chính học kỳ vừa tạo")
    void UTC352_autoSyncSemesters_rubricAvailable_assignThreeTemplates() {
        EvaluationTemplate advisor = template(1L, EvaluationType.ADVISOR, "Rubric HD");
        EvaluationTemplate examiner = template(2L, EvaluationType.EXAMINER, "Rubric PB");
        EvaluationTemplate council = template(3L, EvaluationType.COUNCIL, "Rubric HĐ");
        when(semesterRepository.findByName(any())).thenReturn(Optional.empty());
        when(semesterRepository.findSemesterByDate(any())).thenReturn(Optional.empty());
        when(semesterRepository.findOverlappingSemesters(any(), any(), any())).thenReturn(List.of());
        when(semesterRepository.findAll()).thenReturn(List.of());
        when(evaluationTemplateService.findEffectiveTemplate(any(EvaluationType.class), any(Semester.class)))
                .thenAnswer(inv -> switch ((EvaluationType) inv.getArgument(0)) {
                    case ADVISOR -> Optional.of(advisor);
                    case EXAMINER -> Optional.of(examiner);
                    case COUNCIL -> Optional.of(council);
                });

        semesterService.autoSyncSemesters();

        ArgumentCaptor<Semester> captor = ArgumentCaptor.forClass(Semester.class);
        verify(semesterRepository, times(2)).save(captor.capture());
        for (Semester saved : captor.getAllValues()) {
            assertThat(saved.getAdvisorTemplate()).isSameAs(advisor);
            assertThat(saved.getExaminerTemplate()).isSameAs(examiner);
            assertThat(saved.getCouncilTemplate()).isSameAs(council);
            verify(evaluationTemplateService).findEffectiveTemplate(EvaluationType.ADVISOR, saved);
        }
    }

    @Test
    @UnitTestCase(id = "UTC353", method = "autoSyncSemesters", type = Type.BOUNDARY,
            precondition = "Database chưa có học kỳ; không có rubric nào có khoảng học kỳ chứa kỳ mới",
            input = "Ngày hiện tại chạy đồng bộ",
            returns = "void; vẫn tạo đủ 2 học kỳ, cả 3 khóa ngoại rubric để null")
    void UTC353_autoSyncSemesters_noRubric_createSemesterWithNullTemplates() {
        when(semesterRepository.findByName(any())).thenReturn(Optional.empty());
        when(semesterRepository.findSemesterByDate(any())).thenReturn(Optional.empty());
        when(semesterRepository.findOverlappingSemesters(any(), any(), any())).thenReturn(List.of());
        when(semesterRepository.findAll()).thenReturn(List.of());
        when(evaluationTemplateService.findEffectiveTemplate(any(EvaluationType.class), any(Semester.class)))
                .thenReturn(Optional.empty());

        semesterService.autoSyncSemesters();

        ArgumentCaptor<Semester> captor = ArgumentCaptor.forClass(Semester.class);
        verify(semesterRepository, times(2)).save(captor.capture());
        for (Semester saved : captor.getAllValues()) {
            assertThat(saved.getAdvisorTemplate()).isNull();
            assertThat(saved.getExaminerTemplate()).isNull();
            assertThat(saved.getCouncilTemplate()).isNull();
        }
    }

    @Test
    @UnitTestCase(id = "UTC354", method = "update", type = Type.NORMAL,
            precondition = "Học kỳ (start 2027-02-01) đang trỏ rubric cũ, chưa có phiếu chấm loại nào; "
                    + "findEffectiveTemplate với học kỳ sau khi đổi start_date trả rubric mới từng loại",
            input = "publicId = <uuid học kỳ>; request = {startDate: 2027-02-15, endDate: 2027-07-31}",
            returns = "void; cả 3 rubric của học kỳ đổi sang rubric có khoảng học kỳ chứa kỳ này, gọi semesterRepository.save")
    void UTC354_update_startDateChangedNoSheets_reassignAllTemplates() {
        UUID publicId = UUID.randomUUID();
        Semester existing = Semester.builder()
                .id(10L).publicId(publicId).name("Học kỳ 2 năm học 2026-2027")
                .startDate(LocalDate.of(2027, 2, 1)).endDate(LocalDate.of(2027, 7, 31))
                .advisorTemplate(template(1L, EvaluationType.ADVISOR, "HD cũ"))
                .examinerTemplate(template(2L, EvaluationType.EXAMINER, "PB cũ"))
                .councilTemplate(template(3L, EvaluationType.COUNCIL, "HĐ cũ"))
                .build();
        EvaluationTemplate newAdvisor = template(11L, EvaluationType.ADVISOR, "HD mới");
        EvaluationTemplate newExaminer = template(12L, EvaluationType.EXAMINER, "PB mới");
        EvaluationTemplate newCouncil = template(13L, EvaluationType.COUNCIL, "HĐ mới");
        LocalDate newStart = LocalDate.of(2027, 2, 15);
        when(semesterRepository.findByPublicId(publicId)).thenReturn(Optional.of(existing));
        when(semesterRepository.findOverlappingSemesters(eq(publicId), any(), any())).thenReturn(List.of());
        when(evaluationTemplateService.findEffectiveTemplate(EvaluationType.ADVISOR, existing)).thenReturn(Optional.of(newAdvisor));
        when(evaluationTemplateService.findEffectiveTemplate(EvaluationType.EXAMINER, existing)).thenReturn(Optional.of(newExaminer));
        when(evaluationTemplateService.findEffectiveTemplate(EvaluationType.COUNCIL, existing)).thenReturn(Optional.of(newCouncil));

        semesterService.update(publicId, SemesterRequest.builder()
                .startDate(newStart).endDate(LocalDate.of(2027, 7, 31)).build());

        assertThat(existing.getStartDate()).isEqualTo(newStart);
        assertThat(existing.getAdvisorTemplate()).isSameAs(newAdvisor);
        assertThat(existing.getExaminerTemplate()).isSameAs(newExaminer);
        assertThat(existing.getCouncilTemplate()).isSameAs(newCouncil);
        verify(semesterRepository).save(existing);
    }

    @Test
    @UnitTestCase(id = "UTC355", method = "update", type = Type.NORMAL,
            precondition = "Học kỳ (start 2027-02-01) đã có phiếu chấm ADVISOR (hasSheets(10, ADVISOR) = true), "
                    + "chưa có phiếu EXAMINER / COUNCIL",
            input = "publicId = <uuid học kỳ>; request = {startDate: 2027-02-15, endDate: 2027-07-31}",
            returns = "void; rubric ADVISOR giữ nguyên, không tra rubric ADVISOR; rubric EXAMINER và COUNCIL đổi sang rubric mới")
    void UTC355_update_advisorHasSheets_keepAdvisorTemplate() {
        UUID publicId = UUID.randomUUID();
        EvaluationTemplate oldAdvisor = template(1L, EvaluationType.ADVISOR, "HD cũ");
        Semester existing = Semester.builder()
                .id(10L).publicId(publicId).name("Học kỳ 2 năm học 2026-2027")
                .startDate(LocalDate.of(2027, 2, 1)).endDate(LocalDate.of(2027, 7, 31))
                .advisorTemplate(oldAdvisor)
                .examinerTemplate(template(2L, EvaluationType.EXAMINER, "PB cũ"))
                .councilTemplate(template(3L, EvaluationType.COUNCIL, "HĐ cũ"))
                .build();
        EvaluationTemplate newExaminer = template(12L, EvaluationType.EXAMINER, "PB mới");
        EvaluationTemplate newCouncil = template(13L, EvaluationType.COUNCIL, "HĐ mới");
        LocalDate newStart = LocalDate.of(2027, 2, 15);
        when(semesterRepository.findByPublicId(publicId)).thenReturn(Optional.of(existing));
        when(semesterRepository.findOverlappingSemesters(eq(publicId), any(), any())).thenReturn(List.of());
        when(evaluationTemplateService.hasSheets(10L, EvaluationType.ADVISOR)).thenReturn(true);
        when(evaluationTemplateService.findEffectiveTemplate(EvaluationType.EXAMINER, existing)).thenReturn(Optional.of(newExaminer));
        when(evaluationTemplateService.findEffectiveTemplate(EvaluationType.COUNCIL, existing)).thenReturn(Optional.of(newCouncil));

        semesterService.update(publicId, SemesterRequest.builder()
                .startDate(newStart).endDate(LocalDate.of(2027, 7, 31)).build());

        assertThat(existing.getAdvisorTemplate()).isSameAs(oldAdvisor);
        assertThat(existing.getExaminerTemplate()).isSameAs(newExaminer);
        assertThat(existing.getCouncilTemplate()).isSameAs(newCouncil);
        verify(evaluationTemplateService, never()).findEffectiveTemplate(eq(EvaluationType.ADVISOR), any());
    }

    @Test
    @UnitTestCase(id = "UTC356", method = "update", type = Type.BOUNDARY,
            precondition = "Học kỳ (start 2027-02-01) đang trỏ rubric cũ",
            input = "publicId = <uuid học kỳ>; request = {startDate: 2027-02-01 (không đổi), endDate: 2027-07-20}",
            returns = "void; không gọi evaluationTemplateService, 3 rubric giữ nguyên")
    void UTC356_update_startDateUnchanged_keepTemplates() {
        UUID publicId = UUID.randomUUID();
        EvaluationTemplate oldAdvisor = template(1L, EvaluationType.ADVISOR, "HD cũ");
        Semester existing = Semester.builder()
                .id(10L).publicId(publicId).name("Học kỳ 2 năm học 2026-2027")
                .startDate(LocalDate.of(2027, 2, 1)).endDate(LocalDate.of(2027, 7, 31))
                .advisorTemplate(oldAdvisor)
                .build();
        when(semesterRepository.findByPublicId(publicId)).thenReturn(Optional.of(existing));
        when(semesterRepository.findOverlappingSemesters(eq(publicId), any(), any())).thenReturn(List.of());

        semesterService.update(publicId, SemesterRequest.builder()
                .startDate(LocalDate.of(2027, 2, 1)).endDate(LocalDate.of(2027, 7, 20)).build());

        assertThat(existing.getAdvisorTemplate()).isSameAs(oldAdvisor);
        assertThat(existing.getEndDate()).isEqualTo(LocalDate.of(2027, 7, 20));
        verifyNoInteractions(evaluationTemplateService);
    }

    @Test
    @UnitTestCase(id = "UTC529", method = "update", type = Type.BOUNDARY,
            precondition = "Học kỳ (start 2027-02-01) đang trỏ rubric ADVISOR cũ, chưa có phiếu; "
                    + "sau khi đổi start_date không còn rubric nào có khoảng học kỳ chứa kỳ này",
            input = "publicId = <uuid học kỳ>; request = {startDate: 2027-02-15, endDate: 2027-07-31}",
            returns = "void; cả 3 khóa ngoại rubric của học kỳ về null, vẫn lưu học kỳ")
    void UTC529_update_startDateChangedNoCoveringRubric_setNull() {
        UUID publicId = UUID.randomUUID();
        Semester existing = Semester.builder()
                .id(10L).publicId(publicId).name("Học kỳ 2 năm học 2026-2027")
                .startDate(LocalDate.of(2027, 2, 1)).endDate(LocalDate.of(2027, 7, 31))
                .advisorTemplate(template(1L, EvaluationType.ADVISOR, "HD cũ"))
                .build();
        when(semesterRepository.findByPublicId(publicId)).thenReturn(Optional.of(existing));
        when(semesterRepository.findOverlappingSemesters(eq(publicId), any(), any())).thenReturn(List.of());
        when(evaluationTemplateService.findEffectiveTemplate(any(EvaluationType.class), eq(existing)))
                .thenReturn(Optional.empty());

        semesterService.update(publicId, SemesterRequest.builder()
                .startDate(LocalDate.of(2027, 2, 15)).endDate(LocalDate.of(2027, 7, 31)).build());

        assertThat(existing.getAdvisorTemplate()).isNull();
        assertThat(existing.getExaminerTemplate()).isNull();
        assertThat(existing.getCouncilTemplate()).isNull();
        verify(semesterRepository).save(existing);
    }

    // ===== syncEvaluationTemplate: danh sách kỳ cần gán rubric =====

    @Test
    @UnitTestCase(id = "UTC357", method = "syncEvaluationTemplate", type = Type.NORMAL,
            precondition = "findAllById([1, 2]) trả kỳ A (đã có phiếu ADVISOR, trỏ rubric cũ) và kỳ B (chưa có phiếu, trỏ rubric cũ)",
            input = "type = ADVISOR; template = rubric mới (id 2); assignSemesterIds = [1, 2]; clearSemesterIds = []",
            returns = "void; kỳ A giữ rubric cũ và không được lưu; kỳ B đổi sang rubric mới và được lưu")
    void UTC357_syncEvaluationTemplate_assignSkipSemesterWithSheets_updateOthers() {
        EvaluationTemplate oldAdvisor = template(1L, EvaluationType.ADVISOR, "HD cũ");
        EvaluationTemplate newAdvisor = template(2L, EvaluationType.ADVISOR, "HD mới");
        Semester withSheets = semesterOf(1L, "HK A");
        withSheets.setAdvisorTemplate(oldAdvisor);
        Semester withoutSheets = semesterOf(2L, "HK B");
        withoutSheets.setAdvisorTemplate(oldAdvisor);
        when(semesterRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(withSheets, withoutSheets));
        when(evaluationTemplateService.hasSheets(1L, EvaluationType.ADVISOR)).thenReturn(true);

        semesterService.syncEvaluationTemplate(EvaluationType.ADVISOR, newAdvisor, List.of(1L, 2L), List.of());

        assertThat(withSheets.getAdvisorTemplate()).isSameAs(oldAdvisor);
        assertThat(withoutSheets.getAdvisorTemplate()).isSameAs(newAdvisor);
        verify(semesterRepository).save(withoutSheets);
        verify(semesterRepository, never()).save(withSheets);
    }

    @Test
    @UnitTestCase(id = "UTC358", method = "syncEvaluationTemplate", type = Type.NORMAL,
            precondition = "findAllById([3]) trả kỳ C đang trỏ đúng rubric EXAMINER id 5",
            input = "type = EXAMINER; template = rubric id 5; assignSemesterIds = [3]; clearSemesterIds = null",
            returns = "void; rubric giữ nguyên, không kiểm tra phiếu, không gọi semesterRepository.save")
    void UTC358_syncEvaluationTemplate_assignSameTemplate_notSave() {
        EvaluationTemplate examiner = template(5L, EvaluationType.EXAMINER, "PB");
        Semester semester = semesterOf(3L, "HK C");
        semester.setExaminerTemplate(examiner);
        when(semesterRepository.findAllById(List.of(3L))).thenReturn(List.of(semester));

        semesterService.syncEvaluationTemplate(EvaluationType.EXAMINER, examiner, List.of(3L), null);

        assertThat(semester.getExaminerTemplate()).isSameAs(examiner);
        verify(semesterRepository, never()).save(any());
        verifyNoInteractions(evaluationTemplateService);
    }

    @Test
    @UnitTestCase(id = "UTC359", method = "syncEvaluationTemplate", type = Type.ABNORMAL,
            input = "type = COUNCIL; template = null; assignSemesterIds = [4]; clearSemesterIds = [5]",
            returns = "void; không truy vấn học kỳ, không gọi evaluationTemplateService")
    void UTC359_syncEvaluationTemplate_nullTemplate_doNothing() {
        semesterService.syncEvaluationTemplate(EvaluationType.COUNCIL, null, List.of(4L), List.of(5L));

        verifyNoInteractions(semesterRepository, evaluationTemplateService);
    }

    @Test
    @UnitTestCase(id = "UTC360", method = "syncEvaluationTemplate", type = Type.ABNORMAL,
            input = "type = null; template = rubric ADVISOR; assignSemesterIds = [4]; clearSemesterIds = [5]",
            returns = "void; không truy vấn học kỳ, không gọi evaluationTemplateService")
    void UTC360_syncEvaluationTemplate_nullType_doNothing() {
        semesterService.syncEvaluationTemplate(null, template(1L, EvaluationType.ADVISOR, "HD"),
                List.of(4L), List.of(5L));

        verifyNoInteractions(semesterRepository, evaluationTemplateService);
    }

    @Test
    @UnitTestCase(id = "UTC531", method = "syncEvaluationTemplate", type = Type.NORMAL,
            precondition = "findAllById([6]) trả kỳ D chưa có rubric COUNCIL, chưa có phiếu HĐ",
            input = "type = COUNCIL; template = rubric COUNCIL id 6; assignSemesterIds = [6]; clearSemesterIds = []",
            returns = "void; kỳ D trỏ rubric COUNCIL id 6, gọi semesterRepository.save 1 lần")
    void UTC531_syncEvaluationTemplate_assignCurrentNull_assignTemplate() {
        EvaluationTemplate council = template(6L, EvaluationType.COUNCIL, "Rubric HĐ");
        Semester semester = semesterOf(6L, "HK D");
        when(semesterRepository.findAllById(List.of(6L))).thenReturn(List.of(semester));

        semesterService.syncEvaluationTemplate(EvaluationType.COUNCIL, council, List.of(6L), List.of());

        assertThat(semester.getCouncilTemplate()).isSameAs(council);
        verify(semesterRepository, times(1)).save(semester);
    }

    @Test
    @UnitTestCase(id = "UTC532", method = "syncEvaluationTemplate", type = Type.NORMAL,
            precondition = "findAllById([7]) trả kỳ E đang trỏ rubric EXAMINER khác (id 7), chưa có phiếu PB",
            input = "type = EXAMINER; template = rubric EXAMINER id 8; assignSemesterIds = [7]; clearSemesterIds = []",
            returns = "void; kỳ E đổi sang rubric id 8 và được lưu")
    void UTC532_syncEvaluationTemplate_assignOtherTemplateNoSheets_replaceTemplate() {
        EvaluationTemplate oldExaminer = template(7L, EvaluationType.EXAMINER, "Rubric PB cũ");
        EvaluationTemplate newExaminer = template(8L, EvaluationType.EXAMINER, "Rubric PB mới");
        Semester semester = semesterOf(7L, "HK E");
        semester.setExaminerTemplate(oldExaminer);
        when(semesterRepository.findAllById(List.of(7L))).thenReturn(List.of(semester));

        semesterService.syncEvaluationTemplate(EvaluationType.EXAMINER, newExaminer, List.of(7L), List.of());

        assertThat(semester.getExaminerTemplate()).isSameAs(newExaminer);
        verify(semesterRepository).save(semester);
    }

    @Test
    @UnitTestCase(id = "UTC534", method = "syncEvaluationTemplate", type = Type.NORMAL,
            precondition = "findAllById([8]) trả kỳ F trỏ rubric ADVISOR id 5 và rubric EXAMINER id 7, chưa có phiếu",
            input = "type = EXAMINER; template = rubric EXAMINER id 8; assignSemesterIds = [8]; clearSemesterIds = []",
            returns = "void; chỉ rubric EXAMINER của kỳ F đổi sang id 8; rubric ADVISOR giữ nguyên, rubric COUNCIL vẫn null")
    void UTC534_syncEvaluationTemplate_assignExaminer_otherTypesUnchanged() {
        EvaluationTemplate advisor = template(5L, EvaluationType.ADVISOR, "Rubric HD");
        EvaluationTemplate newExaminer = template(8L, EvaluationType.EXAMINER, "Rubric PB mới");
        Semester semester = semesterOf(8L, "HK F");
        semester.setAdvisorTemplate(advisor);
        semester.setExaminerTemplate(template(7L, EvaluationType.EXAMINER, "Rubric PB cũ"));
        when(semesterRepository.findAllById(List.of(8L))).thenReturn(List.of(semester));

        semesterService.syncEvaluationTemplate(EvaluationType.EXAMINER, newExaminer, List.of(8L), List.of());

        assertThat(semester.getExaminerTemplate()).isSameAs(newExaminer);
        assertThat(semester.getAdvisorTemplate()).isSameAs(advisor);
        assertThat(semester.getCouncilTemplate()).isNull();
        verify(semesterRepository, times(1)).save(semester);
    }

    // ===== syncEvaluationTemplate: danh sách kỳ rời khỏi khoảng =====

    @Test
    @UnitTestCase(id = "UTC545", method = "syncEvaluationTemplate", type = Type.NORMAL,
            precondition = "findAllById([1, 2]) trả kỳ A và kỳ B đều đang trỏ rubric ADVISOR id 9, chưa có phiếu",
            input = "type = ADVISOR; template = rubric id 9; assignSemesterIds = []; clearSemesterIds = [1, 2]",
            returns = "void; rubric ADVISOR của cả kỳ A và kỳ B về null và được lưu; không tự gán rubric khác")
    void UTC545_syncEvaluationTemplate_clearSemestersPointToTemplate_setNull() {
        EvaluationTemplate advisor = template(9L, EvaluationType.ADVISOR, "HD");
        Semester first = semesterOf(1L, "HK A");
        first.setAdvisorTemplate(advisor);
        Semester second = semesterOf(2L, "HK B");
        second.setAdvisorTemplate(advisor);
        when(semesterRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(first, second));

        semesterService.syncEvaluationTemplate(EvaluationType.ADVISOR, advisor, List.of(), List.of(1L, 2L));

        assertThat(first.getAdvisorTemplate()).isNull();
        assertThat(second.getAdvisorTemplate()).isNull();
        verify(semesterRepository).save(first);
        verify(semesterRepository).save(second);
        verify(evaluationTemplateService, never()).findEffectiveTemplate(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC546", method = "syncEvaluationTemplate", type = Type.NORMAL,
            precondition = "findAllById([3]) trả kỳ C đang trỏ rubric ADVISOR khác 'HD khác' (id 5)",
            input = "type = ADVISOR; template = rubric id 9; assignSemesterIds = []; clearSemesterIds = [3]",
            returns = "void; kỳ C giữ 'HD khác', không kiểm tra phiếu, không gọi semesterRepository.save")
    void UTC546_syncEvaluationTemplate_clearOtherTemplateSemester_keepUnchanged() {
        EvaluationTemplate other = template(5L, EvaluationType.ADVISOR, "HD khác");
        Semester semester = semesterOf(3L, "HK C");
        semester.setAdvisorTemplate(other);
        when(semesterRepository.findAllById(List.of(3L))).thenReturn(List.of(semester));

        semesterService.syncEvaluationTemplate(EvaluationType.ADVISOR, template(9L, EvaluationType.ADVISOR, "HD"),
                List.of(), List.of(3L));

        assertThat(semester.getAdvisorTemplate()).isSameAs(other);
        verify(semesterRepository, never()).save(any());
        verifyNoInteractions(evaluationTemplateService);
    }

    @Test
    @UnitTestCase(id = "UTC547", method = "syncEvaluationTemplate", type = Type.BOUNDARY,
            precondition = "findAllById([4]) trả kỳ D đang trỏ rubric COUNCIL id 7 và đã có phiếu HĐ (hasSheets(4, COUNCIL) = true)",
            input = "type = COUNCIL; template = rubric id 7; assignSemesterIds = []; clearSemesterIds = [4]",
            returns = "void; kỳ D giữ rubric COUNCIL id 7 (ghi log WARN), không gọi semesterRepository.save")
    void UTC547_syncEvaluationTemplate_clearSemesterHasSheets_keepTemplate() {
        EvaluationTemplate council = template(7L, EvaluationType.COUNCIL, "HĐ");
        Semester semester = semesterOf(4L, "HK D");
        semester.setCouncilTemplate(council);
        when(semesterRepository.findAllById(List.of(4L))).thenReturn(List.of(semester));
        when(evaluationTemplateService.hasSheets(4L, EvaluationType.COUNCIL)).thenReturn(true);

        semesterService.syncEvaluationTemplate(EvaluationType.COUNCIL, council, List.of(), List.of(4L));

        assertThat(semester.getCouncilTemplate()).isSameAs(council);
        verify(semesterRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC548", method = "syncEvaluationTemplate", type = Type.BOUNDARY,
            input = "type = ADVISOR; template = rubric ADVISOR; assignSemesterIds = null; clearSemesterIds = null",
            returns = "void; không truy vấn học kỳ, không lưu gì")
    void UTC548_syncEvaluationTemplate_nullIdLists_doNothing() {
        semesterService.syncEvaluationTemplate(EvaluationType.ADVISOR, template(1L, EvaluationType.ADVISOR, "HD"),
                null, null);

        verifyNoInteractions(semesterRepository, evaluationTemplateService);
    }

    @Test
    @UnitTestCase(id = "UTC533", method = "syncEvaluationTemplate", type = Type.BOUNDARY,
            input = "type = ADVISOR; template = rubric ADVISOR; assignSemesterIds = []; clearSemesterIds = []",
            returns = "void; không truy vấn học kỳ, không lưu gì")
    void UTC533_syncEvaluationTemplate_emptyIdLists_doNothing() {
        semesterService.syncEvaluationTemplate(EvaluationType.ADVISOR, template(1L, EvaluationType.ADVISOR, "HD"),
                List.of(), List.of());

        verifyNoInteractions(semesterRepository, evaluationTemplateService);
    }

    @Test
    @UnitTestCase(id = "UTC530", method = "syncEvaluationTemplate", type = Type.NORMAL,
            precondition = "Rubric ADVISOR id 9 đổi khoảng học kỳ: kỳ mới G (chưa có rubric) vào khoảng, "
                    + "kỳ H (đang trỏ rubric id 9, chưa có phiếu) rời khoảng",
            input = "type = ADVISOR; template = rubric id 9; assignSemesterIds = [10]; clearSemesterIds = [11]",
            returns = "void; kỳ G trỏ rubric id 9, kỳ H về null; cả 2 kỳ được lưu")
    void UTC530_syncEvaluationTemplate_assignAndClear_updateBoth() {
        EvaluationTemplate advisor = template(9L, EvaluationType.ADVISOR, "HD");
        Semester joined = semesterOf(10L, "HK G");
        Semester left = semesterOf(11L, "HK H");
        left.setAdvisorTemplate(advisor);
        when(semesterRepository.findAllById(List.of(10L))).thenReturn(List.of(joined));
        when(semesterRepository.findAllById(List.of(11L))).thenReturn(List.of(left));

        semesterService.syncEvaluationTemplate(EvaluationType.ADVISOR, advisor, List.of(10L), List.of(11L));

        assertThat(joined.getAdvisorTemplate()).isSameAs(advisor);
        assertThat(left.getAdvisorTemplate()).isNull();
        verify(semesterRepository).save(joined);
        verify(semesterRepository).save(left);
    }

    // =========================================================================
    // B1. getEvaluationTemplates
    // =========================================================================

    private static final UUID SEMESTER_ID = UUID.randomUUID();

    private static EvaluationTemplate appliedTemplate(long id, EvaluationType type, String name,
                                                      Semester from, Semester to) {
        EvaluationTemplate t = template(id, type, name);
        t.setFromSemester(from);
        t.setToSemester(to);
        return t;
    }

    @Test
    @UnitTestCase(id = "UTC526", method = "getEvaluationTemplates", type = Type.ABNORMAL,
            precondition = "semesterRepository.findByPublicId trả rỗng",
            input = "publicId = <uuid học kỳ không tồn tại>",
            exception = "AppException: SEMESTER_NOT_FOUND (\"Không tìm thấy học kỳ yêu cầu\")")
    void UTC526_getEvaluationTemplates_semesterNotFound_throwAppException() {
        when(semesterRepository.findByPublicId(SEMESTER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> semesterService.getEvaluationTemplates(SEMESTER_ID))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_NOT_FOUND);
        verifyNoInteractions(evaluationTemplateService);
    }

    @Test
    @UnitTestCase(id = "UTC527", method = "getEvaluationTemplates", type = Type.NORMAL,
            precondition = "Học kỳ id 1 trỏ rubric HD \"Rubric HD 2027\" (Từ kỳ \"HK1 2026-2027\" đến kỳ \"HK2 2026-2027\", Đang áp dụng), "
                    + "chưa có rubric PB, trỏ rubric HĐ \"Rubric HĐ 2027\" (Đang áp dụng)",
            input = "publicId = <uuid học kỳ>",
            returns = "3 dòng theo thứ tự ADVISOR, EXAMINER, COUNCIL: "
                    + "ADVISOR {templateName \"Rubric HD 2027\", fromSemester / toSemester đúng publicId và tên kỳ, "
                    + "displayStatus ACTIVE (\"Đang áp dụng\")}; "
                    + "EXAMINER {templatePublicId, templateName, fromSemester, toSemester, displayStatus đều null}; "
                    + "COUNCIL {templateName \"Rubric HĐ 2027\"}")
    void UTC527_getEvaluationTemplates_mixedTemplates_returnThreeRows() {
        Semester from = Semester.builder().id(100L).name("HK1 2026-2027").build();
        Semester to = Semester.builder().id(101L).name("HK2 2026-2027").build();
        EvaluationTemplate advisor = appliedTemplate(5L, EvaluationType.ADVISOR, "Rubric HD 2027", from, to);
        EvaluationTemplate council = appliedTemplate(6L, EvaluationType.COUNCIL, "Rubric HĐ 2027", from, to);
        Semester semester = Semester.builder().id(1L).advisorTemplate(advisor).councilTemplate(council).build();
        when(semesterRepository.findByPublicId(SEMESTER_ID)).thenReturn(Optional.of(semester));
        when(evaluationTemplateService.resolveDisplayStatus(advisor))
                .thenReturn(com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus.ACTIVE);
        when(evaluationTemplateService.resolveDisplayStatus(null)).thenReturn(null);
        when(evaluationTemplateService.resolveDisplayStatus(council))
                .thenReturn(com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus.ACTIVE);

        var result = semesterService.getEvaluationTemplates(SEMESTER_ID);

        assertThat(result).hasSize(3);
        assertThat(result).extracting("evaluationType")
                .containsExactly(EvaluationType.ADVISOR, EvaluationType.EXAMINER, EvaluationType.COUNCIL);
        assertThat(result.get(0).getTemplatePublicId()).isEqualTo(advisor.getPublicId());
        assertThat(result.get(0).getTemplateName()).isEqualTo("Rubric HD 2027");
        assertThat(result.get(0).getFromSemester().getPublicId()).isEqualTo(from.getPublicId());
        assertThat(result.get(0).getFromSemester().getName()).isEqualTo("HK1 2026-2027");
        assertThat(result.get(0).getToSemester().getPublicId()).isEqualTo(to.getPublicId());
        assertThat(result.get(0).getToSemester().getName()).isEqualTo("HK2 2026-2027");
        assertThat(result.get(0).getDisplayStatusName()).isEqualTo("Đang áp dụng");
        assertThat(result.get(1).getTemplatePublicId()).isNull();
        assertThat(result.get(1).getTemplateName()).isNull();
        assertThat(result.get(1).getFromSemester()).isNull();
        assertThat(result.get(1).getToSemester()).isNull();
        assertThat(result.get(1).getDisplayStatus()).isNull();
        assertThat(result.get(2).getTemplateName()).isEqualTo("Rubric HĐ 2027");
        verify(evaluationTemplateService, never()).hasSheets(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC528", method = "getEvaluationTemplates", type = Type.BOUNDARY,
            precondition = "Học kỳ id 1 trỏ rubric HD \"Rubric HD mở\" có Từ kỳ \"HK1 2027-2028\", chưa xác định Đến kỳ (null)",
            input = "publicId = <uuid học kỳ>",
            returns = "Dòng ADVISOR có fromSemester.name \"HK1 2027-2028\", toSemester null")
    void UTC528_getEvaluationTemplates_toSemesterNull_returnNullToSemester() {
        Semester from = Semester.builder().id(100L).name("HK1 2027-2028").build();
        EvaluationTemplate advisor = appliedTemplate(5L, EvaluationType.ADVISOR, "Rubric HD mở", from, null);
        Semester semester = Semester.builder().id(1L).advisorTemplate(advisor).build();
        when(semesterRepository.findByPublicId(SEMESTER_ID)).thenReturn(Optional.of(semester));
        when(evaluationTemplateService.resolveDisplayStatus(any()))
                .thenReturn(com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus.ACTIVE);

        var result = semesterService.getEvaluationTemplates(SEMESTER_ID);

        assertThat(result.get(0).getFromSemester().getName()).isEqualTo("HK1 2027-2028");
        assertThat(result.get(0).getToSemester()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC535", method = "getEvaluationTemplates", type = Type.BOUNDARY,
            precondition = "Học kỳ id 1 chưa có rubric loại nào",
            input = "publicId = <uuid học kỳ>",
            returns = "3 dòng ADVISOR, EXAMINER, COUNCIL đủ evaluationTypeName; mọi field rubric và trạng thái đều null")
    void UTC535_getEvaluationTemplates_noTemplate_returnThreeEmptyRows() {
        when(semesterRepository.findByPublicId(SEMESTER_ID)).thenReturn(Optional.of(Semester.builder().id(1L).build()));

        var result = semesterService.getEvaluationTemplates(SEMESTER_ID);

        assertThat(result).hasSize(3);
        assertThat(result).extracting("evaluationTypeName").doesNotContainNull();
        assertThat(result).extracting("templatePublicId").containsOnlyNulls();
        assertThat(result).extracting("fromSemester").containsOnlyNulls();
        assertThat(result).extracting("displayStatus").containsOnlyNulls();
    }
}
