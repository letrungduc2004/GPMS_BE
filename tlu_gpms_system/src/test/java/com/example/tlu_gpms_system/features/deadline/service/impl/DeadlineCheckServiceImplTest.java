package com.example.tlu_gpms_system.features.deadline.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineScope;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.repository.DeadlineTemplateRepository;
import com.example.tlu_gpms_system.features.deadline.repository.SemesterDeadlineRepository;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeadlineCheckServiceImplTest {

    @Mock
    private SemesterDeadlineRepository semesterDeadlineRepository;

    @Mock
    private DeadlineTemplateRepository deadlineTemplateRepository;

    @InjectMocks
    private DeadlineCheckServiceImpl deadlineCheckService;

    private Semester sampleSemester;
    private Major sampleMajor;
    private DeadlineTemplate sampleTemplate;

    @BeforeEach
    void setUp() {
        sampleSemester = new Semester();
        sampleSemester.setId(10L);

        sampleMajor = new Major();
        sampleMajor.setId(5L);

        sampleTemplate = DeadlineTemplate.builder()
                .id(1L)
                .code(DeadlineCodeConstants.DANG_KY_GVHD)
                .name("Đăng kí gvhd")
                .stage(DeadlineStage.GIAO_NHAN)
                .scope(DeadlineScope.GLOBAL)
                .build();
    }

    @Test
    @DisplayName("checkDangKyGvhd: Chưa thiết lập hạn -> Ném AppException DEADLINE_NOT_CONFIGURED")
    void checkDangKyGvhd_NotConfigured_ThrowsException() {
        when(deadlineTemplateRepository.findByCode(DeadlineCodeConstants.DANG_KY_GVHD))
                .thenReturn(Optional.of(sampleTemplate));
        when(semesterDeadlineRepository.findBySemesterIdAndTemplateCodeAndMajorIsNull(10L, DeadlineCodeConstants.DANG_KY_GVHD))
                .thenReturn(Optional.empty());

        AppException ex = assertThrows(AppException.class, () ->
                deadlineCheckService.checkDangKyGvhd(sampleSemester)
        );

        assertEquals(ErrorCode.DEADLINE_NOT_CONFIGURED, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("chưa được thiết lập"));
    }

    @Test
    @DisplayName("checkDangKyGvhd: Chưa đến giờ mở mốc -> Ném AppException DEADLINE_NOT_OPEN")
    void checkDangKyGvhd_NotOpenYet_ThrowsException() {
        LocalDateTime futureStart = LocalDateTime.now().plusDays(2);
        LocalDateTime futureEnd = LocalDateTime.now().plusDays(5);

        SemesterDeadline sd = SemesterDeadline.builder()
                .template(sampleTemplate)
                .semester(sampleSemester)
                .startDate(futureStart)
                .endDate(futureEnd)
                .build();

        when(deadlineTemplateRepository.findByCode(DeadlineCodeConstants.DANG_KY_GVHD))
                .thenReturn(Optional.of(sampleTemplate));
        when(semesterDeadlineRepository.findBySemesterIdAndTemplateCodeAndMajorIsNull(10L, DeadlineCodeConstants.DANG_KY_GVHD))
                .thenReturn(Optional.of(sd));

        AppException ex = assertThrows(AppException.class, () ->
                deadlineCheckService.checkDangKyGvhd(sampleSemester)
        );

        assertEquals(ErrorCode.DEADLINE_NOT_OPEN, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("chưa bắt đầu"));
    }

    @Test
    @DisplayName("checkDangKyGvhd: Đã quá hạn kết thúc -> Ném AppException DEADLINE_EXPIRED")
    void checkDangKyGvhd_Expired_ThrowsException() {
        LocalDateTime pastStart = LocalDateTime.now().minusDays(5);
        LocalDateTime pastEnd = LocalDateTime.now().minusDays(1);

        SemesterDeadline sd = SemesterDeadline.builder()
                .template(sampleTemplate)
                .semester(sampleSemester)
                .startDate(pastStart)
                .endDate(pastEnd)
                .build();

        when(deadlineTemplateRepository.findByCode(DeadlineCodeConstants.DANG_KY_GVHD))
                .thenReturn(Optional.of(sampleTemplate));
        when(semesterDeadlineRepository.findBySemesterIdAndTemplateCodeAndMajorIsNull(10L, DeadlineCodeConstants.DANG_KY_GVHD))
                .thenReturn(Optional.of(sd));

        AppException ex = assertThrows(AppException.class, () ->
                deadlineCheckService.checkDangKyGvhd(sampleSemester)
        );

        assertEquals(ErrorCode.DEADLINE_EXPIRED, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("đã kết thúc"));
    }

    @Test
    @DisplayName("checkDangKyGvhd: Đang trong thời hạn -> Thành công không ném ngoại lệ")
    void checkDangKyGvhd_Valid_Success() {
        LocalDateTime start = LocalDateTime.now().minusDays(1);
        LocalDateTime end = LocalDateTime.now().plusDays(3);

        SemesterDeadline sd = SemesterDeadline.builder()
                .template(sampleTemplate)
                .semester(sampleSemester)
                .startDate(start)
                .endDate(end)
                .build();

        when(deadlineTemplateRepository.findByCode(DeadlineCodeConstants.DANG_KY_GVHD))
                .thenReturn(Optional.of(sampleTemplate));
        when(semesterDeadlineRepository.findBySemesterIdAndTemplateCodeAndMajorIsNull(10L, DeadlineCodeConstants.DANG_KY_GVHD))
                .thenReturn(Optional.of(sd));

        assertDoesNotThrow(() -> deadlineCheckService.checkDangKyGvhd(sampleSemester));
        assertTrue(deadlineCheckService.isDangKyGvhdOpen(10L));
    }

    @Test
    @DisplayName("checkThanhLapHoiDong (theo ngành): Đang trong thời hạn -> Thành công")
    void checkThanhLapHoiDong_Valid_Success() {
        LocalDateTime start = LocalDateTime.now().minusHours(2);
        LocalDateTime end = LocalDateTime.now().plusHours(2);

        DeadlineTemplate majorTemplate = DeadlineTemplate.builder()
                .id(5L)
                .code(DeadlineCodeConstants.THANH_LAP_HOI_DONG)
                .name("Thành lập hội đồng")
                .stage(DeadlineStage.DANH_GIA)
                .scope(DeadlineScope.MAJOR_SPECIFIC)
                .build();

        SemesterDeadline sd = SemesterDeadline.builder()
                .template(majorTemplate)
                .semester(sampleSemester)
                .major(sampleMajor)
                .startDate(start)
                .endDate(end)
                .build();

        when(deadlineTemplateRepository.findByCode(DeadlineCodeConstants.THANH_LAP_HOI_DONG))
                .thenReturn(Optional.of(majorTemplate));
        when(semesterDeadlineRepository.findBySemesterIdAndTemplateCodeAndMajorId(10L, DeadlineCodeConstants.THANH_LAP_HOI_DONG, 5L))
                .thenReturn(Optional.of(sd));

        assertDoesNotThrow(() -> deadlineCheckService.checkThanhLapHoiDong(sampleSemester, sampleMajor));
        assertTrue(deadlineCheckService.isThanhLapHoiDongOpen(10L, 5L));
    }
}

