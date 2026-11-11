package com.example.tlu_gpms_system.features.deadline.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineBatchUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineItemUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineScope;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.repository.DeadlineTemplateRepository;
import com.example.tlu_gpms_system.features.deadline.repository.SemesterDeadlineRepository;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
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

    @Mock
    private MajorService majorService;

    @InjectMocks
    private SemesterDeadlineServiceImpl semesterDeadlineService;

    // ===== syncDefaultTemplates =====

    @Test
    @UnitTestCase(
            id = "UTC393",
            method = "syncDefaultTemplates",
            type = Type.NORMAL,
            precondition = "Bảng deadline_templates đã có sẵn 1 bản ghi DANG_KY_GVHD (count > 0), thiếu 8 mã chuẩn còn lại bao gồm SV_CHINH_SUA_NOP_LAI_DE_CUONG",
            input = "Không có",
            returns = "void; chỉ gọi deadlineTemplateRepository.saveAll với đúng 8 mã chuẩn còn thiếu"
    )
    void UTC393_syncDefaultTemplates_missingTemplatesWhenTableNotEmpty_saveOnlyMissing() {
        DeadlineTemplate existing = DeadlineTemplate.builder()
                .id(1L)
                .code(DeadlineCodeConstants.DANG_KY_GVHD)
                .name("Đăng kí gvhd")
                .stage(DeadlineStage.GIAO_NHAN)
                .scope(DeadlineScope.GLOBAL)
                .orderIndex(1)
                .build();

        given(deadlineTemplateRepository.findAll()).willReturn(List.of(existing));

        semesterDeadlineService.syncDefaultTemplates();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DeadlineTemplate>> captor = ArgumentCaptor.forClass(List.class);
        verify(deadlineTemplateRepository).saveAll(captor.capture());

        List<DeadlineTemplate> savedMissing = captor.getValue();
        assertThat(savedMissing).hasSize(8);
        assertThat(savedMissing)
                .extracting(DeadlineTemplate::getCode)
                .doesNotContain(DeadlineCodeConstants.DANG_KY_GVHD)
                .contains(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG);
    }

    @Test
    @UnitTestCase(
            id = "UTC394",
            method = "syncDefaultTemplates",
            type = Type.BOUNDARY,
            precondition = "Bảng deadline_templates đã có đầy đủ cả 9 mã chuẩn",
            input = "Không có",
            returns = "void; không gọi deadlineTemplateRepository.saveAll"
    )
    void UTC394_syncDefaultTemplates_allExist_doNotSave() {
        List<DeadlineTemplate> allTemplates = List.of(
                DeadlineTemplate.builder().code(DeadlineCodeConstants.DANG_KY_GVHD).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.TBM_CHOT_DS_GVHD_DU_KIEN).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.THANH_LAP_HOI_DONG).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.PHAN_CONG_GVPB).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.GVPB_NOP_BAN_MEM_NHAN_XET).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.TO_CHUC_HOI_DONG_BAO_VE).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.HOAN_THIEN_HO_SO_SAU_BAO_VE).build()
        );

        given(deadlineTemplateRepository.findAll()).willReturn(allTemplates);

        semesterDeadlineService.syncDefaultTemplates();

        verify(deadlineTemplateRepository, never()).saveAll(anyList());
    }

    // ===== batchUpdateDeadlines =====

    @Test
    @UnitTestCase(
            id = "UTC395",
            method = "batchUpdateDeadlines",
            type = Type.NORMAL,
            precondition = "Bản ghi SemesterDeadline thuộc template GLOBAL (SV_CHINH_SUA_NOP_LAI_DE_CUONG) bị dính major != null trước đó",
            input = "request cập nhật startDate, endDate hợp lệ",
            returns = "void; ép major = null cho mốc GLOBAL khi lưu qua semesterDeadlineRepository.saveAll"
    )
    void UTC395_batchUpdateDeadlines_globalDeadlineWithStaleMajor_clearMajorToNull() {
        Semester semester = Semester.builder()
                .id(1L)
                .status(SemesterStatus.ONGOING)
                .build();

        DeadlineTemplate globalTemplate = DeadlineTemplate.builder()
                .id(3L)
                .code(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG)
                .scope(DeadlineScope.GLOBAL)
                .stage(DeadlineStage.GIAO_NHAN)
                .build();

        Major staleMajor = Major.builder().id(5L).name("Kỹ thuật phần mềm").build();
        UUID deadlinePublicId = UUID.randomUUID();

        SemesterDeadline existingDeadline = SemesterDeadline.builder()
                .id(10L)
                .publicId(deadlinePublicId)
                .semester(semester)
                .template(globalTemplate)
                .major(staleMajor)
                .build();

        List<DeadlineTemplate> allTemplates = List.of(
                DeadlineTemplate.builder().code(DeadlineCodeConstants.DANG_KY_GVHD).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.TBM_CHOT_DS_GVHD_DU_KIEN).build(),
                globalTemplate,
                DeadlineTemplate.builder().code(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.THANH_LAP_HOI_DONG).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.PHAN_CONG_GVPB).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.GVPB_NOP_BAN_MEM_NHAN_XET).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.TO_CHUC_HOI_DONG_BAO_VE).build(),
                DeadlineTemplate.builder().code(DeadlineCodeConstants.HOAN_THIEN_HO_SO_SAU_BAO_VE).build()
        );

        given(deadlineTemplateRepository.findAll()).willReturn(allTemplates);
        given(semesterService.resolveSemesterEntity(semester.getPublicId().toString())).willReturn(semester);
        given(semesterDeadlineRepository.findByPublicId(deadlinePublicId)).willReturn(Optional.of(existingDeadline));

        LocalDateTime start = LocalDateTime.now().minusDays(1);
        LocalDateTime end = LocalDateTime.now().plusDays(5);

        DeadlineBatchUpdateRequest request = DeadlineBatchUpdateRequest.builder()
                .semesterId(semester.getPublicId())
                .deadlines(List.of(DeadlineItemUpdateRequest.builder()
                        .deadlineId(deadlinePublicId)
                        .templateId(globalTemplate.getPublicId())
                        .majorId(staleMajor.getPublicId())
                        .startDate(start)
                        .endDate(end)
                        .build()))
                .build();

        semesterDeadlineService.batchUpdateDeadlines(request);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<SemesterDeadline>> captor = ArgumentCaptor.forClass(List.class);
        verify(semesterDeadlineRepository).saveAll(captor.capture());
        SemesterDeadline saved = captor.getValue().get(0);

        assertThat(saved.getMajor()).isNull();
        assertThat(saved.getStartDate()).isEqualTo(start);
        assertThat(saved.getEndDate()).isEqualTo(end);
    }
}

