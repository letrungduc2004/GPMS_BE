package com.example.tlu_gpms_system.features.faculty.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.Role;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AccountRoleService;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.faculty.dto.request.MajorHeadRequest;
import com.example.tlu_gpms_system.features.faculty.dto.request.MajorUpdateRequest;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import com.example.tlu_gpms_system.features.faculty.entity.Faculty;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.mapper.MajorMapping;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class MajorServiceImplTest {

    @Mock
    private MajorRepository majorRepository;

    @Mock
    private AccountQueryService accountQueryService;

    @Mock
    private AccountRoleService accountRoleService;

    @Mock
    private MajorMapping majorMapping;

    @InjectMocks
    private MajorServiceImpl majorService;

    @Test
    @DisplayName("getById trả về thông tin ngành kèm id và publicId của giáo viên làm trưởng bộ môn")
    @UnitTestCase(id = "UTC001", method = "getById", type = Type.NORMAL, input = "id = majorPublicId")
    void getById_shouldReturnTeacherInfo() {
        UUID majorPublicId = UUID.randomUUID();
        Account headAccount = Account.builder().id(10L).firstName("Trần").lastName("Thị B").build();
        Major major = Major.builder().id(1L).publicId(majorPublicId).name("Hệ thống thông tin").head(headAccount).build();

        UUID teacherPublicId = UUID.randomUUID();
        Teacher teacher = Teacher.builder().id(20L).publicId(teacherPublicId).account(headAccount).build();

        MajorResponse majorResponse = MajorResponse.builder()
                .publicId(majorPublicId)
                .name("Hệ thống thông tin")
                .headAccountId(10L)
                .headFullName("Trần Thị B")
                .build();

        when(majorRepository.findByPublicId(majorPublicId)).thenReturn(Optional.of(major));
        when(majorMapping.toResponse(major)).thenReturn(majorResponse);
        when(accountQueryService.findTeacherByAccountId(10L)).thenReturn(Optional.of(teacher));

        MajorResponse result = majorService.getById(majorPublicId.toString());

        assertThat(result).isNotNull();
        assertThat(result.getHeadTeacherId()).isEqualTo(20L);
        assertThat(result.getHeadTeacherPublicId()).isEqualTo(teacherPublicId);
    }

    @Test
    @DisplayName("assignHead bằng teacherId thành công")
    @UnitTestCase(id = "UTC002", method = "assignHead", type = Type.NORMAL, input = "teacherId = 20L")
    void assignHead_withTeacherId_success() {
        UUID majorPublicId = UUID.randomUUID();
        Major major = Major.builder().id(1L).publicId(majorPublicId).name("Hệ thống thông tin").build();

        Account account = Account.builder().id(10L).status(true).build();
        Teacher teacher = Teacher.builder().id(20L).account(account).organization(TeacherOrganization.TLU_NAME).major(major).build();

        when(majorRepository.findByPublicId(majorPublicId)).thenReturn(Optional.of(major));
        when(accountQueryService.findTeacherById(20L)).thenReturn(Optional.of(teacher));
        when(accountQueryService.findAccountById(10L)).thenReturn(Optional.of(account));
        when(accountQueryService.findTeacherByAccountId(10L)).thenReturn(Optional.of(teacher));
        when(majorRepository.existsByHeadIdAndIdNot(10L, 1L)).thenReturn(false);

        MajorHeadRequest request = MajorHeadRequest.builder().teacherId(20L).build();
        majorService.assignHead(majorPublicId.toString(), request);

        verify(accountRoleService).grantRole(10L, Role.HEAD_OF_MAJOR);
        verify(majorRepository).saveAndFlush(major);
        assertThat(major.getHead()).isEqualTo(account);
    }

    @Test
    @DisplayName("update ngành với mã trùng ném MAJOR_CODE_EXIST")
    @UnitTestCase(id = "UTC003", method = "update", type = Type.ABNORMAL, input = "code = 'KTPM' trùng")
    void update_duplicateCode_throwsException() {
        UUID majorPublicId = UUID.randomUUID();
        Faculty faculty = Faculty.builder().id(5L).build();
        Major major = Major.builder().id(1L).publicId(majorPublicId).faculty(faculty).build();

        when(majorRepository.findByPublicId(majorPublicId)).thenReturn(Optional.of(major));
        when(majorRepository.existsByNameAndFacultyAndIdNot("Kỹ thuật phần mềm", faculty, 1L)).thenReturn(false);
        when(majorRepository.existsByCodeAndIdNot("KTPM", 1L)).thenReturn(true);

        MajorUpdateRequest request = MajorUpdateRequest.builder()
                .name("Kỹ thuật phần mềm")
                .code("KTPM")
                .status(ActiveStatus.ACTIVE)
                .build();

        assertThatThrownBy(() -> majorService.update(majorPublicId.toString(), request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.MAJOR_CODE_EXIST);
    }
}
