package com.example.tlu_gpms_system.features.semester.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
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
}
