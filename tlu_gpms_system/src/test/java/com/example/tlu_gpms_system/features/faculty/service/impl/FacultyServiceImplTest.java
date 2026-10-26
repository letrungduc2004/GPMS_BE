package com.example.tlu_gpms_system.features.faculty.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.faculty.dto.request.MajorCreationRequest;
import com.example.tlu_gpms_system.features.faculty.dto.response.FacultyDetailResponse;
import com.example.tlu_gpms_system.features.faculty.dto.response.HeadCandidateResponse;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import com.example.tlu_gpms_system.features.faculty.entity.Faculty;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.mapper.FacultyMapping;
import com.example.tlu_gpms_system.features.faculty.mapper.MajorMapping;
import com.example.tlu_gpms_system.features.faculty.repository.FacultyRepository;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class FacultyServiceImplTest {

    @Mock
    private FacultyRepository facultyRepository;

    @Mock
    private MajorRepository majorRepository;

    @Mock
    private MajorService majorService;

    @Mock
    private AccountQueryService accountQueryService;

    @Mock
    private FacultyMapping facultyMapping;

    @Mock
    private MajorMapping majorMapping;

    @InjectMocks
    private FacultyServiceImpl facultyService;

    @Test
    @DisplayName("getById trả về chi tiết khoa kèm danh sách ngành và thông tin Trưởng bộ môn")
    @UnitTestCase(id = "UTC001", method = "getById", type = Type.NORMAL, input = "id = facultyPublicId")
    void getById_shouldReturnMajorsWithHeadTeacherInfo() {
        UUID facultyPublicId = UUID.randomUUID();
        Faculty faculty = Faculty.builder().id(1L).publicId(facultyPublicId).name("Công nghệ thông tin").code("CNTT").build();

        Account headAccount = Account.builder().id(10L).firstName("Nguyễn").lastName("Văn A").build();
        UUID majorPublicId = UUID.randomUUID();
        Major major = Major.builder().id(100L).publicId(majorPublicId).name("Kỹ thuật phần mềm").code("KTPM").faculty(faculty).head(headAccount).build();

        UUID teacherPublicId = UUID.randomUUID();
        Teacher teacher = Teacher.builder().id(50L).publicId(teacherPublicId).account(headAccount).major(major).build();

        FacultyDetailResponse detailResponse = FacultyDetailResponse.builder()
                .publicId(facultyPublicId)
                .code("CNTT")
                .name("Công nghệ thông tin")
                .build();

        MajorResponse majorResponse = MajorResponse.builder()
                .publicId(majorPublicId)
                .code("KTPM")
                .name("Kỹ thuật phần mềm")
                .headAccountId(10L)
                .headFullName("Nguyễn Văn A")
                .build();

        when(facultyRepository.findByPublicId(facultyPublicId)).thenReturn(Optional.of(faculty));
        when(facultyMapping.toDetailResponse(faculty)).thenReturn(detailResponse);
        when(majorRepository.findAllByFacultyOrderByNameAsc(faculty)).thenReturn(List.of(major));
        when(accountQueryService.findTeachersByAccountIds(List.of(10L))).thenReturn(Map.of(10L, teacher));
        when(majorMapping.toResponse(major)).thenReturn(majorResponse);

        FacultyDetailResponse result = facultyService.getById(facultyPublicId.toString());

        assertThat(result).isNotNull();
        assertThat(result.getMajors()).hasSize(1);
        MajorResponse resMajor = result.getMajors().get(0);
        assertThat(resMajor.getHeadAccountId()).isEqualTo(10L);
        assertThat(resMajor.getHeadFullName()).isEqualTo("Nguyễn Văn A");
        assertThat(resMajor.getHeadTeacherId()).isEqualTo(50L);
        assertThat(resMajor.getHeadTeacherPublicId()).isEqualTo(teacherPublicId);
    }

    @Test
    @DisplayName("addMajor thêm mới ngành với mã ngành bị trùng ném lỗi MAJOR_CODE_EXIST")
    @UnitTestCase(id = "UTC002", method = "addMajor", type = Type.ABNORMAL, input = "code = 'KTPM' trùng")
    void addMajor_duplicateCode_throwsException() {
        Faculty faculty = Faculty.builder().id(1L).build();
        when(facultyRepository.findByPublicId(any())).thenReturn(Optional.of(faculty));
        when(majorRepository.existsByNameAndFaculty("Kỹ thuật phần mềm", faculty)).thenReturn(false);
        when(majorRepository.existsByCode("KTPM")).thenReturn(true);

        MajorCreationRequest request = MajorCreationRequest.builder()
                .name("Kỹ thuật phần mềm")
                .code("KTPM")
                .build();

        assertThatThrownBy(() -> facultyService.addMajor(UUID.randomUUID().toString(), request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.MAJOR_CODE_EXIST);
    }

    @Test
    @DisplayName("addMajor thêm mới ngành và tự động gán Trưởng bộ môn khi có headTeacherId")
    @UnitTestCase(id = "UTC003", method = "addMajor", type = Type.NORMAL, input = "headTeacherId = 50L")
    void addMajor_withHeadTeacherId_assignsHead() {
        Faculty faculty = Faculty.builder().id(1L).build();
        Major major = Major.builder().id(100L).name("Kỹ thuật phần mềm").faculty(faculty).build();
        Account account = Account.builder().id(10L).build();
        Teacher teacher = Teacher.builder().id(50L).account(account).build();

        when(facultyRepository.findByPublicId(any())).thenReturn(Optional.of(faculty));
        when(majorRepository.existsByNameAndFaculty("Kỹ thuật phần mềm", faculty)).thenReturn(false);
        when(majorMapping.toEntity(any())).thenReturn(major);
        when(majorRepository.save(any())).thenReturn(major);
        when(accountQueryService.findTeacherById(50L)).thenReturn(Optional.of(teacher));

        MajorCreationRequest request = MajorCreationRequest.builder()
                .name("Kỹ thuật phần mềm")
                .headTeacherId(50L)
                .build();

        facultyService.addMajor(UUID.randomUUID().toString(), request);

        verify(majorRepository).save(any(Major.class));
        verify(majorService).assignHeadToMajor(major, 10L);
    }

    @Test
    @DisplayName("getHeadCandidates trả về danh sách ứng viên Trưởng bộ môn đang hoạt động")
    @UnitTestCase(id = "UTC004", method = "getHeadCandidates", type = Type.NORMAL, input = "no input")
    void getHeadCandidates_shouldReturnCandidates() {
        Account account = Account.builder()
                .id(10L)
                .firstName("Văn A")
                .lastName("Nguyễn")
                .email("vana@tlu.edu.vn")
                .build();
        Major major = Major.builder().name("Kỹ thuật phần mềm").build();
        UUID teacherPublicId = UUID.randomUUID();
        Teacher teacher = Teacher.builder()
                .id(50L)
                .publicId(teacherPublicId)
                .account(account)
                .major(major)
                .build();

        when(accountQueryService.findActiveInternalTeachers()).thenReturn(List.of(teacher));

        List<HeadCandidateResponse> candidates = facultyService.getHeadCandidates();

        assertThat(candidates).hasSize(1);
        HeadCandidateResponse candidate = candidates.get(0);
        assertThat(candidate.getId()).isEqualTo(10L);
        assertThat(candidate.getTeacherId()).isEqualTo(50L);
        assertThat(candidate.getTeacherPublicId()).isEqualTo(teacherPublicId);
        assertThat(candidate.getFullName()).isEqualTo("Văn A Nguyễn");
        assertThat(candidate.getEmail()).isEqualTo("vana@tlu.edu.vn");
        assertThat(candidate.getMajorName()).isEqualTo("Kỹ thuật phần mềm");
    }
}
