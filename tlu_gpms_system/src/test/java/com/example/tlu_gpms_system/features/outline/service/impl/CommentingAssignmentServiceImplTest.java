package com.example.tlu_gpms_system.features.outline.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.outline.dto.request.AutoAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.ManualAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.CommentingLecturerResponseDTO;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentAssignmentResponseDTO;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutline;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.mapper.CommentingLecturerMapping;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import jakarta.persistence.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommentingAssignmentServiceImplTest {

        @Mock
        private SemesterService semesterService;

        @Mock
        private AdvisorService advisorService;

        @Mock
        private TeacherRepository teacherRepository;

        @Mock
        private ThesisTopicRepository thesisTopicRepository;

        @Mock
        private ThesisOutlineRepository thesisOutlineRepository;

        @Mock
        private MajorScopeResolver majorScopeResolver;

        @Mock
        private com.example.tlu_gpms_system.features.account.repository.RoleRepository roleRepository;

        @Mock
        private com.example.tlu_gpms_system.features.account.repository.AccountRepository accountRepository;

        @Spy
        private CommentingLecturerMapping commentingLecturerMapping = Mappers
                        .getMapper(CommentingLecturerMapping.class);

        @InjectMocks
        private CommentingAssignmentServiceImpl commentingAssignmentService;

        private Semester mockSemester;
        private Teacher teacherA;
        private Teacher teacherB;
        private Teacher teacherC;
        private Major mockMajor;

        @BeforeEach
        void setUp() {
                mockMajor = Major.builder()
                                .id(1L)
                                .name("Kỹ thuật phần mềm")
                                .build();

                mockSemester = Semester.builder()
                                .id(100L)
                                .name("Học kỳ 1 2026-2027")
                                .build();

                Account accountA = Account.builder().id(11L).firstName("Nguyễn Văn").lastName("A")
                                .email("nva@tlu.edu.vn").build();
                teacherA = Teacher.builder()
                                .id(1L)
                                .teacherCode("GV001")
                                .account(accountA)
                                .major(mockMajor)
                                .academicTitle(AcademicTitle.builder().abbreviation("TS.").build())
                                .build();

                Account accountB = Account.builder().id(12L).firstName("Trần Thị").lastName("B").email("ttb@tlu.edu.vn")
                                .build();
                teacherB = Teacher.builder()
                                .id(2L)
                                .teacherCode("GV002")
                                .account(accountB)
                                .major(mockMajor)
                                .academicTitle(AcademicTitle.builder().abbreviation("ThS.").build())
                                .build();

                Account accountC = Account.builder().id(13L).firstName("Lê Văn").lastName("C").email("lvc@tlu.edu.vn")
                                .build();
                teacherC = Teacher.builder()
                                .id(3L)
                                .teacherCode("GV003")
                                .account(accountC)
                                .major(mockMajor)
                                .academicTitle(AcademicTitle.builder().abbreviation("PGS.TS.").build())
                                .build();

                Student student1 = Student.builder().id(101L).build();
                Student student2 = Student.builder().id(102L).build();
                Student student3 = Student.builder().id(103L).build();
                ThesisTopic topicA = ThesisTopic.builder().id(1L).student(student1).lecturer(teacherA).semester(mockSemester).build();
                ThesisTopic topicB = ThesisTopic.builder().id(2L).student(student2).lecturer(teacherB).semester(mockSemester).build();
                ThesisTopic topicC = ThesisTopic.builder().id(3L).student(student3).lecturer(teacherC).semester(mockSemester).build();
                lenient().when(thesisTopicRepository.findAllWithAllDetailsBySemesterId(anyLong()))
                                .thenReturn(List.of(topicA, topicB, topicC));

                // Role COMMENTING_LECTURER đã có sẵn trong DB
                com.example.tlu_gpms_system.features.account.entity.Role commentingRole =
                                new com.example.tlu_gpms_system.features.account.entity.Role();
                commentingRole.setName("COMMENTING_LECTURER");
                lenient().when(roleRepository.findById("COMMENTING_LECTURER")).thenReturn(Optional.of(commentingRole));
        }

        @Test
        @DisplayName("UTC001 - Lấy danh sách GV nhận xét kèm số lượng tải công việc thành công")
        void UTC001_getCommentingLecturersWithWorkload_success() {
                // Given
                when(semesterService.resolveSemesterEntity("100")).thenReturn(mockSemester);

                SemesterAdvisor saA = SemesterAdvisor.builder().id(1L).teacher(teacherA).semester(mockSemester)
                                .status(ActiveStatus.ACTIVE).build();
                SemesterAdvisor saB = SemesterAdvisor.builder().id(2L).teacher(teacherB).semester(mockSemester)
                                .status(ActiveStatus.ACTIVE).build();
                when(advisorService.getActiveSemesterAdvisors(100L)).thenReturn(List.of(saA, saB));

                Tuple tupleA = mock(Tuple.class);
                when(tupleA.get("lecturerId", Long.class)).thenReturn(1L);
                when(tupleA.get("topicCount", Long.class)).thenReturn(3L);
                when(thesisOutlineRepository.countCommentingStudentsByLecturer(100L)).thenReturn(List.of(tupleA));

                // When
                List<CommentingLecturerResponseDTO> result = commentingAssignmentService
                                .getCommentingLecturersWithWorkload("100");

                // Then
                assertThat(result).hasSize(2);
                // Teacher B has 0 commenting count, should be sorted first
                assertThat(result.get(0).getId()).isEqualTo(2L);
                assertThat(result.get(0).getCurrentCommentingCount()).isEqualTo(0L);
                assertThat(result.get(1).getId()).isEqualTo(1L);
                assertThat(result.get(1).getCurrentCommentingCount()).isEqualTo(3L);
        }

        @Test
        @DisplayName("UTC002 - Phân công thủ công thành công khi không bị trùng GVHD")
        void UTC002_assignCommentingLecturerManual_success() {
                // Given
                when(teacherRepository.findById(2L)).thenReturn(Optional.of(teacherB));

                Student student1 = Student.builder().id(101L).studentCode("SV001")
                                .account(Account.builder().firstName("Sinh viên").lastName("1").build()).build();
                ThesisTopic topic1 = ThesisTopic.builder()
                                .id(201L)
                                .student(student1)
                                .lecturer(teacherA) // Supervisor is Teacher A != Teacher B
                                .semester(mockSemester)
                                .status(TopicStatus.IN_PROGRESS)
                                .currentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED)
                                .build();

                ThesisOutline mockOutline = ThesisOutline.builder().id(301L).thesisTopic(topic1).build();
                when(thesisTopicRepository.findAllById(List.of(201L))).thenReturn(List.of(topic1));
                when(thesisOutlineRepository.findAllByThesisTopicIdIn(List.of(201L))).thenReturn(List.of(mockOutline));

                ManualAssignCommentingLecturerRequest request = ManualAssignCommentingLecturerRequest.builder()
                                .commentingLecturerId(2L)
                                .studentOrTopicIds(List.of(201L))
                                .build();

                // When
                commentingAssignmentService.assignCommentingLecturerManual(request);

                // Then
                assertThat(mockOutline.getReviewer()).isEqualTo(teacherB);
                verify(thesisOutlineRepository).saveAll(anyList());
                verify(thesisTopicRepository, never()).saveAll(anyList());
        }

        @Test
        @DisplayName("UTC003 - Phân công thủ công ném lỗi khi GVNX trùng với chính GVHD của sinh viên (BR-05)")
        void UTC003_assignCommentingLecturerManual_supervisorConflict_throwException() {
                // Given: Teacher A is chosen as commenting lecturer, but topic supervisor is
                // already Teacher A
                when(teacherRepository.findById(1L)).thenReturn(Optional.of(teacherA));

                Student student1 = Student.builder().id(101L).studentCode("SV001").build();
                ThesisTopic topic1 = ThesisTopic.builder()
                                .id(201L)
                                .student(student1)
                                .lecturer(teacherA) // Conflict!
                                .semester(mockSemester)
                                .build();

                when(thesisTopicRepository.findAllById(List.of(201L))).thenReturn(List.of(topic1));

                ManualAssignCommentingLecturerRequest request = ManualAssignCommentingLecturerRequest.builder()
                                .commentingLecturerId(1L)
                                .studentOrTopicIds(List.of(201L))
                                .build();

                // When & Then
                assertThatThrownBy(() -> commentingAssignmentService.assignCommentingLecturerManual(request))
                                .isInstanceOf(AppException.class)
                                .hasFieldOrPropertyWithValue("errorCode",
                                                ErrorCode.COMMENTING_LECTURER_CONFLICT_WITH_SUPERVISOR);

                verify(thesisTopicRepository, never()).saveAll(anyList());
        }

        @Test
        @DisplayName("UTC004 - Phân công thủ công ném lỗi khi không tìm thấy giảng viên nhận xét")
        void UTC004_assignCommentingLecturerManual_lecturerNotFound_throwException() {
                // Given
                when(teacherRepository.findById(999L)).thenReturn(Optional.empty());

                ManualAssignCommentingLecturerRequest request = ManualAssignCommentingLecturerRequest.builder()
                                .commentingLecturerId(999L)
                                .studentOrTopicIds(List.of(201L))
                                .build();

                // When & Then
                assertThatThrownBy(() -> commentingAssignmentService.assignCommentingLecturerManual(request))
                                .isInstanceOf(AppException.class)
                                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.COMMENTING_LECTURER_NOT_FOUND);
        }

        @Test
        @DisplayName("UTC005 - Phân công nhanh chia đều tự động cân bằng tải và tuyệt đối không trùng GVHD")
        void UTC005_distributeCommentingLecturersEqually_success() {
                // Given: 4 topics, 3 lecturers (Teacher A, B, C)
                when(semesterService.resolveSemesterEntity("100")).thenReturn(mockSemester);

                SemesterAdvisor saA = SemesterAdvisor.builder().teacher(teacherA).semester(mockSemester)
                                .status(ActiveStatus.ACTIVE).build();
                SemesterAdvisor saB = SemesterAdvisor.builder().teacher(teacherB).semester(mockSemester)
                                .status(ActiveStatus.ACTIVE).build();
                SemesterAdvisor saC = SemesterAdvisor.builder().teacher(teacherC).semester(mockSemester)
                                .status(ActiveStatus.ACTIVE).build();
                when(advisorService.getActiveSemesterAdvisors(100L)).thenReturn(List.of(saA, saB, saC));

                // 4 unassigned topics:
                // Topic 1: GVHD Teacher A
                // Topic 2: GVHD Teacher A
                // Topic 3: GVHD Teacher B
                // Topic 4: GVHD Teacher C
                Student s1 = Student.builder().id(101L).studentCode("SV01")
                                .account(Account.builder().firstName("SV").lastName("1").build()).build();
                ThesisTopic t1 = ThesisTopic.builder().id(201L).student(s1).lecturer(teacherA).name("Đề tài 1")
                                .status(TopicStatus.IN_PROGRESS).build();

                Student s2 = Student.builder().id(102L).studentCode("SV02")
                                .account(Account.builder().firstName("SV").lastName("2").build()).build();
                ThesisTopic t2 = ThesisTopic.builder().id(202L).student(s2).lecturer(teacherA).name("Đề tài 2")
                                .status(TopicStatus.IN_PROGRESS).build();

                Student s3 = Student.builder().id(103L).studentCode("SV03")
                                .account(Account.builder().firstName("SV").lastName("3").build()).build();
                ThesisTopic t3 = ThesisTopic.builder().id(203L).student(s3).lecturer(teacherB).name("Đề tài 3")
                                .status(TopicStatus.IN_PROGRESS).build();

                Student s4 = Student.builder().id(104L).studentCode("SV04")
                                .account(Account.builder().firstName("SV").lastName("4").build()).build();
                ThesisTopic t4 = ThesisTopic.builder().id(204L).student(s4).lecturer(teacherC).name("Đề tài 4")
                                .status(TopicStatus.IN_PROGRESS).build();

                when(thesisTopicRepository.findUnassignedTopicsBySemesterId(100L)).thenReturn(List.of(t1, t2, t3, t4));
                when(thesisOutlineRepository.countCommentingStudentsByLecturer(100L)).thenReturn(Collections.emptyList());

                AutoAssignCommentingLecturerRequest request = AutoAssignCommentingLecturerRequest.builder()
                                .semesterId("100")
                                .preview(false)
                                .build();

                // When
                List<StudentAssignmentResponseDTO> results = commentingAssignmentService
                                .distributeCommentingLecturersEqually(request);

                // Then
                assertThat(results).hasSize(4);

                // Verify: None of the topics have commenting lecturer equal to their
                // supervisor!
                for (StudentAssignmentResponseDTO dto : results) {
                        assertThat(dto.getCommentingLecturerId()).isNotNull();
                        assertThat(dto.getIsSupervisorConflict()).isFalse();
                }

                // Verify load balancing: 4 topics distributed among 3 lecturers
                // Maximum difference in assigned topics should be at most 1 (either 2, 1, 1 or
                // similar)
                Map<Long, Long> counts = new HashMap<>();
                for (StudentAssignmentResponseDTO dto : results) {
                        counts.put(dto.getCommentingLecturerId(),
                                        counts.getOrDefault(dto.getCommentingLecturerId(), 0L) + 1);
                }
                long maxCount = counts.values().stream().mapToLong(v -> v).max().orElse(0);
                long minCount = counts.values().stream().mapToLong(v -> v).min().orElse(0);
                assertThat(maxCount - minCount).isLessThanOrEqualTo(1);

                verify(thesisOutlineRepository).saveAll(anyList());
                verify(thesisTopicRepository, never()).saveAll(anyList());
        }

        @Test
        @DisplayName("UTC006 - Phân công nhanh ở chế độ preview=true chỉ trả về danh sách dự kiến và không commit DB")
        void UTC006_distributeCommentingLecturersEqually_previewMode_doesNotSave() {
                // Given
                when(semesterService.resolveSemesterEntity("100")).thenReturn(mockSemester);

                SemesterAdvisor saA = SemesterAdvisor.builder().teacher(teacherA).semester(mockSemester)
                                .status(ActiveStatus.ACTIVE).build();
                SemesterAdvisor saB = SemesterAdvisor.builder().teacher(teacherB).semester(mockSemester)
                                .status(ActiveStatus.ACTIVE).build();
                when(advisorService.getActiveSemesterAdvisors(100L)).thenReturn(List.of(saA, saB));

                Student s1 = Student.builder().id(101L).studentCode("SV01")
                                .account(Account.builder().firstName("SV").lastName("1").build()).build();
                ThesisTopic t1 = ThesisTopic.builder().id(201L).student(s1).lecturer(teacherA).name("Đề tài 1")
                                .status(TopicStatus.IN_PROGRESS).build();

                when(thesisTopicRepository.findUnassignedTopicsBySemesterId(100L)).thenReturn(List.of(t1));
                when(thesisOutlineRepository.countCommentingStudentsByLecturer(100L)).thenReturn(Collections.emptyList());

                AutoAssignCommentingLecturerRequest request = AutoAssignCommentingLecturerRequest.builder()
                                .semesterId("100")
                                .preview(true) // PREVIEW
                                .build();

                // When
                List<StudentAssignmentResponseDTO> results = commentingAssignmentService
                                .distributeCommentingLecturersEqually(request);

                // Then
                assertThat(results).hasSize(1);
                assertThat(results.get(0).getCommentingLecturerId()).isEqualTo(teacherB.getId());
                verify(thesisTopicRepository, never()).saveAll(anyList());
                verify(thesisOutlineRepository, never()).saveAll(anyList());
        }

        @Test
        @DisplayName("UTC007 - Phân công nhanh ném lỗi khi không có giảng viên hợp lệ (chỉ có 1 GV và là GVHD)")
        void UTC007_distributeCommentingLecturersEqually_noValidLecturer_throwException() {
                // Given: Only 1 eligible lecturer (Teacher A) and topic supervisor is also
                // Teacher A
                when(semesterService.resolveSemesterEntity("100")).thenReturn(mockSemester);

                SemesterAdvisor saA = SemesterAdvisor.builder().teacher(teacherA).semester(mockSemester)
                                .status(ActiveStatus.ACTIVE).build();
                when(advisorService.getActiveSemesterAdvisors(100L)).thenReturn(List.of(saA));

                Student s1 = Student.builder().id(101L).studentCode("SV01").build();
                ThesisTopic t1 = ThesisTopic.builder().id(201L).student(s1).lecturer(teacherA)
                                .status(TopicStatus.IN_PROGRESS).build();
                when(thesisTopicRepository.findUnassignedTopicsBySemesterId(100L)).thenReturn(List.of(t1));

                AutoAssignCommentingLecturerRequest request = AutoAssignCommentingLecturerRequest.builder()
                                .semesterId("100")
                                .preview(false)
                                .build();

                // When & Then
                assertThatThrownBy(() -> commentingAssignmentService.distributeCommentingLecturersEqually(request))
                                .isInstanceOf(AppException.class)
                                .hasFieldOrPropertyWithValue("errorCode",
                                                ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE);
        }

        @Test
        @DisplayName("UTC008 - Phân công nhanh ưu tiên tối đa giảng viên trong ngành của TBM")
        void UTC008_distributeCommentingLecturersEqually_prioritizesTbmMajorLecturers() {
                // Given:
                // TBM manages Major 1 (mockMajor)
                when(majorScopeResolver.current()).thenReturn(MajorScope.of(Set.of(1L)));
                when(semesterService.resolveSemesterEntity("100")).thenReturn(mockSemester);

                // Teacher A (Major 1) - Supervisor of topic 1 and topic 2
                // Teacher B (Major 1) - in TBM major
                // Teacher D (Major 2) - outside TBM major
                Major major2 = Major.builder().id(2L).name("Hệ thống thông tin").build();
                Teacher teacherD = Teacher.builder()
                                .id(4L)
                                .teacherCode("GV004")
                                .account(Account.builder().id(14L).firstName("Vũ").lastName("D").build())
                                .major(major2)
                                .build();

                SemesterAdvisor saA = SemesterAdvisor.builder().teacher(teacherA).semester(mockSemester)
                                .status(ActiveStatus.ACTIVE).build();
                SemesterAdvisor saB = SemesterAdvisor.builder().teacher(teacherB).semester(mockSemester)
                                .status(ActiveStatus.ACTIVE).build();
                SemesterAdvisor saD = SemesterAdvisor.builder().teacher(teacherD).semester(mockSemester)
                                .status(ActiveStatus.ACTIVE).build();
                when(advisorService.getActiveSemesterAdvisors(100L)).thenReturn(List.of(saA, saB, saD));

                Student studentD = Student.builder().id(104L).build();
                ThesisTopic topicD = ThesisTopic.builder().id(4L).student(studentD).lecturer(teacherD).semester(mockSemester).build();

                // 2 topics of student in Major 1 with GVHD = Teacher A
                Student s1 = Student.builder().id(101L).studentCode("SV01").major(mockMajor).build();
                ThesisTopic t1 = ThesisTopic.builder().id(201L).student(s1).lecturer(teacherA).name("Đề tài 1")
                                .status(TopicStatus.IN_PROGRESS).build();

                Student s2 = Student.builder().id(102L).studentCode("SV02").major(mockMajor).build();
                ThesisTopic t2 = ThesisTopic.builder().id(202L).student(s2).lecturer(teacherA).name("Đề tài 2")
                                .status(TopicStatus.IN_PROGRESS).build();

                when(thesisTopicRepository.findAllWithAllDetailsBySemesterId(anyLong()))
                                .thenReturn(List.of(t1, t2, topicD, ThesisTopic.builder().id(5L).student(studentD).lecturer(teacherB).semester(mockSemester).build()));

                when(thesisTopicRepository.findUnassignedTopicsBySemesterId(100L)).thenReturn(List.of(t1, t2));
                when(thesisOutlineRepository.countCommentingStudentsByLecturer(100L)).thenReturn(Collections.emptyList());

                AutoAssignCommentingLecturerRequest request = AutoAssignCommentingLecturerRequest.builder()
                                .semesterId("100")
                                .preview(false)
                                .build();

                // When
                List<StudentAssignmentResponseDTO> results = commentingAssignmentService
                                .distributeCommentingLecturersEqually(request);

                // Then:
                // Since Teacher B is in Major 1 (TBM major) and Teacher D is in Major 2,
                // BOTH topics MUST be assigned to Teacher B, even though Teacher D had 0
                // workload!
                assertThat(results).hasSize(2);
                assertThat(results.get(0).getCommentingLecturerId()).isEqualTo(teacherB.getId());
                assertThat(results.get(1).getCommentingLecturerId()).isEqualTo(teacherB.getId());
        }
}

