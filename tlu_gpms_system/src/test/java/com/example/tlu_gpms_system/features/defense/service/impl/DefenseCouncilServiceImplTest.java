package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AccountRoleService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignCouncilMembersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignCouncilMembersRequest.MemberSlotDto;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignStudentsRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.BatchCreateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.UpdateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilOverviewResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseCouncilResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.EligibleStudentTopicResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.TeacherCandidateResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.mapper.DefenseCouncilMapping;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.repository.ExaminerAssignmentRepository;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DefenseCouncilServiceImplTest {

    @Mock DefenseCouncilRepository councilRepository;
    @Mock DefenseCouncilMemberRepository memberRepository;
    @Mock DefenseAssignmentRepository assignmentRepository;
    @Mock ExaminerAssignmentRepository examinerAssignmentRepository;
    @Mock AccountQueryService accountQueryService;
    @Mock AccountRoleService accountRoleService;
    @Mock ThesisTopicService thesisTopicService;
    @Mock SemesterService semesterService;
    @Mock MajorService majorService;
    @Mock MajorScopeResolver majorScopeResolver;
    @Mock AuthenticationService authenticationService;

    @Spy
    DefenseCouncilMapping defenseCouncilMapping = Mappers.getMapper(DefenseCouncilMapping.class);

    @InjectMocks
    DefenseCouncilServiceImpl councilService;

    private static final String SEMESTER_ID = "1";
    private static final String MAJOR_ID = "KTPM";
    private static final LocalDateTime START = LocalDateTime.of(2026, 6, 1, 7, 30);
    private static final LocalDateTime END = LocalDateTime.of(2026, 6, 5, 17, 0);

    private Semester semester;
    private Major major;
    private Major otherMajor;
    private Account headOfMajor;

    @BeforeEach
    void setUp() {
        semester = Semester.builder().id(1L).academicYear("2025-2026").build();
        major = Major.builder().id(10L).code("KTPM").name("Kỹ thuật phần mềm").build();
        otherMajor = Major.builder().id(20L).code("HTTT").name("Hệ thống thông tin").build();
        headOfMajor = Account.builder().id(100L).firstName("Trưởng").lastName("Ngành").status(true).build();
    }

    // ===== Helper tạo dữ liệu =====

    private DefenseCouncil council(Long id, String code, CouncilStatus status) {
        return DefenseCouncil.builder()
                .id(id)
                .code(code)
                .name("HD KTPM " + id)
                .semester(semester)
                .major(major)
                .status(status)
                .defenseStartTime(START)
                .defenseEndTime(END)
                .build();
    }

    private Teacher teacher(Long id, String firstName, String lastName, String organization,
                            String email, Major teacherMajor, Boolean accountStatus) {
        Account account = Account.builder()
                .id(id + 1000)
                .firstName(firstName)
                .lastName(lastName)
                .email(email)
                .status(accountStatus)
                .build();
        return Teacher.builder()
                .id(id)
                .teacherCode("GV" + id)
                .organization(organization)
                .major(teacherMajor)
                .account(account)
                .build();
    }

    private Teacher tluTeacher(Long id) {
        return teacher(id, "Giảng", "Viên " + id, TeacherOrganization.TLU_NAME,
                "gv" + id + "@tlu.edu.vn", major, true);
    }

    private DefenseCouncilMember member(Long id, DefenseCouncil c, Teacher t, CouncilMemberRole role) {
        return DefenseCouncilMember.builder().id(id).council(c).teacher(t).role(role)
                .assignedAt(LocalDateTime.of(2026, 5, 1, 8, 0)).build();
    }

    private ThesisTopic eligibleTopic(Long id) {
        Student student = Student.builder().id(id + 500).studentCode("SV" + id).major(major)
                .account(Account.builder().firstName("Sinh").lastName("Viên " + id).build()).build();
        return ThesisTopic.builder()
                .id(id)
                .name("Đề tài " + id)
                .student(student)
                .semester(semester)
                .currentStage(ThesisStage.STAGE_4_REPORT_APPROVED)
                .status(TopicStatus.IN_PROGRESS)
                .build();
    }

    private AssignCouncilMembersRequest fullMembersRequest(Long ct, Long tk, Long uv1, Long uv2, Long uv3) {
        return new AssignCouncilMembersRequest(List.of(
                new MemberSlotDto(ct, CouncilMemberRole.CHAIRPERSON),
                new MemberSlotDto(tk, CouncilMemberRole.SECRETARY),
                new MemberSlotDto(uv1, CouncilMemberRole.COUNCIL_MEMBER),
                new MemberSlotDto(uv2, CouncilMemberRole.COUNCIL_MEMBER),
                new MemberSlotDto(uv3, CouncilMemberRole.COUNCIL_MEMBER)));
    }

    private BatchCreateCouncilRequest batchRequest(int quantity, LocalDateTime start, LocalDateTime end) {
        return new BatchCreateCouncilRequest(SEMESTER_ID, MAJOR_ID, quantity, start, end);
    }

    private void givenSemesterAndMajor() {
        given(semesterService.resolveSemesterEntity(SEMESTER_ID)).willReturn(semester);
        given(majorService.getMajorEntityByIdOrCode(MAJOR_ID)).willReturn(major);
    }

    private void givenCouncilSaveReturnsArgument() {
        given(councilRepository.save(any(DefenseCouncil.class))).willAnswer(inv -> inv.getArgument(0));
    }

    private void givenMemberSaveReturnsArgument() {
        given(memberRepository.save(any(DefenseCouncilMember.class))).willAnswer(inv -> inv.getArgument(0));
    }

    // ===== getCouncilOverview =====

    @Test
    @UnitTestCase(id = "UTC447", method = "getCouncilOverview", type = UnitTestCase.Type.NORMAL,
            precondition = "Học kỳ 2025-2026, ngành KTPM có 2 hội đồng: HĐ1 PUBLISHED đủ 5 thành viên, 3 sinh viên; HĐ2 DRAFT 2 thành viên, 0 sinh viên; có 4 sinh viên đang chờ gán",
            input = "semesterId = \"1\"; majorId = \"KTPM\"",
            returns = "CouncilOverviewResponse: 2 hội đồng (HĐ1 memberCount=5, studentCount=3; HĐ2 memberCount=2, studentCount=0), incompleteCouncilCount = 1, waitingStudentCount = 4")
    void UTC447_getCouncilOverview_twoCouncils_returnOverviewWithCounts() {
        givenSemesterAndMajor();
        DefenseCouncil c1 = council(1L, "KTPM202501", CouncilStatus.PUBLISHED);
        DefenseCouncil c2 = council(2L, "KTPM202502", CouncilStatus.DRAFT);
        given(councilRepository.findAllBySemesterIdAndMajorIdOrderByCodeAsc(1L, 10L)).willReturn(List.of(c1, c2));
        List<DefenseCouncilMember> members = new ArrayList<>();
        for (long i = 1; i <= 5; i++) {
            members.add(member(i, c1, tluTeacher(i), CouncilMemberRole.COUNCIL_MEMBER));
        }
        members.add(member(6L, c2, tluTeacher(6L), CouncilMemberRole.CHAIRPERSON));
        members.add(member(7L, c2, tluTeacher(7L), CouncilMemberRole.SECRETARY));
        given(memberRepository.findAllByCouncilIdInWithTeacherDetails(List.of(1L, 2L))).willReturn(members);
        given(assignmentRepository.findAllByCouncilIdIn(List.of(1L, 2L))).willReturn(List.of(
                DefenseAssignment.builder().council(c1).build(),
                DefenseAssignment.builder().council(c1).build(),
                DefenseAssignment.builder().council(c1).build()));
        given(thesisTopicService.countWaitingTopicsForDefense(1L, 10L)).willReturn(4L);

        CouncilOverviewResponse result = councilService.getCouncilOverview(SEMESTER_ID, MAJOR_ID);

        assertThat(result.councils()).hasSize(2);
        assertThat(result.councils().get(0).code()).isEqualTo("KTPM202501");
        assertThat(result.councils().get(0).memberCount()).isEqualTo(5);
        assertThat(result.councils().get(0).studentCount()).isEqualTo(3);
        assertThat(result.councils().get(1).memberCount()).isEqualTo(2);
        assertThat(result.councils().get(1).studentCount()).isZero();
        assertThat(result.incompleteCouncilCount()).isEqualTo(1);
        assertThat(result.waitingStudentCount()).isEqualTo(4);
    }

    @Test
    @UnitTestCase(id = "UTC448", method = "getCouncilOverview", type = UnitTestCase.Type.NORMAL,
            precondition = "Hội đồng có đủ 5 thành viên nhưng vẫn ở trạng thái DRAFT (chưa công bố)",
            input = "semesterId = \"1\"; majorId = \"KTPM\"",
            returns = "incompleteCouncilCount = 1 (hội đồng chưa công bố vẫn tính là chưa hoàn thiện)")
    void UTC448_getCouncilOverview_fullMembersButDraft_countAsIncomplete() {
        givenSemesterAndMajor();
        DefenseCouncil c1 = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        given(councilRepository.findAllBySemesterIdAndMajorIdOrderByCodeAsc(1L, 10L)).willReturn(List.of(c1));
        List<DefenseCouncilMember> members = new ArrayList<>();
        for (long i = 1; i <= 5; i++) {
            members.add(member(i, c1, tluTeacher(i), CouncilMemberRole.COUNCIL_MEMBER));
        }
        given(memberRepository.findAllByCouncilIdInWithTeacherDetails(List.of(1L))).willReturn(members);
        given(assignmentRepository.findAllByCouncilIdIn(List.of(1L))).willReturn(List.of());
        given(thesisTopicService.countWaitingTopicsForDefense(1L, 10L)).willReturn(0L);

        CouncilOverviewResponse result = councilService.getCouncilOverview(SEMESTER_ID, MAJOR_ID);

        assertThat(result.incompleteCouncilCount()).isEqualTo(1);
    }

    @Test
    @UnitTestCase(id = "UTC449", method = "getCouncilOverview", type = UnitTestCase.Type.BOUNDARY,
            precondition = "Ngành chưa có hội đồng nào trong học kỳ; không có sinh viên chờ gán",
            input = "semesterId = \"1\"; majorId = \"KTPM\"",
            returns = "CouncilOverviewResponse: councils rỗng, incompleteCouncilCount = 0, waitingStudentCount = 0; không truy vấn thành viên/phân công")
    void UTC449_getCouncilOverview_noCouncil_returnEmptyOverview() {
        givenSemesterAndMajor();
        given(councilRepository.findAllBySemesterIdAndMajorIdOrderByCodeAsc(1L, 10L)).willReturn(List.of());
        given(thesisTopicService.countWaitingTopicsForDefense(1L, 10L)).willReturn(0L);

        CouncilOverviewResponse result = councilService.getCouncilOverview(SEMESTER_ID, MAJOR_ID);

        assertThat(result.councils()).isEmpty();
        assertThat(result.incompleteCouncilCount()).isZero();
        assertThat(result.waitingStudentCount()).isZero();
        verify(memberRepository, never()).findAllByCouncilIdInWithTeacherDetails(any());
        verify(assignmentRepository, never()).findAllByCouncilIdIn(any());
    }

    @Test
    @UnitTestCase(id = "UTC450", method = "getCouncilOverview", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Trưởng ngành không phụ trách ngành KTPM (majorScopeResolver.requireAllows ném MAJOR_NOT_IN_SCOPE)",
            input = "semesterId = \"1\"; majorId = \"KTPM\"",
            exception = "AppException: MAJOR_NOT_IN_SCOPE (\"Bạn không có quyền thao tác trên ngành này\")")
    void UTC450_getCouncilOverview_majorNotInScope_throwAppException() {
        givenSemesterAndMajor();
        doThrow(new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE)).when(majorScopeResolver).requireAllows(major);

        assertThatThrownBy(() -> councilService.getCouncilOverview(SEMESTER_ID, MAJOR_ID))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
        verify(councilRepository, never()).findAllBySemesterIdAndMajorIdOrderByCodeAsc(anyLong(), anyLong());
    }

    // ===== batchCreateCouncils =====

    @Test
    @UnitTestCase(id = "UTC451", method = "batchCreateCouncils", type = UnitTestCase.Type.NORMAL,
            precondition = "Ngành KTPM, năm học 2025-2026, chưa có hội đồng nào trong học kỳ",
            input = "request = {semesterId: \"1\", majorId: \"KTPM\", quantity: 3, defenseStartTime: 2026-06-01 07:30, defenseEndTime: 2026-06-05 17:00}",
            returns = "3 hội đồng mã KTPM202501, KTPM202502, KTPM202503; tên \"HD KTPM 01..03\"; trạng thái DRAFT; createdBy = tài khoản đang đăng nhập")
    void UTC451_batchCreateCouncils_validRequest_createCouncilsWithGeneratedCodes() {
        givenSemesterAndMajor();
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(councilRepository.countBySemesterIdAndMajorId(1L, 10L)).willReturn(0);
        givenCouncilSaveReturnsArgument();

        List<DefenseCouncilResponse> result = councilService.batchCreateCouncils(batchRequest(3, START, END));

        assertThat(result).extracting(DefenseCouncilResponse::code)
                .containsExactly("KTPM202501", "KTPM202502", "KTPM202503");
        assertThat(result).extracting(DefenseCouncilResponse::name)
                .containsExactly("HD KTPM 01", "HD KTPM 02", "HD KTPM 03");
        assertThat(result).allSatisfy(r -> {
            assertThat(r.status()).isEqualTo(CouncilStatus.DRAFT);
            assertThat(r.defenseStartTime()).isEqualTo(START);
            assertThat(r.defenseEndTime()).isEqualTo(END);
        });
        ArgumentCaptor<DefenseCouncil> captor = ArgumentCaptor.forClass(DefenseCouncil.class);
        verify(councilRepository, times(3)).save(captor.capture());
        assertThat(captor.getAllValues()).allSatisfy(c -> {
            assertThat(c.getCreatedBy()).isSameAs(headOfMajor);
            assertThat(c.getSemester()).isSameAs(semester);
            assertThat(c.getMajor()).isSameAs(major);
        });
    }

    @Test
    @UnitTestCase(id = "UTC452", method = "batchCreateCouncils", type = UnitTestCase.Type.NORMAL,
            precondition = "Ngành KTPM đã có 2 hội đồng trong học kỳ (KTPM202501, KTPM202502)",
            input = "request = {quantity: 5 (tổng số hội đồng mong muốn), defenseStartTime: 2026-06-01 07:30, defenseEndTime: 2026-06-05 17:00}",
            returns = "Tạo thêm 3 hội đồng mã KTPM202503, KTPM202504, KTPM202505 để tổng số hội đồng của ngành là 5")
    void UTC452_batchCreateCouncils_existingCouncils_createMissingToReachTotal() {
        givenSemesterAndMajor();
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(councilRepository.countBySemesterIdAndMajorId(1L, 10L)).willReturn(2);
        givenCouncilSaveReturnsArgument();

        List<DefenseCouncilResponse> result = councilService.batchCreateCouncils(batchRequest(5, START, END));

        assertThat(result).extracting(DefenseCouncilResponse::code)
                .containsExactly("KTPM202503", "KTPM202504", "KTPM202505");
        verify(councilRepository, times(3)).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC453", method = "batchCreateCouncils", type = UnitTestCase.Type.NORMAL,
            precondition = "Chưa có hội đồng của ngành nhưng mã KTPM202501 đã tồn tại trong học kỳ (councilRepository.existsBySemesterIdAndCode trả về true)",
            input = "request = {quantity: 1, defenseStartTime: 2026-06-01 07:30, defenseEndTime: 2026-06-05 17:00}",
            returns = "1 hội đồng mã KTPM202502, tên \"HD KTPM 02\" (bỏ qua mã đã bị trùng)")
    void UTC453_batchCreateCouncils_codeExists_skipToNextCode() {
        givenSemesterAndMajor();
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(councilRepository.countBySemesterIdAndMajorId(1L, 10L)).willReturn(0);
        given(councilRepository.existsBySemesterIdAndCode(1L, "KTPM202501")).willReturn(true);
        givenCouncilSaveReturnsArgument();

        List<DefenseCouncilResponse> result = councilService.batchCreateCouncils(batchRequest(1, START, END));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).code()).isEqualTo("KTPM202502");
        assertThat(result.get(0).name()).isEqualTo("HD KTPM 02");
    }

    @Test
    @UnitTestCase(id = "UTC454", method = "batchCreateCouncils", type = UnitTestCase.Type.NORMAL,
            precondition = "Học kỳ không có academicYear, startDate = 2026-01-10",
            input = "request = {quantity: 1, defenseStartTime: 2026-06-01 07:30, defenseEndTime: 2026-06-05 17:00}",
            returns = "1 hội đồng mã KTPM202601 (năm lấy theo ngày bắt đầu học kỳ)")
    void UTC454_batchCreateCouncils_noAcademicYear_useSemesterStartYear() {
        semester = Semester.builder().id(1L).startDate(LocalDate.of(2026, 1, 10)).build();
        givenSemesterAndMajor();
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(councilRepository.countBySemesterIdAndMajorId(1L, 10L)).willReturn(0);
        givenCouncilSaveReturnsArgument();

        List<DefenseCouncilResponse> result = councilService.batchCreateCouncils(batchRequest(1, START, END));

        assertThat(result.get(0).code()).isEqualTo("KTPM202601");
    }

    @Test
    @UnitTestCase(id = "UTC455", method = "batchCreateCouncils", type = UnitTestCase.Type.BOUNDARY,
            precondition = "Chưa có hội đồng nào trong học kỳ",
            input = "request = {quantity: 1 (giá trị nhỏ nhất), defenseStartTime: 2026-06-01 07:30, defenseEndTime: 2026-06-05 17:00}",
            returns = "Tạo đúng 1 hội đồng mã KTPM202501")
    void UTC455_batchCreateCouncils_quantityMin_createOneCouncil() {
        givenSemesterAndMajor();
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(councilRepository.countBySemesterIdAndMajorId(1L, 10L)).willReturn(0);
        givenCouncilSaveReturnsArgument();

        List<DefenseCouncilResponse> result = councilService.batchCreateCouncils(batchRequest(1, START, END));

        assertThat(result).extracting(DefenseCouncilResponse::code).containsExactly("KTPM202501");
        verify(councilRepository, times(1)).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC456", method = "batchCreateCouncils", type = UnitTestCase.Type.NORMAL,
            precondition = "Chưa có hội đồng nào trong học kỳ",
            input = "request = {quantity: 20 (số lượng lớn, không giới hạn trên), defenseStartTime: 2026-06-01 07:30, defenseEndTime: 2026-06-05 17:00}",
            returns = "Tạo đúng 20 hội đồng, mã từ KTPM202501 đến KTPM202520")
    void UTC456_batchCreateCouncils_largeQuantity_createTwentyCouncils() {
        givenSemesterAndMajor();
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(councilRepository.countBySemesterIdAndMajorId(1L, 10L)).willReturn(0);
        givenCouncilSaveReturnsArgument();

        List<DefenseCouncilResponse> result = councilService.batchCreateCouncils(batchRequest(20, START, END));

        assertThat(result).hasSize(20);
        assertThat(result.get(0).code()).isEqualTo("KTPM202501");
        assertThat(result.get(19).code()).isEqualTo("KTPM202520");
        verify(councilRepository, times(20)).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC457", method = "batchCreateCouncils", type = UnitTestCase.Type.BOUNDARY,
            precondition = "N/A",
            input = "request = {quantity: 1, defenseStartTime: 2026-06-01 07:30, defenseEndTime: 2026-06-01 07:30 (bằng thời gian bắt đầu)}",
            exception = "AppException: COUNCIL_DATES_INVALID (\"Ngày kết thúc bảo vệ phải sau ngày bắt đầu bảo vệ\")")
    void UTC457_batchCreateCouncils_endEqualsStart_throwAppException() {
        assertThatThrownBy(() -> councilService.batchCreateCouncils(batchRequest(1, START, START)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_DATES_INVALID);
        verify(councilRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC458", method = "batchCreateCouncils", type = UnitTestCase.Type.ABNORMAL,
            precondition = "N/A",
            input = "request = {quantity: 2, defenseStartTime: 2026-06-05 17:00, defenseEndTime: 2026-06-01 07:30 (trước thời gian bắt đầu)}",
            exception = "AppException: COUNCIL_DATES_INVALID (\"Ngày kết thúc bảo vệ phải sau ngày bắt đầu bảo vệ\")")
    void UTC458_batchCreateCouncils_endBeforeStart_throwAppException() {
        assertThatThrownBy(() -> councilService.batchCreateCouncils(batchRequest(2, END, START)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_DATES_INVALID);
        verify(semesterService, never()).resolveSemesterEntity(any());
        verify(councilRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC459", method = "batchCreateCouncils", type = UnitTestCase.Type.ABNORMAL,
            precondition = "semesterService.resolveSemesterEntity ném SEMESTER_NOT_FOUND",
            input = "request = {semesterId: \"999\", majorId: \"KTPM\", quantity: 1, defenseStartTime: 2026-06-01 07:30, defenseEndTime: 2026-06-05 17:00}",
            exception = "AppException: SEMESTER_NOT_FOUND (\"Không tìm thấy học kỳ yêu cầu\")")
    void UTC459_batchCreateCouncils_semesterNotFound_throwAppException() {
        given(semesterService.resolveSemesterEntity("999")).willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));
        BatchCreateCouncilRequest req = new BatchCreateCouncilRequest("999", MAJOR_ID, 1, START, END);

        assertThatThrownBy(() -> councilService.batchCreateCouncils(req))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_NOT_FOUND);
        verify(councilRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC460", method = "batchCreateCouncils", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Trưởng ngành không phụ trách ngành KTPM (majorScopeResolver.requireAllows ném MAJOR_NOT_IN_SCOPE)",
            input = "request = {quantity: 1, defenseStartTime: 2026-06-01 07:30, defenseEndTime: 2026-06-05 17:00}",
            exception = "AppException: MAJOR_NOT_IN_SCOPE (\"Bạn không có quyền thao tác trên ngành này\")")
    void UTC460_batchCreateCouncils_majorNotInScope_throwAppException() {
        givenSemesterAndMajor();
        doThrow(new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE)).when(majorScopeResolver).requireAllows(major);

        assertThatThrownBy(() -> councilService.batchCreateCouncils(batchRequest(1, START, END)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
        verify(councilRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC512", method = "batchCreateCouncils", type = UnitTestCase.Type.BOUNDARY,
            precondition = "Ngành KTPM đã có 5 hội đồng trong học kỳ",
            input = "request = {quantity: 6 (lớn hơn số đã có đúng 1), defenseStartTime: 2026-06-01 07:30, defenseEndTime: 2026-06-05 17:00}",
            returns = "Tạo thêm đúng 1 hội đồng mã KTPM202506 (tổng 6)")
    void UTC512_batchCreateCouncils_quantityExistingPlusOne_createOneCouncil() {
        givenSemesterAndMajor();
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(councilRepository.countBySemesterIdAndMajorId(1L, 10L)).willReturn(5);
        givenCouncilSaveReturnsArgument();

        List<DefenseCouncilResponse> result = councilService.batchCreateCouncils(batchRequest(6, START, END));

        assertThat(result).extracting(DefenseCouncilResponse::code).containsExactly("KTPM202506");
        verify(councilRepository, times(1)).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC513", method = "batchCreateCouncils", type = UnitTestCase.Type.BOUNDARY,
            precondition = "Ngành KTPM đã có 5 hội đồng trong học kỳ",
            input = "request = {quantity: 5 (bằng số đã có), defenseStartTime: 2026-06-01 07:30, defenseEndTime: 2026-06-05 17:00}",
            exception = "AppException: COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING (\"Số lượng hội đồng phải lớn hơn số hội đồng hiện có của ngành trong học kỳ (5)\")")
    void UTC513_batchCreateCouncils_quantityEqualsExisting_throwAppException() {
        givenSemesterAndMajor();
        given(councilRepository.countBySemesterIdAndMajorId(1L, 10L)).willReturn(5);

        assertThatThrownBy(() -> councilService.batchCreateCouncils(batchRequest(5, START, END)))
                .isInstanceOf(AppException.class)
                .hasMessage("Số lượng hội đồng phải lớn hơn số hội đồng hiện có của ngành trong học kỳ (5)")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING);
        verify(councilRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC514", method = "batchCreateCouncils", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Ngành KTPM đã có 5 hội đồng trong học kỳ",
            input = "request = {quantity: 3 (nhỏ hơn số đã có), defenseStartTime: 2026-06-01 07:30, defenseEndTime: 2026-06-05 17:00}",
            exception = "AppException: COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING (\"Số lượng hội đồng phải lớn hơn số hội đồng hiện có của ngành trong học kỳ (5)\")")
    void UTC514_batchCreateCouncils_quantityLessThanExisting_throwAppException() {
        givenSemesterAndMajor();
        given(councilRepository.countBySemesterIdAndMajorId(1L, 10L)).willReturn(5);

        assertThatThrownBy(() -> councilService.batchCreateCouncils(batchRequest(3, START, END)))
                .isInstanceOf(AppException.class)
                .hasMessage("Số lượng hội đồng phải lớn hơn số hội đồng hiện có của ngành trong học kỳ (5)")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING);
        verify(councilRepository, never()).save(any());
        verify(councilRepository, never()).existsBySemesterIdAndCode(anyLong(), any());
    }

    // ===== updateCouncil =====

    @Test
    @UnitTestCase(id = "UTC461", method = "updateCouncil", type = UnitTestCase.Type.NORMAL,
            precondition = "Hội đồng DRAFT tồn tại, có 2 thành viên và 4 sinh viên",
            input = "councilPublicId = <uuid hội đồng>; request = {location: \"  P301 - Nhà C1  \", defenseStartTime: 2026-06-02 08:00, defenseEndTime: 2026-06-03 17:00}",
            returns = "DefenseCouncilResponse: location = \"P301 - Nhà C1\" (đã trim), thời gian bảo vệ mới, memberCount = 2, studentCount = 4; gọi councilRepository.save 1 lần")
    void UTC461_updateCouncil_validRequest_updateLocationAndTime() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        givenCouncilSaveReturnsArgument();
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(
                member(1L, c, tluTeacher(1L), CouncilMemberRole.CHAIRPERSON),
                member(2L, c, tluTeacher(2L), CouncilMemberRole.SECRETARY)));
        given(assignmentRepository.countByCouncilId(1L)).willReturn(4);
        LocalDateTime newStart = LocalDateTime.of(2026, 6, 2, 8, 0);
        LocalDateTime newEnd = LocalDateTime.of(2026, 6, 3, 17, 0);

        DefenseCouncilResponse result = councilService.updateCouncil(c.getPublicId(),
                new UpdateCouncilRequest("  P301 - Nhà C1  ", newStart, newEnd));

        assertThat(result.location()).isEqualTo("P301 - Nhà C1");
        assertThat(result.defenseStartTime()).isEqualTo(newStart);
        assertThat(result.defenseEndTime()).isEqualTo(newEnd);
        assertThat(result.memberCount()).isEqualTo(2);
        assertThat(result.studentCount()).isEqualTo(4);
        verify(councilRepository).save(c);
    }

    @Test
    @UnitTestCase(id = "UTC462", method = "updateCouncil", type = UnitTestCase.Type.NORMAL,
            precondition = "Hội đồng PUBLISHED tồn tại với lịch 2026-06-01 07:30 → 2026-06-05 17:00",
            input = "councilPublicId = <uuid hội đồng>; request = {location: \"P205\", defenseStartTime: null, defenseEndTime: null}",
            returns = "DefenseCouncilResponse: location = \"P205\", giữ nguyên thời gian bảo vệ cũ")
    void UTC462_updateCouncil_onlyLocation_keepOldTime() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.PUBLISHED);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        givenCouncilSaveReturnsArgument();
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());
        given(assignmentRepository.countByCouncilId(1L)).willReturn(0);

        DefenseCouncilResponse result = councilService.updateCouncil(c.getPublicId(),
                new UpdateCouncilRequest("P205", null, null));

        assertThat(result.location()).isEqualTo("P205");
        assertThat(result.defenseStartTime()).isEqualTo(START);
        assertThat(result.defenseEndTime()).isEqualTo(END);
    }

    @Test
    @UnitTestCase(id = "UTC463", method = "updateCouncil", type = UnitTestCase.Type.ABNORMAL,
            precondition = "councilRepository.findByPublicId trả về rỗng",
            input = "councilPublicId = <uuid không tồn tại>; request = {location: \"P301\"}",
            exception = "AppException: COUNCIL_NOT_FOUND (\"Không tìm thấy Hội đồng bảo vệ\")")
    void UTC463_updateCouncil_councilNotFound_throwAppException() {
        UUID id = UUID.randomUUID();
        given(councilRepository.findByPublicId(id)).willReturn(Optional.empty());

        assertThatThrownBy(() -> councilService.updateCouncil(id, new UpdateCouncilRequest("P301", null, null)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_NOT_FOUND);
        verify(councilRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC464", method = "updateCouncil", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng đã ở trạng thái COMPLETED",
            input = "councilPublicId = <uuid hội đồng>; request = {location: \"P301\"}",
            exception = "AppException: COUNCIL_CANNOT_BE_MODIFIED (\"Không thể thay đổi thành viên của Hội đồng đã kết thúc hoặc đã hủy\")")
    void UTC464_updateCouncil_councilCompleted_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.COMPLETED);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));

        assertThatThrownBy(() -> councilService.updateCouncil(c.getPublicId(), new UpdateCouncilRequest("P301", null, null)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_CANNOT_BE_MODIFIED);
        verify(councilRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC465", method = "updateCouncil", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng đã ở trạng thái CANCELLED",
            input = "councilPublicId = <uuid hội đồng>; request = {location: \"P301\"}",
            exception = "AppException: COUNCIL_CANNOT_BE_MODIFIED (\"Không thể thay đổi thành viên của Hội đồng đã kết thúc hoặc đã hủy\")")
    void UTC465_updateCouncil_councilCancelled_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.CANCELLED);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));

        assertThatThrownBy(() -> councilService.updateCouncil(c.getPublicId(), new UpdateCouncilRequest("P301", null, null)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_CANNOT_BE_MODIFIED);
        verify(councilRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC466", method = "updateCouncil", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng DRAFT có thời gian bắt đầu 2026-06-01 07:30",
            input = "councilPublicId = <uuid hội đồng>; request = {defenseStartTime: null, defenseEndTime: 2026-05-31 17:00 (trước thời gian bắt đầu hiện tại)}",
            exception = "AppException: COUNCIL_DATES_INVALID (\"Ngày kết thúc bảo vệ phải sau ngày bắt đầu bảo vệ\")")
    void UTC466_updateCouncil_endBeforeCurrentStart_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        UpdateCouncilRequest req = new UpdateCouncilRequest(null, null, LocalDateTime.of(2026, 5, 31, 17, 0));

        assertThatThrownBy(() -> councilService.updateCouncil(c.getPublicId(), req))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_DATES_INVALID);
        assertThat(c.getDefenseEndTime()).isEqualTo(END);
        verify(councilRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC467", method = "updateCouncil", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng thuộc ngành mà Trưởng ngành không phụ trách (requireAllows ném MAJOR_NOT_IN_SCOPE)",
            input = "councilPublicId = <uuid hội đồng>; request = {location: \"P301\"}",
            exception = "AppException: MAJOR_NOT_IN_SCOPE (\"Bạn không có quyền thao tác trên ngành này\")")
    void UTC467_updateCouncil_majorNotInScope_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        doThrow(new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE)).when(majorScopeResolver).requireAllows(major);

        assertThatThrownBy(() -> councilService.updateCouncil(c.getPublicId(), new UpdateCouncilRequest("P301", null, null)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
        verify(councilRepository, never()).save(any());
    }

    // ===== getCandidateTeachers =====

    /**
     * 3 giảng viên mẫu:
     * - GV1 "Nguyễn Văn An": trong trường, thuộc ngành KTPM, đã là thành viên HĐ KTPM202501
     * - GV2 "Trần Thị Bình": trong trường, ngành HTTT
     * - GV3 "Lê Văn Cường": ngoài trường (ĐH Bách khoa Hà Nội, email gmail)
     */
    private void givenThreeCandidateTeachers() {
        givenSemesterAndMajor();
        Teacher gv1 = teacher(1L, "Nguyễn Văn", "An", TeacherOrganization.TLU_NAME, "an@tlu.edu.vn", major, true);
        Teacher gv2 = teacher(2L, "Trần Thị", "Bình", TeacherOrganization.TLU_NAME, "binh@tlu.edu.vn", otherMajor, true);
        Teacher gv3 = teacher(3L, "Lê Văn", "Cường", "Đại học Bách khoa Hà Nội", "cuong@gmail.com", null, false);
        DefenseCouncil c1 = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        given(memberRepository.findAllByCouncilSemesterId(1L))
                .willReturn(List.of(member(1L, c1, gv1, CouncilMemberRole.CHAIRPERSON)));
        given(accountQueryService.findAllTeachersWithDetails()).willReturn(List.of(gv3, gv2, gv1));
    }

    @Test
    @UnitTestCase(id = "UTC468", method = "getCandidateTeachers", type = UnitTestCase.Type.NORMAL,
            precondition = "Có 3 giảng viên: GV1 trong ngành KTPM (đã ở HĐ KTPM202501), GV2 ngành HTTT, GV3 ngoài trường",
            input = "semesterId = \"1\"; majorId = \"KTPM\"; scope = null; assignedOnly = false; keyword = null",
            returns = "3 giảng viên sắp theo họ tên: GV3 Lê Văn Cường (EXTERNAL), GV1 Nguyễn Văn An (IN_MAJOR, isAssigned = true, assignedCouncilCodes = [KTPM202501]), GV2 Trần Thị Bình (OUT_MAJOR)")
    void UTC468_getCandidateTeachers_scopeAll_returnAllSortedByName() {
        givenThreeCandidateTeachers();

        List<TeacherCandidateResponse> result =
                councilService.getCandidateTeachers(SEMESTER_ID, MAJOR_ID, null, false, null);

        assertThat(result).extracting(TeacherCandidateResponse::fullName)
                .containsExactly("Lê Văn Cường", "Nguyễn Văn An", "Trần Thị Bình");
        assertThat(result).extracting(TeacherCandidateResponse::scope)
                .containsExactly("EXTERNAL", "IN_MAJOR", "OUT_MAJOR");
        assertThat(result.get(1).isAssigned()).isTrue();
        assertThat(result.get(1).assignedCouncilCodes()).containsExactly("KTPM202501");
        assertThat(result.get(0).isAssigned()).isFalse();
        assertThat(result.get(0).assignedCouncilCodes()).isEmpty();
    }

    @Test
    @UnitTestCase(id = "UTC469", method = "getCandidateTeachers", type = UnitTestCase.Type.NORMAL,
            precondition = "Có 3 giảng viên: GV1 trong ngành KTPM, GV2 ngành HTTT, GV3 ngoài trường",
            input = "scope = \" in_major \" (chữ thường, có khoảng trắng); assignedOnly = false; keyword = null",
            returns = "Chỉ GV1 Nguyễn Văn An (scope IN_MAJOR)")
    void UTC469_getCandidateTeachers_scopeInMajor_returnOnlyInMajor() {
        givenThreeCandidateTeachers();

        List<TeacherCandidateResponse> result =
                councilService.getCandidateTeachers(SEMESTER_ID, MAJOR_ID, " in_major ", false, null);

        assertThat(result).extracting(TeacherCandidateResponse::teacherId).containsExactly(1L);
    }

    @Test
    @UnitTestCase(id = "UTC470", method = "getCandidateTeachers", type = UnitTestCase.Type.NORMAL,
            precondition = "Có 3 giảng viên: GV1 trong ngành KTPM, GV2 ngành HTTT, GV3 ngoài trường",
            input = "scope = \"OUT_MAJOR\"; assignedOnly = false; keyword = null",
            returns = "Chỉ GV2 Trần Thị Bình (trong trường, khác ngành)")
    void UTC470_getCandidateTeachers_scopeOutMajor_returnOnlyOutMajor() {
        givenThreeCandidateTeachers();

        List<TeacherCandidateResponse> result =
                councilService.getCandidateTeachers(SEMESTER_ID, MAJOR_ID, "OUT_MAJOR", false, null);

        assertThat(result).extracting(TeacherCandidateResponse::teacherId).containsExactly(2L);
    }

    @Test
    @UnitTestCase(id = "UTC471", method = "getCandidateTeachers", type = UnitTestCase.Type.NORMAL,
            precondition = "Có 3 giảng viên: GV1 trong ngành KTPM, GV2 ngành HTTT, GV3 ngoài trường",
            input = "scope = \"EXTERNAL\"; assignedOnly = false; keyword = null",
            returns = "Chỉ GV3 Lê Văn Cường (ngoài trường, majorName = \"Ngoài trường\")")
    void UTC471_getCandidateTeachers_scopeExternal_returnOnlyExternal() {
        givenThreeCandidateTeachers();

        List<TeacherCandidateResponse> result =
                councilService.getCandidateTeachers(SEMESTER_ID, MAJOR_ID, "EXTERNAL", false, null);

        assertThat(result).extracting(TeacherCandidateResponse::teacherId).containsExactly(3L);
        assertThat(result.get(0).majorName()).isEqualTo("Ngoài trường");
    }

    @Test
    @UnitTestCase(id = "UTC472", method = "getCandidateTeachers", type = UnitTestCase.Type.NORMAL,
            precondition = "Chỉ GV1 đã là thành viên hội đồng trong học kỳ",
            input = "scope = null; assignedOnly = true; keyword = null",
            returns = "Chỉ GV1 Nguyễn Văn An (isAssigned = true)")
    void UTC472_getCandidateTeachers_assignedOnly_returnOnlyAssigned() {
        givenThreeCandidateTeachers();

        List<TeacherCandidateResponse> result =
                councilService.getCandidateTeachers(SEMESTER_ID, MAJOR_ID, null, true, null);

        assertThat(result).extracting(TeacherCandidateResponse::teacherId).containsExactly(1L);
        assertThat(result.get(0).isAssigned()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC473", method = "getCandidateTeachers", type = UnitTestCase.Type.NORMAL,
            precondition = "Có 3 giảng viên: GV1 An, GV2 Bình, GV3 Cường",
            input = "scope = null; assignedOnly = false; keyword = \"  BÌNH  \" (chữ hoa, có khoảng trắng)",
            returns = "Chỉ GV2 Trần Thị Bình (tìm không phân biệt hoa thường, bỏ khoảng trắng 2 đầu)")
    void UTC473_getCandidateTeachers_keywordByName_returnMatchedTeacher() {
        givenThreeCandidateTeachers();

        List<TeacherCandidateResponse> result =
                councilService.getCandidateTeachers(SEMESTER_ID, MAJOR_ID, null, false, "  BÌNH  ");

        assertThat(result).extracting(TeacherCandidateResponse::teacherId).containsExactly(2L);
    }

    @Test
    @UnitTestCase(id = "UTC474", method = "getCandidateTeachers", type = UnitTestCase.Type.NORMAL,
            precondition = "Có 3 giảng viên; GV3 có email cuong@gmail.com",
            input = "scope = null; assignedOnly = false; keyword = \"gmail.com\"",
            returns = "Chỉ GV3 Lê Văn Cường (tìm theo email)")
    void UTC474_getCandidateTeachers_keywordByEmail_returnMatchedTeacher() {
        givenThreeCandidateTeachers();

        List<TeacherCandidateResponse> result =
                councilService.getCandidateTeachers(SEMESTER_ID, MAJOR_ID, null, false, "gmail.com");

        assertThat(result).extracting(TeacherCandidateResponse::teacherId).containsExactly(3L);
    }

    @Test
    @UnitTestCase(id = "UTC475", method = "getCandidateTeachers", type = UnitTestCase.Type.BOUNDARY,
            precondition = "Có 3 giảng viên, không ai khớp từ khóa",
            input = "scope = null; assignedOnly = false; keyword = \"khongtontai\"",
            returns = "Danh sách rỗng")
    void UTC475_getCandidateTeachers_keywordNoMatch_returnEmptyList() {
        givenThreeCandidateTeachers();

        List<TeacherCandidateResponse> result =
                councilService.getCandidateTeachers(SEMESTER_ID, MAJOR_ID, null, false, "khongtontai");

        assertThat(result).isEmpty();
    }

    @Test
    @UnitTestCase(id = "UTC476", method = "getCandidateTeachers", type = UnitTestCase.Type.NORMAL,
            precondition = "GV4 có đơn vị công tác \"Khoa Công nghệ thông tin\" (khác tên trường) nhưng email @tlu.edu.vn, thuộc ngành HTTT; không ai trong hội đồng",
            input = "scope = null; assignedOnly = false; keyword = null",
            returns = "GV4 được xếp scope OUT_MAJOR (nhận diện trong trường qua email @tlu.edu.vn)")
    void UTC476_getCandidateTeachers_tluEmailOtherOrganization_classifiedAsInternal() {
        givenSemesterAndMajor();
        Teacher gv4 = teacher(4L, "Phạm Văn", "Dũng", "Khoa Công nghệ thông tin", "dung@tlu.edu.vn", otherMajor, true);
        given(memberRepository.findAllByCouncilSemesterId(1L)).willReturn(List.of());
        given(accountQueryService.findAllTeachersWithDetails()).willReturn(List.of(gv4));

        List<TeacherCandidateResponse> result =
                councilService.getCandidateTeachers(SEMESTER_ID, MAJOR_ID, null, false, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).scope()).isEqualTo("OUT_MAJOR");
    }

    @Test
    @UnitTestCase(id = "UTC477", method = "getCandidateTeachers", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Trưởng ngành không phụ trách ngành KTPM (requireAllows ném MAJOR_NOT_IN_SCOPE)",
            input = "semesterId = \"1\"; majorId = \"KTPM\"; scope = null; assignedOnly = false; keyword = null",
            exception = "AppException: MAJOR_NOT_IN_SCOPE (\"Bạn không có quyền thao tác trên ngành này\")")
    void UTC477_getCandidateTeachers_majorNotInScope_throwAppException() {
        givenSemesterAndMajor();
        doThrow(new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE)).when(majorScopeResolver).requireAllows(major);

        assertThatThrownBy(() -> councilService.getCandidateTeachers(SEMESTER_ID, MAJOR_ID, null, false, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
        verify(accountQueryService, never()).findAllTeachersWithDetails();
    }

    // ===== assignCouncilMembers =====

    @Test
    @UnitTestCase(id = "UTC478", method = "assignCouncilMembers", type = UnitTestCase.Type.NORMAL,
            precondition = "Hội đồng DRAFT chưa có thành viên; 5 giảng viên id 1..5 tồn tại, tài khoản đang hoạt động",
            input = "councilPublicId = <uuid hội đồng>; request = {members: [1-CHAIRPERSON, 2-SECRETARY, 3-COUNCIL_MEMBER, 4-COUNCIL_MEMBER, 5-COUNCIL_MEMBER]}",
            returns = "DefenseCouncilResponse: memberCount = 5, status = PUBLISHED; council.publishedAt được gán; gọi memberRepository.save 5 lần")
    void UTC478_assignCouncilMembers_fullFiveMembers_publishCouncil() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());
        for (long i = 1; i <= 5; i++) {
            given(accountQueryService.findTeacherById(i)).willReturn(Optional.of(tluTeacher(i)));
        }
        givenMemberSaveReturnsArgument();
        givenCouncilSaveReturnsArgument();
        given(assignmentRepository.countByCouncilId(1L)).willReturn(0);

        DefenseCouncilResponse result = councilService.assignCouncilMembers(c.getPublicId(),
                fullMembersRequest(1L, 2L, 3L, 4L, 5L));

        assertThat(result.memberCount()).isEqualTo(5);
        assertThat(result.status()).isEqualTo(CouncilStatus.PUBLISHED);
        assertThat(c.getPublishedAt()).isNotNull();
        verify(memberRepository, times(5)).save(any(DefenseCouncilMember.class));
        verify(memberRepository, never()).deleteAll(any());
        verify(accountRoleService, never()).activateAccount(anyLong());
    }

    @Test
    @UnitTestCase(id = "UTC479", method = "assignCouncilMembers", type = UnitTestCase.Type.BOUNDARY,
            precondition = "Hội đồng DRAFT chưa có thành viên; giảng viên id 1 tồn tại",
            input = "councilPublicId = <uuid hội đồng>; request = {members: [1-CHAIRPERSON]} (chỉ 1 thành viên)",
            returns = "DefenseCouncilResponse: memberCount = 1, status = DRAFT (chưa đủ 5 người nên chưa công bố)")
    void UTC479_assignCouncilMembers_oneMember_keepDraft() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());
        given(accountQueryService.findTeacherById(1L)).willReturn(Optional.of(tluTeacher(1L)));
        givenMemberSaveReturnsArgument();
        givenCouncilSaveReturnsArgument();
        given(assignmentRepository.countByCouncilId(1L)).willReturn(0);

        DefenseCouncilResponse result = councilService.assignCouncilMembers(c.getPublicId(),
                new AssignCouncilMembersRequest(List.of(new MemberSlotDto(1L, CouncilMemberRole.CHAIRPERSON))));

        assertThat(result.memberCount()).isEqualTo(1);
        assertThat(result.status()).isEqualTo(CouncilStatus.DRAFT);
        assertThat(c.getPublishedAt()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC480", method = "assignCouncilMembers", type = UnitTestCase.Type.NORMAL,
            precondition = "Hội đồng DRAFT chưa có thành viên; giảng viên id 7 (ngoài trường) có tài khoản status = false (accountId = 1007)",
            input = "councilPublicId = <uuid hội đồng>; request = {members: [7-COUNCIL_MEMBER]}",
            returns = "Gọi accountRoleService.activateAccount(1007) 1 lần để kích hoạt tài khoản; lưu thành viên vai trò COUNCIL_MEMBER")
    void UTC480_assignCouncilMembers_inactiveTeacherAccount_activateAccount() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        Teacher external = teacher(7L, "Hoàng Văn", "Em", "Đại học Bách khoa Hà Nội", "em@gmail.com", null, false);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());
        given(accountQueryService.findTeacherById(7L)).willReturn(Optional.of(external));
        givenMemberSaveReturnsArgument();
        givenCouncilSaveReturnsArgument();
        given(assignmentRepository.countByCouncilId(1L)).willReturn(0);

        DefenseCouncilResponse result = councilService.assignCouncilMembers(c.getPublicId(),
                new AssignCouncilMembersRequest(List.of(new MemberSlotDto(7L, CouncilMemberRole.COUNCIL_MEMBER))));

        verify(accountRoleService).activateAccount(1007L);
        assertThat(result.members()).extracting(DefenseCouncilResponse.MemberDetailDto::role)
                .containsExactly(CouncilMemberRole.COUNCIL_MEMBER);
    }

    @Test
    @UnitTestCase(id = "UTC481", method = "assignCouncilMembers", type = UnitTestCase.Type.NORMAL,
            precondition = "Hội đồng DRAFT đã có GV1 là COUNCIL_MEMBER",
            input = "councilPublicId = <uuid hội đồng>; request = {members: [1-CHAIRPERSON]} (đổi vai trò GV1)",
            returns = "Thành viên GV1 giữ nguyên bản ghi, vai trò đổi thành CHAIRPERSON; không xóa, không tìm lại giảng viên")
    void UTC481_assignCouncilMembers_existingMemberRoleChanged_updateRole() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        DefenseCouncilMember existing = member(11L, c, tluTeacher(1L), CouncilMemberRole.COUNCIL_MEMBER);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(existing));
        givenMemberSaveReturnsArgument();
        givenCouncilSaveReturnsArgument();
        given(assignmentRepository.countByCouncilId(1L)).willReturn(0);

        DefenseCouncilResponse result = councilService.assignCouncilMembers(c.getPublicId(),
                new AssignCouncilMembersRequest(List.of(new MemberSlotDto(1L, CouncilMemberRole.CHAIRPERSON))));

        assertThat(existing.getRole()).isEqualTo(CouncilMemberRole.CHAIRPERSON);
        assertThat(result.members()).extracting(DefenseCouncilResponse.MemberDetailDto::role)
                .containsExactly(CouncilMemberRole.CHAIRPERSON);
        verify(memberRepository).save(existing);
        verify(memberRepository, never()).deleteAll(any());
        verify(accountQueryService, never()).findTeacherById(anyLong());
    }

    @Test
    @UnitTestCase(id = "UTC482", method = "assignCouncilMembers", type = UnitTestCase.Type.NORMAL,
            precondition = "Hội đồng PUBLISHED (publishedAt = 2026-05-01 08:00) có 5 thành viên GV1..GV5; GV5 chưa làm GVPB, chưa có phiếu chấm COUNCIL; GV6 tồn tại",
            input = "councilPublicId = <uuid hội đồng>; request = {members: [1-CHAIRPERSON, 2-SECRETARY, 3-COUNCIL_MEMBER, 4-COUNCIL_MEMBER, 6-COUNCIL_MEMBER]} (thay GV5 bằng GV6)",
            returns = "Xóa thành viên GV5 (deleteAll + flush), thêm GV6; hội đồng giữ PUBLISHED, publishedAt không đổi")
    void UTC482_assignCouncilMembers_publishedReplaceMember_replaceAndKeepPublished() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.PUBLISHED);
        LocalDateTime publishedAt = LocalDateTime.of(2026, 5, 1, 8, 0);
        c.setPublishedAt(publishedAt);
        DefenseCouncilMember m1 = member(11L, c, tluTeacher(1L), CouncilMemberRole.CHAIRPERSON);
        DefenseCouncilMember m2 = member(12L, c, tluTeacher(2L), CouncilMemberRole.SECRETARY);
        DefenseCouncilMember m3 = member(13L, c, tluTeacher(3L), CouncilMemberRole.COUNCIL_MEMBER);
        DefenseCouncilMember m4 = member(14L, c, tluTeacher(4L), CouncilMemberRole.COUNCIL_MEMBER);
        DefenseCouncilMember m5 = member(15L, c, tluTeacher(5L), CouncilMemberRole.COUNCIL_MEMBER);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(m1, m2, m3, m4, m5));
        given(examinerAssignmentRepository.existsByCouncilMemberId(15L)).willReturn(false);
        given(memberRepository.existsCouncilSheetByTeacherInCouncil(1L, 5L)).willReturn(false);
        given(accountQueryService.findTeacherById(6L)).willReturn(Optional.of(tluTeacher(6L)));
        givenMemberSaveReturnsArgument();
        givenCouncilSaveReturnsArgument();
        given(assignmentRepository.countByCouncilId(1L)).willReturn(3);

        DefenseCouncilResponse result = councilService.assignCouncilMembers(c.getPublicId(),
                fullMembersRequest(1L, 2L, 3L, 4L, 6L));

        verify(memberRepository).deleteAll(List.of(m5));
        verify(memberRepository).flush();
        assertThat(result.members()).extracting(DefenseCouncilResponse.MemberDetailDto::teacherId)
                .containsExactly(1L, 2L, 3L, 4L, 6L);
        assertThat(result.status()).isEqualTo(CouncilStatus.PUBLISHED);
        assertThat(c.getPublishedAt()).isEqualTo(publishedAt);
    }

    @Test
    @UnitTestCase(id = "UTC483", method = "assignCouncilMembers", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng DRAFT tồn tại",
            input = "request = {members: [1-CHAIRPERSON, 2-CHAIRPERSON]} (2 Chủ tịch)",
            exception = "AppException: COUNCIL_CHAIRPERSON_LIMIT_EXCEEDED (\"Hội đồng chỉ được có tối đa 1 Chủ tịch\")")
    void UTC483_assignCouncilMembers_twoChairpersons_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                new MemberSlotDto(1L, CouncilMemberRole.CHAIRPERSON),
                new MemberSlotDto(2L, CouncilMemberRole.CHAIRPERSON)));

        assertThatThrownBy(() -> councilService.assignCouncilMembers(c.getPublicId(), req))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_CHAIRPERSON_LIMIT_EXCEEDED);
        verify(memberRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC484", method = "assignCouncilMembers", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng DRAFT tồn tại",
            input = "request = {members: [1-SECRETARY, 2-SECRETARY]} (2 Thư ký)",
            exception = "AppException: COUNCIL_SECRETARY_LIMIT_EXCEEDED (\"Hội đồng chỉ được có tối đa 1 Thư ký\")")
    void UTC484_assignCouncilMembers_twoSecretaries_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                new MemberSlotDto(1L, CouncilMemberRole.SECRETARY),
                new MemberSlotDto(2L, CouncilMemberRole.SECRETARY)));

        assertThatThrownBy(() -> councilService.assignCouncilMembers(c.getPublicId(), req))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_SECRETARY_LIMIT_EXCEEDED);
        verify(memberRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC485", method = "assignCouncilMembers", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng DRAFT tồn tại",
            input = "request = {members: [1..4 đều COUNCIL_MEMBER]} (4 Ủy viên, vượt tối đa 3)",
            exception = "AppException: COUNCIL_MEMBER_LIMIT_EXCEEDED (\"Hội đồng chỉ được có tối đa 3 Ủy viên\")")
    void UTC485_assignCouncilMembers_fourCouncilMembers_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                new MemberSlotDto(1L, CouncilMemberRole.COUNCIL_MEMBER),
                new MemberSlotDto(2L, CouncilMemberRole.COUNCIL_MEMBER),
                new MemberSlotDto(3L, CouncilMemberRole.COUNCIL_MEMBER),
                new MemberSlotDto(4L, CouncilMemberRole.COUNCIL_MEMBER)));

        assertThatThrownBy(() -> councilService.assignCouncilMembers(c.getPublicId(), req))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_MEMBER_LIMIT_EXCEEDED);
        verify(memberRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC486", method = "assignCouncilMembers", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng DRAFT tồn tại",
            input = "request = {members: [1-CHAIRPERSON, 1-SECRETARY]} (1 giảng viên giữ 2 vai trò)",
            exception = "AppException: COUNCIL_DUPLICATE_TEACHER (\"Một giảng viên không thể giữ nhiều vai trò trong cùng một Hội đồng\")")
    void UTC486_assignCouncilMembers_duplicateTeacher_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                new MemberSlotDto(1L, CouncilMemberRole.CHAIRPERSON),
                new MemberSlotDto(1L, CouncilMemberRole.SECRETARY)));

        assertThatThrownBy(() -> councilService.assignCouncilMembers(c.getPublicId(), req))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_DUPLICATE_TEACHER);
        verify(memberRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC487", method = "assignCouncilMembers", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng đã PUBLISHED",
            input = "request = {members: [1-CHAIRPERSON, 2-SECRETARY, 3-COUNCIL_MEMBER, 4-COUNCIL_MEMBER]} (chỉ 4 người)",
            exception = "AppException: COUNCIL_PUBLISHED_REQUIRES_FULL_MEMBERS (\"Hội đồng đã công bố chỉ được thay thế thành viên, phải giữ đủ 1 Chủ tịch, 1 Thư ký và 3 Ủy viên\")")
    void UTC487_assignCouncilMembers_publishedNotFull_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.PUBLISHED);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                new MemberSlotDto(1L, CouncilMemberRole.CHAIRPERSON),
                new MemberSlotDto(2L, CouncilMemberRole.SECRETARY),
                new MemberSlotDto(3L, CouncilMemberRole.COUNCIL_MEMBER),
                new MemberSlotDto(4L, CouncilMemberRole.COUNCIL_MEMBER)));

        assertThatThrownBy(() -> councilService.assignCouncilMembers(c.getPublicId(), req))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_PUBLISHED_REQUIRES_FULL_MEMBERS);
        verify(memberRepository, never()).save(any());
        verify(memberRepository, never()).deleteAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC488", method = "assignCouncilMembers", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng PUBLISHED có GV1..GV5; GV5 (member id 15) đã được phân công làm GVPB (examinerAssignmentRepository.existsByCouncilMemberId trả về true)",
            input = "request = {members: [1-CHAIRPERSON, 2-SECRETARY, 3, 4, 6-COUNCIL_MEMBER]} (thay GV5 bằng GV6)",
            exception = "AppException: COUNCIL_MEMBER_CANNOT_BE_REPLACED (\"Không thể thay thành viên đã được phân công phản biện hoặc đã có phiếu chấm Hội đồng\")")
    void UTC488_assignCouncilMembers_removeExaminerMember_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.PUBLISHED);
        DefenseCouncilMember m5 = member(15L, c, tluTeacher(5L), CouncilMemberRole.COUNCIL_MEMBER);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(
                member(11L, c, tluTeacher(1L), CouncilMemberRole.CHAIRPERSON),
                member(12L, c, tluTeacher(2L), CouncilMemberRole.SECRETARY),
                member(13L, c, tluTeacher(3L), CouncilMemberRole.COUNCIL_MEMBER),
                member(14L, c, tluTeacher(4L), CouncilMemberRole.COUNCIL_MEMBER),
                m5));
        given(examinerAssignmentRepository.existsByCouncilMemberId(15L)).willReturn(true);

        assertThatThrownBy(() -> councilService.assignCouncilMembers(c.getPublicId(), fullMembersRequest(1L, 2L, 3L, 4L, 6L)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_MEMBER_CANNOT_BE_REPLACED);
        verify(memberRepository, never()).deleteAll(any());
        verify(memberRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC489", method = "assignCouncilMembers", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng PUBLISHED có GV1..GV5; GV5 chưa làm GVPB nhưng đã có phiếu chấm COUNCIL (existsCouncilSheetByTeacherInCouncil trả về true)",
            input = "request = {members: [1-CHAIRPERSON, 2-SECRETARY, 3, 4, 6-COUNCIL_MEMBER]} (thay GV5 bằng GV6)",
            exception = "AppException: COUNCIL_MEMBER_CANNOT_BE_REPLACED (\"Không thể thay thành viên đã được phân công phản biện hoặc đã có phiếu chấm Hội đồng\")")
    void UTC489_assignCouncilMembers_removeMemberWithCouncilSheet_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.PUBLISHED);
        DefenseCouncilMember m5 = member(15L, c, tluTeacher(5L), CouncilMemberRole.COUNCIL_MEMBER);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(
                member(11L, c, tluTeacher(1L), CouncilMemberRole.CHAIRPERSON),
                member(12L, c, tluTeacher(2L), CouncilMemberRole.SECRETARY),
                member(13L, c, tluTeacher(3L), CouncilMemberRole.COUNCIL_MEMBER),
                member(14L, c, tluTeacher(4L), CouncilMemberRole.COUNCIL_MEMBER),
                m5));
        given(examinerAssignmentRepository.existsByCouncilMemberId(15L)).willReturn(false);
        given(memberRepository.existsCouncilSheetByTeacherInCouncil(1L, 5L)).willReturn(true);

        assertThatThrownBy(() -> councilService.assignCouncilMembers(c.getPublicId(), fullMembersRequest(1L, 2L, 3L, 4L, 6L)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_MEMBER_CANNOT_BE_REPLACED);
        verify(memberRepository, never()).deleteAll(any());
        verify(memberRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC490", method = "assignCouncilMembers", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng DRAFT chưa có thành viên; accountQueryService.findTeacherById(99) trả về rỗng",
            input = "request = {members: [99-CHAIRPERSON]}",
            exception = "AppException: TEACHER_NOT_FOUND (\"Không tìm thấy thông tin giảng viên\")")
    void UTC490_assignCouncilMembers_teacherNotFound_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());
        given(accountQueryService.findTeacherById(99L)).willReturn(Optional.empty());
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(
                List.of(new MemberSlotDto(99L, CouncilMemberRole.CHAIRPERSON)));

        assertThatThrownBy(() -> councilService.assignCouncilMembers(c.getPublicId(), req))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
        verify(memberRepository, never()).save(any());
        verify(councilRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC491", method = "assignCouncilMembers", type = UnitTestCase.Type.ABNORMAL,
            precondition = "councilRepository.findByPublicId trả về rỗng",
            input = "councilPublicId = <uuid không tồn tại>; request = {members: [1-CHAIRPERSON]}",
            exception = "AppException: COUNCIL_NOT_FOUND (\"Không tìm thấy Hội đồng bảo vệ\")")
    void UTC491_assignCouncilMembers_councilNotFound_throwAppException() {
        UUID id = UUID.randomUUID();
        given(councilRepository.findByPublicId(id)).willReturn(Optional.empty());
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(
                List.of(new MemberSlotDto(1L, CouncilMemberRole.CHAIRPERSON)));

        assertThatThrownBy(() -> councilService.assignCouncilMembers(id, req))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_NOT_FOUND);
        verify(memberRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC492", method = "assignCouncilMembers", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng đã COMPLETED",
            input = "request = {members: [1-CHAIRPERSON, 2-SECRETARY, 3, 4, 5-COUNCIL_MEMBER]}",
            exception = "AppException: COUNCIL_CANNOT_BE_MODIFIED (\"Không thể thay đổi thành viên của Hội đồng đã kết thúc hoặc đã hủy\")")
    void UTC492_assignCouncilMembers_councilCompleted_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.COMPLETED);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));

        assertThatThrownBy(() -> councilService.assignCouncilMembers(c.getPublicId(), fullMembersRequest(1L, 2L, 3L, 4L, 5L)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_CANNOT_BE_MODIFIED);
        verify(memberRepository, never()).save(any());
    }

    // ===== getEligibleStudents =====

    @Test
    @UnitTestCase(id = "UTC493", method = "getEligibleStudents", type = UnitTestCase.Type.NORMAL,
            precondition = "Có 2 đề tài đủ điều kiện: đề tài 1 đã gán vào HĐ KTPM202501, đề tài 2 chưa gán",
            input = "semesterId = \"1\"; majorId = \"KTPM\"; assigned = false; pageable = {page: 0, size: 10}",
            returns = "Page 2 phần tử: phần tử 1 isAssigned = true, councilCode = KTPM202501; phần tử 2 isAssigned = false, councilCode = null")
    void UTC493_getEligibleStudents_twoTopics_returnPageWithAssignmentInfo() {
        givenSemesterAndMajor();
        Pageable pageable = PageRequest.of(0, 10);
        ThesisTopic t1 = eligibleTopic(1L);
        ThesisTopic t2 = eligibleTopic(2L);
        given(thesisTopicService.getEligibleTopicsForDefense(1L, 10L, false, pageable))
                .willReturn(new PageImpl<>(List.of(t1, t2), pageable, 2));
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.PUBLISHED);
        DefenseAssignment a1 = DefenseAssignment.builder().id(1L).council(c).thesisTopic(t1).build();
        given(assignmentRepository.findByThesisTopicId(1L)).willReturn(Optional.of(a1));
        given(assignmentRepository.findByThesisTopicId(2L)).willReturn(Optional.empty());

        Page<EligibleStudentTopicResponse> result =
                councilService.getEligibleStudents(SEMESTER_ID, MAJOR_ID, false, pageable);

        assertThat(result.getTotalElements()).isEqualTo(2);
        EligibleStudentTopicResponse r1 = result.getContent().get(0);
        EligibleStudentTopicResponse r2 = result.getContent().get(1);
        assertThat(r1.isAssigned()).isTrue();
        assertThat(r1.councilCode()).isEqualTo("KTPM202501");
        assertThat(r1.assignmentPublicId()).isEqualTo(a1.getPublicId());
        assertThat(r1.studentCode()).isEqualTo("SV1");
        assertThat(r2.isAssigned()).isFalse();
        assertThat(r2.councilCode()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC494", method = "getEligibleStudents", type = UnitTestCase.Type.BOUNDARY,
            precondition = "Không có đề tài nào đủ điều kiện",
            input = "semesterId = \"1\"; majorId = \"KTPM\"; assigned = true; pageable = {page: 0, size: 10}",
            returns = "Page rỗng; không truy vấn phân công hội đồng")
    void UTC494_getEligibleStudents_noTopic_returnEmptyPage() {
        givenSemesterAndMajor();
        Pageable pageable = PageRequest.of(0, 10);
        given(thesisTopicService.getEligibleTopicsForDefense(1L, 10L, true, pageable))
                .willReturn(new PageImpl<>(List.of(), pageable, 0));

        Page<EligibleStudentTopicResponse> result =
                councilService.getEligibleStudents(SEMESTER_ID, MAJOR_ID, true, pageable);

        assertThat(result.getContent()).isEmpty();
        verify(assignmentRepository, never()).findByThesisTopicId(anyLong());
    }

    @Test
    @UnitTestCase(id = "UTC495", method = "getEligibleStudents", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Trưởng ngành không phụ trách ngành KTPM (requireAllows ném MAJOR_NOT_IN_SCOPE)",
            input = "semesterId = \"1\"; majorId = \"KTPM\"; assigned = false; pageable = {page: 0, size: 10}",
            exception = "AppException: MAJOR_NOT_IN_SCOPE (\"Bạn không có quyền thao tác trên ngành này\")")
    void UTC495_getEligibleStudents_majorNotInScope_throwAppException() {
        givenSemesterAndMajor();
        doThrow(new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE)).when(majorScopeResolver).requireAllows(major);

        assertThatThrownBy(() -> councilService.getEligibleStudents(SEMESTER_ID, MAJOR_ID, false, PageRequest.of(0, 10)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
        verify(thesisTopicService, never()).getEligibleTopicsForDefense(anyLong(), anyLong(), any(Boolean.class), any());
    }

    // ===== assignStudentsToCouncil =====

    @Test
    @UnitTestCase(id = "UTC496", method = "assignStudentsToCouncil", type = UnitTestCase.Type.NORMAL,
            precondition = "Hội đồng DRAFT, phòng \"P301\"; 2 đề tài cùng ngành KTPM, cùng học kỳ, STAGE_4_REPORT_APPROVED, IN_PROGRESS, chưa gán hội đồng",
            input = "councilPublicId = <uuid hội đồng>; request = {thesisTopicPublicIds: [<uuid đề tài 1>, <uuid đề tài 2>]}",
            returns = "Lưu 2 DefenseAssignment: defenseStatus = ASSIGNED_TO_COUNCIL, room = \"P301\", assignedBy = tài khoản đang đăng nhập; response studentCount = 2")
    void UTC496_assignStudentsToCouncil_validTopics_saveAssignments() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        c.setLocation("P301");
        ThesisTopic t1 = eligibleTopic(1L);
        ThesisTopic t2 = eligibleTopic(2L);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(thesisTopicService.getTopicByPublicId(t1.getPublicId())).willReturn(Optional.of(t1));
        given(thesisTopicService.getTopicByPublicId(t2.getPublicId())).willReturn(Optional.of(t2));
        given(assignmentRepository.existsByThesisTopicId(anyLong())).willReturn(false);
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());
        given(assignmentRepository.countByCouncilId(1L)).willReturn(2);

        DefenseCouncilResponse result = councilService.assignStudentsToCouncil(c.getPublicId(),
                new AssignStudentsRequest(List.of(t1.getPublicId(), t2.getPublicId())));

        ArgumentCaptor<DefenseAssignment> captor = ArgumentCaptor.forClass(DefenseAssignment.class);
        verify(assignmentRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(DefenseAssignment::getThesisTopic).containsExactly(t1, t2);
        assertThat(captor.getAllValues()).allSatisfy(a -> {
            assertThat(a.getDefenseStatus()).isEqualTo(DefenseStatus.ASSIGNED_TO_COUNCIL);
            assertThat(a.getRoom()).isEqualTo("P301");
            assertThat(a.getAssignedBy()).isSameAs(headOfMajor);
            assertThat(a.getCouncil()).isSameAs(c);
            assertThat(a.getAssignedAt()).isNotNull();
        });
        assertThat(result.studentCount()).isEqualTo(2);
    }

    @Test
    @UnitTestCase(id = "UTC497", method = "assignStudentsToCouncil", type = UnitTestCase.Type.NORMAL,
            precondition = "Hội đồng đã PUBLISHED; 1 đề tài hợp lệ chưa gán",
            input = "councilPublicId = <uuid hội đồng>; request = {thesisTopicPublicIds: [<uuid đề tài 1>]}",
            returns = "Lưu 1 DefenseAssignment vào hội đồng (hội đồng đã công bố vẫn nhận sinh viên)")
    void UTC497_assignStudentsToCouncil_publishedCouncil_saveAssignment() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.PUBLISHED);
        ThesisTopic t1 = eligibleTopic(1L);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(thesisTopicService.getTopicByPublicId(t1.getPublicId())).willReturn(Optional.of(t1));
        given(assignmentRepository.existsByThesisTopicId(1L)).willReturn(false);
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());
        given(assignmentRepository.countByCouncilId(1L)).willReturn(1);

        DefenseCouncilResponse result = councilService.assignStudentsToCouncil(c.getPublicId(),
                new AssignStudentsRequest(List.of(t1.getPublicId())));

        verify(assignmentRepository, times(1)).save(any(DefenseAssignment.class));
        assertThat(result.studentCount()).isEqualTo(1);
    }

    @Test
    @UnitTestCase(id = "UTC498", method = "assignStudentsToCouncil", type = UnitTestCase.Type.ABNORMAL,
            precondition = "councilRepository.findByPublicId trả về rỗng",
            input = "councilPublicId = <uuid không tồn tại>; request = {thesisTopicPublicIds: [<uuid đề tài>]}",
            exception = "AppException: COUNCIL_NOT_FOUND (\"Không tìm thấy Hội đồng bảo vệ\")")
    void UTC498_assignStudentsToCouncil_councilNotFound_throwAppException() {
        UUID id = UUID.randomUUID();
        given(councilRepository.findByPublicId(id)).willReturn(Optional.empty());

        assertThatThrownBy(() -> councilService.assignStudentsToCouncil(id, new AssignStudentsRequest(List.of(UUID.randomUUID()))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_NOT_FOUND);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC499", method = "assignStudentsToCouncil", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng đã COMPLETED",
            input = "councilPublicId = <uuid hội đồng>; request = {thesisTopicPublicIds: [<uuid đề tài>]}",
            exception = "AppException: COUNCIL_NOT_ACCEPTING_STUDENTS (\"Chỉ được gán sinh viên vào Hội đồng ở trạng thái Bản nháp hoặc Đã công bố\")")
    void UTC499_assignStudentsToCouncil_councilCompleted_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.COMPLETED);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));

        assertThatThrownBy(() -> councilService.assignStudentsToCouncil(c.getPublicId(),
                new AssignStudentsRequest(List.of(UUID.randomUUID()))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_NOT_ACCEPTING_STUDENTS);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC500", method = "assignStudentsToCouncil", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng DRAFT; thesisTopicService.getTopicByPublicId trả về rỗng",
            input = "councilPublicId = <uuid hội đồng>; request = {thesisTopicPublicIds: [<uuid không tồn tại>]}",
            exception = "AppException: THESIS_TOPIC_NOT_FOUND (\"Không tìm thấy đề tài đồ án\")")
    void UTC500_assignStudentsToCouncil_topicNotFound_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        UUID topicId = UUID.randomUUID();
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(thesisTopicService.getTopicByPublicId(topicId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> councilService.assignStudentsToCouncil(c.getPublicId(), new AssignStudentsRequest(List.of(topicId))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.THESIS_TOPIC_NOT_FOUND);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC501", method = "assignStudentsToCouncil", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng ngành KTPM; đề tài của sinh viên ngành HTTT",
            input = "councilPublicId = <uuid hội đồng>; request = {thesisTopicPublicIds: [<uuid đề tài khác ngành>]}",
            exception = "AppException: TOPIC_MAJOR_SEMESTER_MISMATCH (\"Đề tài không thuộc ngành hoặc học kỳ của Hội đồng\")")
    void UTC501_assignStudentsToCouncil_topicOtherMajor_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        ThesisTopic t = eligibleTopic(1L);
        t.getStudent().setMajor(otherMajor);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(thesisTopicService.getTopicByPublicId(t.getPublicId())).willReturn(Optional.of(t));

        assertThatThrownBy(() -> councilService.assignStudentsToCouncil(c.getPublicId(), new AssignStudentsRequest(List.of(t.getPublicId()))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_MAJOR_SEMESTER_MISMATCH);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC502", method = "assignStudentsToCouncil", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng thuộc học kỳ id 1; đề tài thuộc học kỳ id 2",
            input = "councilPublicId = <uuid hội đồng>; request = {thesisTopicPublicIds: [<uuid đề tài khác học kỳ>]}",
            exception = "AppException: TOPIC_MAJOR_SEMESTER_MISMATCH (\"Đề tài không thuộc ngành hoặc học kỳ của Hội đồng\")")
    void UTC502_assignStudentsToCouncil_topicOtherSemester_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        ThesisTopic t = eligibleTopic(1L);
        t.setSemester(Semester.builder().id(2L).academicYear("2026-2027").build());
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(thesisTopicService.getTopicByPublicId(t.getPublicId())).willReturn(Optional.of(t));

        assertThatThrownBy(() -> councilService.assignStudentsToCouncil(c.getPublicId(), new AssignStudentsRequest(List.of(t.getPublicId()))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_MAJOR_SEMESTER_MISMATCH);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC503", method = "assignStudentsToCouncil", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Đề tài mới ở STAGE_3_OUTLINE_APPROVED (chưa duyệt báo cáo)",
            input = "councilPublicId = <uuid hội đồng>; request = {thesisTopicPublicIds: [<uuid đề tài>]}",
            exception = "AppException: TOPIC_NOT_ELIGIBLE_FOR_DEFENSE (\"Đề tài sinh viên chưa đạt điều kiện báo cáo để ra bảo vệ\")")
    void UTC503_assignStudentsToCouncil_topicNotReportApproved_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        ThesisTopic t = eligibleTopic(1L);
        t.setCurrentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(thesisTopicService.getTopicByPublicId(t.getPublicId())).willReturn(Optional.of(t));

        assertThatThrownBy(() -> councilService.assignStudentsToCouncil(c.getPublicId(), new AssignStudentsRequest(List.of(t.getPublicId()))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_NOT_ELIGIBLE_FOR_DEFENSE);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC504", method = "assignStudentsToCouncil", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Đề tài STAGE_4_REPORT_APPROVED nhưng status = DISQUALIFIED (sinh viên bị đình chỉ)",
            input = "councilPublicId = <uuid hội đồng>; request = {thesisTopicPublicIds: [<uuid đề tài>]}",
            exception = "AppException: TOPIC_STUDENT_SUSPENDED (\"Sinh viên đang bị đình chỉ trong học kỳ này\")")
    void UTC504_assignStudentsToCouncil_topicDisqualified_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        ThesisTopic t = eligibleTopic(1L);
        t.setStatus(TopicStatus.DISQUALIFIED);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(thesisTopicService.getTopicByPublicId(t.getPublicId())).willReturn(Optional.of(t));

        assertThatThrownBy(() -> councilService.assignStudentsToCouncil(c.getPublicId(), new AssignStudentsRequest(List.of(t.getPublicId()))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_STUDENT_SUSPENDED);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC505", method = "assignStudentsToCouncil", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Đề tài hợp lệ nhưng đã được gán vào một hội đồng (assignmentRepository.existsByThesisTopicId trả về true)",
            input = "councilPublicId = <uuid hội đồng>; request = {thesisTopicPublicIds: [<uuid đề tài>]}",
            exception = "AppException: TOPIC_ALREADY_ASSIGNED_TO_COUNCIL (\"Đề tài đã được gán vào một Hội đồng khác\")")
    void UTC505_assignStudentsToCouncil_topicAlreadyAssigned_throwAppException() {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.DRAFT);
        ThesisTopic t = eligibleTopic(1L);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(authenticationService.getAccountInfo()).willReturn(headOfMajor);
        given(thesisTopicService.getTopicByPublicId(t.getPublicId())).willReturn(Optional.of(t));
        given(assignmentRepository.existsByThesisTopicId(1L)).willReturn(true);

        assertThatThrownBy(() -> councilService.assignStudentsToCouncil(c.getPublicId(), new AssignStudentsRequest(List.of(t.getPublicId()))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_ALREADY_ASSIGNED_TO_COUNCIL);
        verify(assignmentRepository, never()).save(any());
    }

    // ===== removeStudentAssignment =====

    private DefenseAssignment assignment(DefenseStatus status) {
        DefenseCouncil c = council(1L, "KTPM202501", CouncilStatus.PUBLISHED);
        return DefenseAssignment.builder()
                .id(50L)
                .council(c)
                .thesisTopic(eligibleTopic(1L))
                .defenseStatus(status)
                .build();
    }

    @Test
    @UnitTestCase(id = "UTC506", method = "removeStudentAssignment", type = UnitTestCase.Type.NORMAL,
            precondition = "Phân công ở trạng thái ASSIGNED_TO_COUNCIL, chưa phân GVPB, chưa có phiếu chấm EXAMINER",
            input = "councilPublicId = <uuid hội đồng>; assignmentPublicId = <uuid phân công>",
            returns = "void; gọi assignmentRepository.delete 1 lần với phân công đó")
    void UTC506_removeStudentAssignment_assignedOnly_deleteAssignment() {
        DefenseAssignment a = assignment(DefenseStatus.ASSIGNED_TO_COUNCIL);
        UUID councilId = a.getCouncil().getPublicId();
        given(assignmentRepository.findByPublicIdAndCouncilPublicId(a.getPublicId(), councilId)).willReturn(Optional.of(a));
        given(examinerAssignmentRepository.existsByDefenseAssignmentId(50L)).willReturn(false);
        given(assignmentRepository.existsExaminerSheetByTopicId(1L)).willReturn(false);

        councilService.removeStudentAssignment(councilId, a.getPublicId());

        verify(assignmentRepository).delete(a);
    }

    @Test
    @UnitTestCase(id = "UTC507", method = "removeStudentAssignment", type = UnitTestCase.Type.ABNORMAL,
            precondition = "assignmentRepository.findByPublicIdAndCouncilPublicId trả về rỗng",
            input = "councilPublicId = <uuid hội đồng>; assignmentPublicId = <uuid không tồn tại>",
            exception = "AppException: DEFENSE_ASSIGNMENT_NOT_FOUND (\"Không tìm thấy phân công sinh viên trong Hội đồng\")")
    void UTC507_removeStudentAssignment_notFound_throwAppException() {
        UUID councilId = UUID.randomUUID();
        UUID assignmentId = UUID.randomUUID();
        given(assignmentRepository.findByPublicIdAndCouncilPublicId(assignmentId, councilId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> councilService.removeStudentAssignment(councilId, assignmentId))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);
        verify(assignmentRepository, never()).delete(any());
    }

    @Test
    @UnitTestCase(id = "UTC508", method = "removeStudentAssignment", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Phân công đã ở trạng thái SCHEDULED (đã xếp ca bảo vệ)",
            input = "councilPublicId = <uuid hội đồng>; assignmentPublicId = <uuid phân công>",
            exception = "AppException: DEFENSE_ASSIGNMENT_CANNOT_REMOVE (\"Chỉ có thể gỡ sinh viên khi chưa phát sinh chấm điểm phản biện hoặc xếp ca bảo vệ\")")
    void UTC508_removeStudentAssignment_scheduled_throwAppException() {
        DefenseAssignment a = assignment(DefenseStatus.SCHEDULED);
        UUID councilId = a.getCouncil().getPublicId();
        given(assignmentRepository.findByPublicIdAndCouncilPublicId(a.getPublicId(), councilId)).willReturn(Optional.of(a));

        assertThatThrownBy(() -> councilService.removeStudentAssignment(councilId, a.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE);
        verify(assignmentRepository, never()).delete(any());
    }

    @Test
    @UnitTestCase(id = "UTC509", method = "removeStudentAssignment", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Phân công ASSIGNED_TO_COUNCIL nhưng đã được phân công GVPB (examinerAssignmentRepository.existsByDefenseAssignmentId trả về true)",
            input = "councilPublicId = <uuid hội đồng>; assignmentPublicId = <uuid phân công>",
            exception = "AppException: DEFENSE_ASSIGNMENT_CANNOT_REMOVE (\"Chỉ có thể gỡ sinh viên khi chưa phát sinh chấm điểm phản biện hoặc xếp ca bảo vệ\")")
    void UTC509_removeStudentAssignment_hasExaminer_throwAppException() {
        DefenseAssignment a = assignment(DefenseStatus.ASSIGNED_TO_COUNCIL);
        UUID councilId = a.getCouncil().getPublicId();
        given(assignmentRepository.findByPublicIdAndCouncilPublicId(a.getPublicId(), councilId)).willReturn(Optional.of(a));
        given(examinerAssignmentRepository.existsByDefenseAssignmentId(50L)).willReturn(true);

        assertThatThrownBy(() -> councilService.removeStudentAssignment(councilId, a.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE);
        verify(assignmentRepository, never()).delete(any());
    }

    @Test
    @UnitTestCase(id = "UTC510", method = "removeStudentAssignment", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Phân công ASSIGNED_TO_COUNCIL, chưa phân GVPB nhưng đã có phiếu chấm EXAMINER (existsExaminerSheetByTopicId trả về true)",
            input = "councilPublicId = <uuid hội đồng>; assignmentPublicId = <uuid phân công>",
            exception = "AppException: DEFENSE_ASSIGNMENT_CANNOT_REMOVE (\"Chỉ có thể gỡ sinh viên khi chưa phát sinh chấm điểm phản biện hoặc xếp ca bảo vệ\")")
    void UTC510_removeStudentAssignment_hasExaminerSheet_throwAppException() {
        DefenseAssignment a = assignment(DefenseStatus.ASSIGNED_TO_COUNCIL);
        UUID councilId = a.getCouncil().getPublicId();
        given(assignmentRepository.findByPublicIdAndCouncilPublicId(a.getPublicId(), councilId)).willReturn(Optional.of(a));
        given(examinerAssignmentRepository.existsByDefenseAssignmentId(50L)).willReturn(false);
        given(assignmentRepository.existsExaminerSheetByTopicId(1L)).willReturn(true);

        assertThatThrownBy(() -> councilService.removeStudentAssignment(councilId, a.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE);
        verify(assignmentRepository, never()).delete(any());
    }

    @Test
    @UnitTestCase(id = "UTC511", method = "removeStudentAssignment", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Hội đồng thuộc ngành Trưởng ngành không phụ trách (requireAllows ném MAJOR_NOT_IN_SCOPE)",
            input = "councilPublicId = <uuid hội đồng>; assignmentPublicId = <uuid phân công>",
            exception = "AppException: MAJOR_NOT_IN_SCOPE (\"Bạn không có quyền thao tác trên ngành này\")")
    void UTC511_removeStudentAssignment_majorNotInScope_throwAppException() {
        DefenseAssignment a = assignment(DefenseStatus.ASSIGNED_TO_COUNCIL);
        UUID councilId = a.getCouncil().getPublicId();
        given(assignmentRepository.findByPublicIdAndCouncilPublicId(a.getPublicId(), councilId)).willReturn(Optional.of(a));
        doThrow(new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE)).when(majorScopeResolver).requireAllows(major);

        assertThatThrownBy(() -> councilService.removeStudentAssignment(councilId, a.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
        verify(assignmentRepository, never()).delete(any());
    }
}
