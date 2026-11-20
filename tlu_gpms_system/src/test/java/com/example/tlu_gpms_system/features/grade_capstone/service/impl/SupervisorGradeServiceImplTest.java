package com.example.tlu_gpms_system.features.grade_capstone.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.service.DefenseEvaluationService;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.grade_capstone.dto.request.EvaluationDetailRequest;
import com.example.tlu_gpms_system.features.grade_capstone.dto.request.EvaluationSheetRequest;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.AdvisorGradeTopicListResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.AdvisorGradeTopicResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.EvaluationSheetResponse;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationDetail;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.enums.GradingReadonlyReason;
import com.example.tlu_gpms_system.features.grade_capstone.enums.SheetDisplayStatus;
import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationDetailRepository;
import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationSheetRepository;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.ThesisScoreService;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.EvaluationSheetCommandService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationTemplateService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class SupervisorGradeServiceImplTest {

    @Mock
    private EvaluationSheetRepository evaluationSheetRepository;
    @Mock
    private EvaluationDetailRepository evaluationDetailRepository;
    @Mock
    private ThesisScoreService thesisScoreService;
    @Mock
    private EvaluationSheetCommandService evaluationSheetCommandService;
    @Mock
    private ThesisTopicService thesisTopicService;
    @Mock
    private SemesterService semesterService;
    @Mock
    private DeadlineCheckService deadlineCheckService;
    @Mock
    private EvaluationTemplateService evaluationTemplateService;
    @Mock
    private AuthenticationService authenticationService;
    @Mock
    private AccountQueryService accountQueryService;
    @Mock
    private DefenseEvaluationService defenseEvaluationService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private SupervisorGradeServiceImpl supervisorGradeService;

    @Captor
    private ArgumentCaptor<List<EvaluationDetail>> detailListCaptor;
    @Captor
    private ArgumentCaptor<Collection<Long>> idCollectionCaptor;

    private static final Long SEMESTER_ID = 7L;
    private static final Long TEMPLATE_ID = 100L;
    private static final Long TOPIC_ID = 50L;
    private static final Long SHEET_ID = 200L;
    private static final Long MAJOR_ID = 3L;
    private static final Long OTHER_MAJOR_ID = 4L;

    // ===== Dữ liệu dùng chung (JUnit tạo instance mới cho mỗi test nên dữ liệu không dùng lẫn) =====

    // Ngành của sinh viên: mốc TO_CHUC_HOI_DONG_BAO_VE lấy theo ngành này
    private final Major major = Major.builder().id(MAJOR_ID).build();

    private final Account teacherAccount = Account.builder().id(10L).firstName("Nguyễn Văn").lastName("An").build();
    private final Teacher teacher = Teacher.builder().id(1L).teacherCode("GV001")
            .organization("Trường Đại học Thủy lợi").account(teacherAccount).build();
    private final Teacher otherTeacher = Teacher.builder().id(2L).teacherCode("GV002").build();

    private final EvaluationTemplate template = EvaluationTemplate.builder()
            .id(TEMPLATE_ID).name("Rubric hướng dẫn 2026").type(EvaluationType.ADVISOR).build();
    private final Semester semester = Semester.builder().id(SEMESTER_ID).name("Học kỳ 1 2026-2027")
            .advisorTemplate(template).build();

    private final EvaluationCriteriaGroup group = EvaluationCriteriaGroup.builder()
            .id(1L).template(template).displayOrder(1).name("Quá trình thực hiện").build();
    private final EvaluationCriteria c1 = criteria(11L, 1, "Thái độ làm việc", "20");
    private final EvaluationCriteria c2 = criteria(12L, 2, "Nội dung báo cáo", "30");
    private final EvaluationCriteria c3 = criteria(13L, 3, "Kết quả sản phẩm", "50");
    private final List<EvaluationCriteria> criteriaList = List.of(c1, c2, c3);

    private final Account studentAccount = Account.builder().id(20L).firstName("Trần Thị").lastName("Bình").build();
    private final ThesisTopic topic = topic(TOPIC_ID, "Hệ thống quản lý đồ án", "2251001",
            studentAccount, TopicStatus.IN_PROGRESS, ThesisStage.STAGE_4_REPORT_APPROVED);

    private final LocalDateTime now = LocalDateTime.now();
    private final SemesterDeadline openDeadline = SemesterDeadline.builder()
            .id(1L).semester(semester).startDate(now.minusDays(1)).endDate(now.plusDays(1)).build();
    // Mốc hội đồng đã kết thúc (endDate trước thời điểm hiện tại) -> khóa chấm
    private final SemesterDeadline expiredDeadline = SemesterDeadline.builder()
            .id(2L).semester(semester).startDate(now.minusDays(10)).endDate(now.minusDays(1)).build();

    // ===== Hàm dựng dữ liệu test =====

    private EvaluationCriteria criteria(Long id, int order, String name, String weight) {
        return EvaluationCriteria.builder().id(id).criteriaGroup(group).displayOrder(order)
                .name(name).weight(new BigDecimal(weight)).build();
    }

    private ThesisTopic topic(Long id, String name, String studentCode, Account account,
                              TopicStatus status, ThesisStage stage) {
        Student student = Student.builder().id(id + 1000).studentCode(studentCode)
                .className("64HTTT1").major(major).account(account).build();
        return ThesisTopic.builder().id(id).name(name).student(student).lecturer(teacher)
                .semester(semester).status(status).currentStage(stage).build();
    }

    private EvaluationSheet sheet(Long id, ThesisTopic sheetTopic, EvaluationSheetStatus status) {
        return EvaluationSheet.builder().id(id).thesisTopic(sheetTopic).evaluator(teacher).template(template)
                .type(EvaluationType.ADVISOR).status(status).createdAt(now.minusHours(2)).build();
    }

    private EvaluationDetail detail(EvaluationSheet sheet, EvaluationCriteria criteria, String score) {
        return EvaluationDetail.builder().id(criteria.getId() + 500).evaluationSheet(sheet)
                .criteria(criteria).score(new BigDecimal(score)).build();
    }

    private static EvaluationDetailRequest score(EvaluationCriteria criteria, String value) {
        return EvaluationDetailRequest.builder().criteriaId(criteria.getPublicId())
                .score(value != null ? new BigDecimal(value) : null).build();
    }

    private static EvaluationSheetRequest request(String comment, EvaluationDetailRequest... details) {
        return EvaluationSheetRequest.builder().generalComment(comment)
                .details(new ArrayList<>(Arrays.asList(details))).build();
    }

    private void givenCurrentTeacher() {
        when(authenticationService.getAccountInfo()).thenReturn(teacherAccount);
        when(accountQueryService.findTeacherByAccountId(10L)).thenReturn(Optional.of(teacher));
    }

    // Phiếu nằm trong DB, đề tài của phiếu nạp lại được qua ThesisTopicService
    // Phiếu ADVISOR của đề tài dùng để tính Điểm Hướng dẫn (đề tài chỉ có GVHD chính)
    private void givenAdvisorSheets(EvaluationSheet... sheets) {
        when(evaluationSheetRepository.findByThesisTopicIdInAndType(List.of(TOPIC_ID), EvaluationType.ADVISOR))
                .thenReturn(List.of(sheets));
    }

    private void givenLockedSheet(EvaluationSheet sheet) {
        when(evaluationSheetRepository.findByPublicIdForUpdate(sheet.getPublicId())).thenReturn(Optional.of(sheet));
        when(thesisTopicService.getTopicByPublicId(sheet.getThesisTopic().getPublicId()))
                .thenReturn(Optional.of(sheet.getThesisTopic()));
    }

    private static Object[] countRow(Long sheetId, Long count) {
        return new Object[]{sheetId, count};
    }

    // ===== getTopics =====

    @Test
    @UnitTestCase(id = "UTC574", method = "getTopics", type = Type.NORMAL,
            precondition = "Học kỳ hiện tại có rubric hướng dẫn (3 tiêu chí); mốc TO_CHUC_HOI_DONG_BAO_VE của ngành chưa kết thúc; "
                    + "GV là GVHD chính của 3 đề tài: A (SV 2251003, chưa có phiếu), B (SV 2251002, phiếu DRAFT đã chấm 2 tiêu chí), "
                    + "C (SV 2251001, phiếu SUBMITTED tổng 8.35000); GV là đồng hướng dẫn của đề tài D (SV 2251000, chưa có phiếu của GV)",
            input = "semesterPublicId = null",
            returns = "items theo thứ tự B (DRAFT, gradedCount 2), D (NOT_STARTED, đồng hướng dẫn cũng được chấm), A (NOT_STARTED, canGrade true), "
                    + "C (SUBMITTED, advisorScore 8.4, canGrade true vì còn được nộp lại); summary {notStarted: 2, draft: 1, submitted: 1}; "
                    + "totalCriteria = 3; lockAt = endDate mốc hội đồng")
    void UTC574_getTopics_currentSemester_returnSortedItemsAndSummary() {
        givenCurrentTeacher();
        ThesisTopic topicA = topic(51L, "Đề tài A", "2251003", null, TopicStatus.IN_PROGRESS, ThesisStage.STAGE_4_REPORT_APPROVED);
        ThesisTopic topicB = topic(52L, "Đề tài B", "2251002", null, TopicStatus.IN_PROGRESS, ThesisStage.STAGE_4_REPORT_APPROVED);
        ThesisTopic topicC = topic(53L, "Đề tài C", "2251001", null, TopicStatus.IN_PROGRESS, ThesisStage.STAGE_4_REPORT_APPROVED);
        ThesisTopic topicD = topic(54L, "Đề tài D", "2251000", null, TopicStatus.IN_PROGRESS, ThesisStage.STAGE_4_REPORT_APPROVED);
        topicD.setLecturer(otherTeacher);
        topicD.setCoLecturer(teacher);
        EvaluationSheet sheetB = sheet(202L, topicB, EvaluationSheetStatus.DRAFT);
        EvaluationSheet sheetC = sheet(203L, topicC, EvaluationSheetStatus.SUBMITTED);
        sheetC.setTotalScore(new BigDecimal("8.35000"));
        List<Object[]> counts = new ArrayList<>();
        counts.add(countRow(202L, 2L));
        counts.add(countRow(203L, 3L));

        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.of(semester));
        when(thesisTopicService.getTopicsForSupervisorInSemester(1L, semester.getPublicId()))
                .thenReturn(List.of(topicA, topicB, topicC, topicD));
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));
        when(evaluationSheetRepository.findByThesisTopicIdInAndType(anyList(), any())).thenReturn(List.of(sheetB, sheetC));
        when(evaluationDetailRepository.countBySheetIds(anyList())).thenReturn(counts);
        when(evaluationTemplateService.countCriteriaByTemplateIds(Set.of(TEMPLATE_ID))).thenReturn(Map.of(TEMPLATE_ID, 3));

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(null);

        assertThat(response.getSemesterId()).isEqualTo(semester.getPublicId());
        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getTopicName)
                .containsExactly("Đề tài B", "Đề tài D", "Đề tài A", "Đề tài C");
        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getLockAt)
                .containsOnly(openDeadline.getEndDate());
        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getSheetStatus)
                .containsExactly(SheetDisplayStatus.DRAFT, SheetDisplayStatus.NOT_STARTED,
                        SheetDisplayStatus.NOT_STARTED, SheetDisplayStatus.SUBMITTED);
        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getGradedCount).containsExactly(2, 0, 0, 3);
        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getTotalCriteria).containsExactly(3, 3, 3, 3);

        AdvisorGradeTopicResponse itemA = response.getItems().get(2);
        assertThat(itemA.getCanGrade()).isTrue();
        assertThat(itemA.getReadonlyReason()).isNull();
        assertThat(itemA.getSheetPublicId()).isNull();
        AdvisorGradeTopicResponse itemC = response.getItems().get(3);
        assertThat(itemC.getAdvisorScore()).isEqualByComparingTo("8.4");
        assertThat(itemC.getCanGrade()).isTrue();
        assertThat(itemC.getReadonlyReason()).isNull();
        assertThat(response.getItems().get(0).getAdvisorScore()).isNull();

        assertThat(response.getSummary().getNotStarted()).isEqualTo(2);
        assertThat(response.getSummary().getDraft()).isEqualTo(1);
        assertThat(response.getSummary().getSubmitted()).isEqualTo(1);

        verify(evaluationSheetRepository).findByThesisTopicIdInAndType(idCollectionCaptor.capture(), any());
        assertThat(idCollectionCaptor.getValue()).containsExactly(51L, 52L, 53L, 54L);
    }

    @Test
    @UnitTestCase(id = "UTC575", method = "getTopics", type = Type.ABNORMAL,
            precondition = "semesterService.findCurrentSemesterEntity trả về rỗng (không có học kỳ đang diễn ra)",
            input = "semesterPublicId = null",
            exception = "AppException: SEMESTER_REQUIRED (\"Vui lòng chọn học kỳ\")")
    void UTC575_getTopics_noCurrentSemester_throwAppException() {
        givenCurrentTeacher();
        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> supervisorGradeService.getTopics(null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_REQUIRED);
        verify(thesisTopicService, never()).getTopicsForSupervisorInSemester(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC576", method = "getTopics", type = Type.ABNORMAL,
            precondition = "accountQueryService.findTeacherByAccountId trả về rỗng (tài khoản không gắn hồ sơ giảng viên)",
            input = "semesterPublicId = null",
            exception = "AppException: FORBIDDEN (\"Bạn không có quyền truy cập (access denied)\")")
    void UTC576_getTopics_accountNotTeacher_throwAppException() {
        when(authenticationService.getAccountInfo()).thenReturn(teacherAccount);
        when(accountQueryService.findTeacherByAccountId(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> supervisorGradeService.getTopics(null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(semesterService, never()).findCurrentSemesterEntity();
    }

    @Test
    @UnitTestCase(id = "UTC577", method = "getTopics", type = Type.BOUNDARY,
            precondition = "semesterService.getSemesterEntity trả về học kỳ; GV không hướng dẫn đề tài nào trong học kỳ; "
                    + "học kỳ chưa có mốc TO_CHUC_HOI_DONG_BAO_VE",
            input = "semesterPublicId = <publicId học kỳ>",
            returns = "items = []; summary {notStarted: 0, draft: 0, submitted: 0}; "
                    + "không truy vấn phiếu chấm, không truy vấn mốc hội đồng")
    void UTC577_getTopics_noTopic_returnEmptyList() {
        givenCurrentTeacher();
        when(semesterService.getSemesterEntity(semester.getPublicId())).thenReturn(semester);
        when(thesisTopicService.getTopicsForSupervisorInSemester(1L, semester.getPublicId())).thenReturn(List.of());

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(semester.getPublicId());

        assertThat(response.getItems()).isEmpty();
        verify(deadlineCheckService, never()).getToChucHoiDongBaoVeDeadline(any(), any());
        assertThat(response.getSummary().getNotStarted()).isZero();
        assertThat(response.getSummary().getDraft()).isZero();
        assertThat(response.getSummary().getSubmitted()).isZero();
        verify(evaluationSheetRepository, never()).findByThesisTopicIdInAndType(any(), any());
        verify(evaluationTemplateService, never()).countCriteriaByTemplateIds(any());
    }

    @Test
    @UnitTestCase(id = "UTC578", method = "getTopics", type = Type.NORMAL,
            precondition = "Mốc hội đồng chưa kết thúc, học kỳ có rubric 3 tiêu chí, chưa đề tài nào có phiếu; "
                    + "X (SV 2251009, đã duyệt báo cáo), Y (SV 2251001, STAGE_3_OUTLINE_APPROVED), Z (SV 2251005, đã duyệt báo cáo)",
            input = "semesterPublicId = null",
            returns = "Thứ tự Z, X (chấm được, theo mã SV tăng dần), rồi Y (canGrade false, readonlyReason TOPIC_NOT_READY)")
    void UTC578_getTopics_notStartedTopics_sortGradableFirstThenByStudentCode() {
        givenCurrentTeacher();
        ThesisTopic topicX = topic(61L, "Đề tài X", "2251009", null, TopicStatus.IN_PROGRESS, ThesisStage.STAGE_4_REPORT_APPROVED);
        ThesisTopic topicY = topic(62L, "Đề tài Y", "2251001", null, TopicStatus.IN_PROGRESS, ThesisStage.STAGE_3_OUTLINE_APPROVED);
        ThesisTopic topicZ = topic(63L, "Đề tài Z", "2251005", null, TopicStatus.IN_PROGRESS, ThesisStage.STAGE_4_REPORT_APPROVED);

        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.of(semester));
        when(thesisTopicService.getTopicsForSupervisorInSemester(1L, semester.getPublicId()))
                .thenReturn(List.of(topicX, topicY, topicZ));
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));
        when(evaluationSheetRepository.findByThesisTopicIdInAndType(anyList(), any())).thenReturn(List.of());
        when(evaluationTemplateService.countCriteriaByTemplateIds(Set.of(TEMPLATE_ID))).thenReturn(Map.of(TEMPLATE_ID, 3));

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(null);

        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getTopicName)
                .containsExactly("Đề tài Z", "Đề tài X", "Đề tài Y");
        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getCanGrade)
                .containsExactly(true, true, false);
        assertThat(response.getItems().get(2).getReadonlyReason()).isEqualTo(GradingReadonlyReason.TOPIC_NOT_READY);
        assertThat(response.getSummary().getNotStarted()).isEqualTo(3);
        verify(evaluationDetailRepository, never()).countBySheetIds(any());
    }

    @Test
    @UnitTestCase(id = "UTC579", method = "getTopics", type = Type.ABNORMAL,
            precondition = "Học kỳ hiện tại chưa gán rubric hướng dẫn; 1 đề tài đủ điều kiện, chưa có phiếu; mốc hội đồng chưa kết thúc",
            input = "semesterPublicId = null",
            returns = "item: totalCriteria = null, canGrade = false, readonlyReason = TEMPLATE_NOT_ASSIGNED; "
                    + "không gọi countCriteriaByTemplateIds")
    void UTC579_getTopics_semesterWithoutTemplate_returnTemplateNotAssigned() {
        givenCurrentTeacher();
        semester.setAdvisorTemplate(null);

        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.of(semester));
        when(thesisTopicService.getTopicsForSupervisorInSemester(1L, semester.getPublicId())).thenReturn(List.of(topic));
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));
        when(evaluationSheetRepository.findByThesisTopicIdInAndType(anyList(), any())).thenReturn(List.of());

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(null);

        assertThat(response.getItems()).hasSize(1);
        AdvisorGradeTopicResponse item = response.getItems().get(0);
        assertThat(item.getTotalCriteria()).isNull();
        assertThat(item.getCanGrade()).isFalse();
        assertThat(item.getReadonlyReason()).isEqualTo(GradingReadonlyReason.TEMPLATE_NOT_ASSIGNED);
        verify(evaluationTemplateService, never()).countCriteriaByTemplateIds(any());
    }

    // ===== openSheet =====

    @Test
    @UnitTestCase(id = "UTC580", method = "openSheet", type = Type.NORMAL,
            precondition = "GV là GVHD chính; đề tài IN_PROGRESS + STAGE_4_REPORT_APPROVED; chưa có phiếu ADVISOR; "
                    + "mốc TO_CHUC_HOI_DONG_BAO_VE của ngành chưa kết thúc; học kỳ có rubric hướng dẫn 3 tiêu chí",
            input = "topicPublicId = <publicId đề tài>",
            returns = "Gọi createSheet(topic, teacher, template, ADVISOR) 1 lần; trả phiếu status DRAFT, canEdit = true, "
                    + "readonlyReason = null, gradedCount = 0, totalCriteria = 3, deadline.locked = false")
    void UTC580_openSheet_noSheet_createDraftSheet() {
        givenCurrentTeacher();
        EvaluationSheet created = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        when(thesisTopicService.getTopicByPublicId(topic.getPublicId())).thenReturn(Optional.of(topic));
        when(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(TOPIC_ID, EvaluationType.ADVISOR, teacher.getId())).thenReturn(Optional.empty());
        when(evaluationSheetCommandService.createSheet(topic, teacher, template, EvaluationType.ADVISOR)).thenReturn(SHEET_ID);
        when(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorIdForUpdate(TOPIC_ID, EvaluationType.ADVISOR, teacher.getId()))
                .thenReturn(Optional.of(created));
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of());
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));

        EvaluationSheetResponse response = supervisorGradeService.openSheet(topic.getPublicId());

        verify(evaluationSheetCommandService).createSheet(topic, teacher, template, EvaluationType.ADVISOR);
        assertThat(response.getSheetPublicId()).isEqualTo(created.getPublicId());
        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(response.getCanEdit()).isTrue();
        assertThat(response.getReadonlyReason()).isNull();
        assertThat(response.getGradedCount()).isZero();
        assertThat(response.getTotalCriteria()).isEqualTo(3);
        assertThat(response.getDeadline().getLocked()).isFalse();
        assertThat(response.getDeadline().getEndDate()).isEqualTo(openDeadline.getEndDate());
        assertThat(response.getTotalScore()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC581", method = "openSheet", type = Type.NORMAL,
            precondition = "Đề tài đã có phiếu ADVISOR DRAFT do chính GV chấm, đã chấm 1 tiêu chí",
            input = "topicPublicId = <publicId đề tài>",
            returns = "Trả phiếu đang có (gradedCount = 1); không tạo phiếu mới")
    void UTC581_openSheet_sheetExists_returnExistingSheet() {
        givenCurrentTeacher();
        EvaluationSheet existing = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        when(thesisTopicService.getTopicByPublicId(topic.getPublicId())).thenReturn(Optional.of(topic));
        when(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(TOPIC_ID, EvaluationType.ADVISOR, teacher.getId()))
                .thenReturn(Optional.of(existing));
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of(detail(existing, c1, "8.0")));
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));

        EvaluationSheetResponse response = supervisorGradeService.openSheet(topic.getPublicId());

        assertThat(response.getSheetPublicId()).isEqualTo(existing.getPublicId());
        assertThat(response.getGradedCount()).isEqualTo(1);
        verify(evaluationSheetCommandService, never()).createSheet(any(), any(), any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC582", method = "openSheet", type = Type.ABNORMAL,
            precondition = "thesisTopicService.getTopicByPublicId trả về rỗng",
            input = "topicPublicId = <uuid không tồn tại>",
            exception = "AppException: THESIS_TOPIC_NOT_FOUND (\"Không tìm thấy đề tài đồ án\")")
    void UTC582_openSheet_topicNotFound_throwAppException() {
        givenCurrentTeacher();
        UUID unknown = UUID.randomUUID();
        when(thesisTopicService.getTopicByPublicId(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> supervisorGradeService.openSheet(unknown))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.THESIS_TOPIC_NOT_FOUND);
        verify(evaluationSheetCommandService, never()).createSheet(any(), any(), any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC583", method = "openSheet", type = Type.NORMAL,
            precondition = "GVHD chính của đề tài là giảng viên khác, GV hiện tại là đồng hướng dẫn và đã có phiếu ADVISOR DRAFT của riêng mình",
            input = "topicPublicId = <publicId đề tài>",
            returns = "GV đồng hướng dẫn được mở phiếu của chính mình (tìm phiếu theo đề tài + người chấm); không tạo phiếu mới")
    void UTC583_openSheet_coLecturer_returnOwnSheet() {
        givenCurrentTeacher();
        topic.setLecturer(otherTeacher);
        topic.setCoLecturer(teacher);
        EvaluationSheet existing = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        when(thesisTopicService.getTopicByPublicId(topic.getPublicId())).thenReturn(Optional.of(topic));
        when(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(TOPIC_ID, EvaluationType.ADVISOR, teacher.getId()))
                .thenReturn(Optional.of(existing));
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of());
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));

        EvaluationSheetResponse response = supervisorGradeService.openSheet(topic.getPublicId());

        assertThat(response.getSheetPublicId()).isEqualTo(existing.getPublicId());
        verify(evaluationSheetCommandService, never()).createSheet(any(), any(), any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC584", method = "openSheet", type = Type.ABNORMAL,
            precondition = "Đề tài IN_PROGRESS + STAGE_3_OUTLINE_APPROVED (chưa duyệt báo cáo), chưa có phiếu",
            input = "topicPublicId = <publicId đề tài>",
            exception = "AppException: GRADING_TOPIC_NOT_ELIGIBLE (\"Đề tài chưa được duyệt báo cáo hoặc không còn trong "
                    + "quá trình thực hiện, không thể chấm điểm\")")
    void UTC584_openSheet_reportNotApproved_throwAppException() {
        givenCurrentTeacher();
        topic.setCurrentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        when(thesisTopicService.getTopicByPublicId(topic.getPublicId())).thenReturn(Optional.of(topic));
        when(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(TOPIC_ID, EvaluationType.ADVISOR, teacher.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> supervisorGradeService.openSheet(topic.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.GRADING_TOPIC_NOT_ELIGIBLE);
        verify(evaluationSheetCommandService, never()).createSheet(any(), any(), any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC585", method = "openSheet", type = Type.ABNORMAL,
            precondition = "Đề tài đủ điều kiện, chưa có phiếu; mốc TO_CHUC_HOI_DONG_BAO_VE của ngành đã qua endDate",
            input = "topicPublicId = <publicId đề tài>",
            exception = "AppException: ADVISOR_GRADING_LOCKED (\"Đã qua thời gian tổ chức hội đồng bảo vệ, "
                    + "không thể chấm hoặc sửa điểm hướng dẫn\")")
    void UTC585_openSheet_councilDeadlinePassed_throwAppException() {
        givenCurrentTeacher();
        when(thesisTopicService.getTopicByPublicId(topic.getPublicId())).thenReturn(Optional.of(topic));
        when(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(TOPIC_ID, EvaluationType.ADVISOR, teacher.getId())).thenReturn(Optional.empty());
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(expiredDeadline));

        assertThatThrownBy(() -> supervisorGradeService.openSheet(topic.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ADVISOR_GRADING_LOCKED);
        verify(evaluationSheetCommandService, never()).createSheet(any(), any(), any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC586", method = "openSheet", type = Type.ABNORMAL,
            precondition = "Đề tài đủ điều kiện, chưa khóa chấm, chưa có phiếu; học kỳ chưa gán rubric hướng dẫn",
            input = "topicPublicId = <publicId đề tài>",
            exception = "AppException: SEMESTER_ADVISOR_TEMPLATE_NOT_ASSIGNED (\"Học kỳ chưa có rubric áp dụng cho phiếu hướng dẫn\")")
    void UTC586_openSheet_noAdvisorTemplate_throwAppException() {
        givenCurrentTeacher();
        semester.setAdvisorTemplate(null);
        when(thesisTopicService.getTopicByPublicId(topic.getPublicId())).thenReturn(Optional.of(topic));
        when(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(TOPIC_ID, EvaluationType.ADVISOR, teacher.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> supervisorGradeService.openSheet(topic.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_ADVISOR_TEMPLATE_NOT_ASSIGNED);
        verify(evaluationSheetCommandService, never()).createSheet(any(), any(), any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC587", method = "openSheet", type = Type.BOUNDARY,
            precondition = "Chưa có phiếu lúc kiểm tra; createSheet ném DataIntegrityViolationException "
                    + "(request khác vừa tạo phiếu trước); findByThesisTopicIdAndTypeAndEvaluatorIdForUpdate trả phiếu đã được tạo",
            input = "topicPublicId = <publicId đề tài>",
            returns = "Không ném lỗi; trả phiếu do request kia tạo (status DRAFT, canEdit = true)")
    void UTC587_openSheet_concurrentCreate_returnSheetCreatedByOtherRequest() {
        givenCurrentTeacher();
        EvaluationSheet createdByOther = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        when(thesisTopicService.getTopicByPublicId(topic.getPublicId())).thenReturn(Optional.of(topic));
        when(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(TOPIC_ID, EvaluationType.ADVISOR, teacher.getId())).thenReturn(Optional.empty());
        when(evaluationSheetCommandService.createSheet(topic, teacher, template, EvaluationType.ADVISOR))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry"));
        when(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorIdForUpdate(TOPIC_ID, EvaluationType.ADVISOR, teacher.getId()))
                .thenReturn(Optional.of(createdByOther));
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of());
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));

        EvaluationSheetResponse response = supervisorGradeService.openSheet(topic.getPublicId());

        assertThat(response.getSheetPublicId()).isEqualTo(createdByOther.getPublicId());
        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(response.getCanEdit()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC588", method = "openSheet", type = Type.ABNORMAL,
            precondition = "GV là GVHD chính nhưng phiếu ADVISOR đang có ghi người chấm là giảng viên khác",
            input = "topicPublicId = <publicId đề tài>",
            exception = "AppException: FORBIDDEN (\"Bạn không có quyền truy cập (access denied)\")")
    void UTC588_openSheet_sheetOfOtherEvaluator_throwAppException() {
        givenCurrentTeacher();
        EvaluationSheet existing = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        existing.setEvaluator(otherTeacher);
        when(thesisTopicService.getTopicByPublicId(topic.getPublicId())).thenReturn(Optional.of(topic));
        when(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(TOPIC_ID, EvaluationType.ADVISOR, teacher.getId()))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> supervisorGradeService.openSheet(topic.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(evaluationDetailRepository, never()).findBySheetId(any());
    }

    // ===== getSheet =====

    @Test
    @UnitTestCase(id = "UTC589", method = "getSheet", type = Type.NORMAL,
            precondition = "Phiếu ADVISOR SUBMITTED của GV, tổng 8.35000, đã chấm đủ 3 tiêu chí (8.0 / 7.5 / 9.0); "
                    + "mốc TO_CHUC_HOI_DONG_BAO_VE của ngành chưa kết thúc",
            input = "sheetPublicId = <publicId phiếu>",
            returns = "status SUBMITTED, totalScore 8.35000, advisorScore 8.4, gradedCount 3, totalCriteria 3, "
                    + "canEdit = true, readonlyReason = null (còn được nộp lại); 1 nhóm tiêu chí trọng số 100")
    void UTC589_getSheet_submittedSheetBeforeLock_returnEditableDetail() {
        givenCurrentTeacher();
        EvaluationSheet submitted = sheet(SHEET_ID, topic, EvaluationSheetStatus.SUBMITTED);
        submitted.setTotalScore(new BigDecimal("8.35000"));
        submitted.setGeneralComment("Hoàn thành tốt");
        when(evaluationSheetRepository.findDetailByPublicId(submitted.getPublicId())).thenReturn(Optional.of(submitted));
        when(thesisTopicService.getTopicByPublicId(topic.getPublicId())).thenReturn(Optional.of(topic));
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of(
                detail(submitted, c1, "8.0"), detail(submitted, c2, "7.5"), detail(submitted, c3, "9.0")));
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));

        EvaluationSheetResponse response = supervisorGradeService.getSheet(submitted.getPublicId());

        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(response.getTotalScore()).isEqualByComparingTo("8.35");
        assertThat(response.getAdvisorScore()).isEqualByComparingTo("8.4");
        assertThat(response.getGradedCount()).isEqualTo(3);
        assertThat(response.getTotalCriteria()).isEqualTo(3);
        assertThat(response.getCanEdit()).isTrue();
        assertThat(response.getReadonlyReason()).isNull();
        assertThat(response.getGeneralComment()).isEqualTo("Hoàn thành tốt");
        assertThat(response.getGroups()).hasSize(1);
        assertThat(response.getGroups().get(0).getWeight().toString()).isEqualTo("100");
        assertThat(response.getGroups().get(0).getCriteria()).hasSize(3);
    }

    @Test
    @UnitTestCase(id = "UTC590", method = "getSheet", type = Type.ABNORMAL,
            precondition = "evaluationSheetRepository.findDetailByPublicId trả về rỗng",
            input = "sheetPublicId = <uuid không tồn tại>",
            exception = "AppException: EVALUATION_SHEET_NOT_FOUND (\"Không tìm thấy phiếu chấm\")")
    void UTC590_getSheet_sheetNotFound_throwAppException() {
        givenCurrentTeacher();
        UUID unknown = UUID.randomUUID();
        when(evaluationSheetRepository.findDetailByPublicId(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> supervisorGradeService.getSheet(unknown))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_SHEET_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC591", method = "getSheet", type = Type.ABNORMAL,
            precondition = "Phiếu tồn tại nhưng type = EXAMINER (không phải phiếu hướng dẫn)",
            input = "sheetPublicId = <publicId phiếu phản biện>",
            exception = "AppException: EVALUATION_SHEET_NOT_FOUND (\"Không tìm thấy phiếu chấm\")")
    void UTC591_getSheet_examinerSheet_throwAppException() {
        givenCurrentTeacher();
        EvaluationSheet examinerSheet = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        examinerSheet.setType(EvaluationType.EXAMINER);
        when(evaluationSheetRepository.findDetailByPublicId(examinerSheet.getPublicId())).thenReturn(Optional.of(examinerSheet));

        assertThatThrownBy(() -> supervisorGradeService.getSheet(examinerSheet.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_SHEET_NOT_FOUND);
        verify(thesisTopicService, never()).getTopicByPublicId(any());
    }

    @Test
    @UnitTestCase(id = "UTC592", method = "getSheet", type = Type.ABNORMAL,
            precondition = "Phiếu ADVISOR ghi người chấm là GV hiện tại, nhưng GVHD chính của đề tài đã là giảng viên khác",
            input = "sheetPublicId = <publicId phiếu>",
            exception = "AppException: FORBIDDEN (\"Bạn không có quyền truy cập (access denied)\")")
    void UTC592_getSheet_notMainSupervisor_throwAppException() {
        givenCurrentTeacher();
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        topic.setLecturer(otherTeacher);
        when(evaluationSheetRepository.findDetailByPublicId(draft.getPublicId())).thenReturn(Optional.of(draft));
        when(thesisTopicService.getTopicByPublicId(topic.getPublicId())).thenReturn(Optional.of(topic));

        assertThatThrownBy(() -> supervisorGradeService.getSheet(draft.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(evaluationDetailRepository, never()).findBySheetId(any());
    }

    // ===== saveDraft =====

    @Test
    @UnitTestCase(id = "UTC593", method = "saveDraft", type = Type.NORMAL,
            precondition = "Phiếu DRAFT của GV, đang có điểm c1 = 7.0, c2 = 6.0; đề tài đủ điều kiện; chưa khóa chấm",
            input = "request = {generalComment: \"  Bài làm tốt  \", details: [{c1: 8.0}, {c2: null}, {c3: 9.0}]}",
            returns = "void; c1 cập nhật tại chỗ thành 8.0; xóa điểm c2; thêm mới 1 điểm c3 = 9.0; "
                    + "generalComment = \"Bài làm tốt\"; updatedAt được gán; phiếu vẫn DRAFT")
    void UTC593_saveDraft_mixedScores_updateDeleteAndInsertDetails() {
        givenCurrentTeacher();
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        EvaluationDetail d1 = detail(draft, c1, "7.0");
        EvaluationDetail d2 = detail(draft, c2, "6.0");
        givenLockedSheet(draft);
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of(d1, d2));

        supervisorGradeService.saveDraft(draft.getPublicId(),
                request("  Bài làm tốt  ", score(c1, "8.0"), score(c2, null), score(c3, "9.0")));

        verify(deadlineCheckService).getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID);
        assertThat(d1.getScore()).isEqualByComparingTo("8.0");
        verify(evaluationDetailRepository).deleteAll(List.of(d2));
        verify(evaluationDetailRepository).saveAll(detailListCaptor.capture());
        List<EvaluationDetail> inserted = detailListCaptor.getValue();
        assertThat(inserted).hasSize(1);
        assertThat(inserted.get(0).getCriteria()).isSameAs(c3);
        assertThat(inserted.get(0).getScore()).isEqualByComparingTo("9.0");
        assertThat(inserted.get(0).getEvaluationSheet()).isSameAs(draft);
        assertThat(draft.getGeneralComment()).isEqualTo("Bài làm tốt");
        assertThat(draft.getUpdatedAt()).isNotNull();
        assertThat(draft.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(draft.getTotalScore()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC594", method = "saveDraft", type = Type.BOUNDARY,
            precondition = "Phiếu DRAFT đang có điểm c1 = 7.0; đề tài đủ điều kiện; chưa khóa chấm",
            input = "request = {generalComment: \"   \", details: []}",
            returns = "void; generalComment = null; xóa điểm c1; không thêm mới điểm nào")
    void UTC594_saveDraft_emptyDetailsAndBlankComment_clearSheet() {
        givenCurrentTeacher();
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        draft.setGeneralComment("Nhận xét cũ");
        EvaluationDetail d1 = detail(draft, c1, "7.0");
        givenLockedSheet(draft);
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of(d1));

        supervisorGradeService.saveDraft(draft.getPublicId(), request("   "));

        assertThat(draft.getGeneralComment()).isNull();
        verify(evaluationDetailRepository).deleteAll(List.of(d1));
        verify(evaluationDetailRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC595", method = "saveDraft", type = Type.ABNORMAL,
            precondition = "Phiếu ADVISOR của GV đã SUBMITTED; mốc hội đồng chưa kết thúc",
            input = "sheetPublicId = <publicId phiếu>; request = {details: [{c1: 8.0}]}",
            exception = "AppException: EVALUATION_SHEET_ALREADY_SUBMITTED (\"Phiếu đã nộp, không thể lưu nháp. "
                    + "Vui lòng nộp lại phiếu\")")
    void UTC595_saveDraft_sheetSubmitted_throwAppException() {
        givenCurrentTeacher();
        EvaluationSheet submitted = sheet(SHEET_ID, topic, EvaluationSheetStatus.SUBMITTED);
        givenLockedSheet(submitted);

        assertThatThrownBy(() -> supervisorGradeService.saveDraft(submitted.getPublicId(), request(null, score(c1, "8.0"))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_SHEET_ALREADY_SUBMITTED);
        verify(evaluationDetailRepository, never()).findBySheetId(any());
    }

    @Test
    @UnitTestCase(id = "UTC596", method = "saveDraft", type = Type.ABNORMAL,
            precondition = "Phiếu DRAFT của GV; đề tài đủ điều kiện; chưa khóa chấm",
            input = "request = {details: [{c1: 8.0}, {c1: 9.0}]} (gửi tiêu chí c1 hai lần)",
            exception = "AppException: EVALUATION_CRITERIA_DUPLICATED (\"Một tiêu chí bị gửi lên nhiều lần\")")
    void UTC596_saveDraft_duplicatedCriteria_throwAppException() {
        givenCurrentTeacher();
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        givenLockedSheet(draft);
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);

        assertThatThrownBy(() -> supervisorGradeService.saveDraft(draft.getPublicId(),
                request(null, score(c1, "8.0"), score(c1, "9.0"))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_CRITERIA_DUPLICATED);
        verify(evaluationDetailRepository, never()).findBySheetId(any());
    }

    @Test
    @UnitTestCase(id = "UTC597", method = "saveDraft", type = Type.ABNORMAL,
            precondition = "Phiếu DRAFT của GV; đề tài đủ điều kiện; chưa khóa chấm",
            input = "request = {details: [{c1: 8.0}, {<uuid tiêu chí không thuộc rubric>: 7.0}]}",
            exception = "AppException: EVALUATION_CRITERIA_NOT_IN_TEMPLATE (\"Tiêu chí không thuộc rubric của phiếu chấm\")")
    void UTC597_saveDraft_criteriaNotInTemplate_throwAppException() {
        givenCurrentTeacher();
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        givenLockedSheet(draft);
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        EvaluationDetailRequest foreign = EvaluationDetailRequest.builder()
                .criteriaId(UUID.randomUUID()).score(new BigDecimal("7.0")).build();

        assertThatThrownBy(() -> supervisorGradeService.saveDraft(draft.getPublicId(),
                request(null, score(c1, "8.0"), foreign)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_CRITERIA_NOT_IN_TEMPLATE);
        verify(evaluationDetailRepository, never()).findBySheetId(any());
    }

    @Test
    @UnitTestCase(id = "UTC598", method = "saveDraft", type = Type.ABNORMAL,
            precondition = "Phiếu DRAFT của GV; đề tài đã bị hủy (status CANCELLED)",
            input = "request = {details: [{c1: 8.0}]}",
            exception = "AppException: GRADING_TOPIC_NOT_ELIGIBLE (\"Đề tài chưa được duyệt báo cáo hoặc không còn trong "
                    + "quá trình thực hiện, không thể chấm điểm\")")
    void UTC598_saveDraft_topicCancelled_throwAppException() {
        givenCurrentTeacher();
        topic.setStatus(TopicStatus.CANCELLED);
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        givenLockedSheet(draft);

        assertThatThrownBy(() -> supervisorGradeService.saveDraft(draft.getPublicId(), request(null, score(c1, "8.0"))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.GRADING_TOPIC_NOT_ELIGIBLE);
        verify(deadlineCheckService, never()).getToChucHoiDongBaoVeDeadline(any(), any());
        verify(evaluationDetailRepository, never()).findBySheetId(any());
    }

    @Test
    @UnitTestCase(id = "UTC599", method = "saveDraft", type = Type.ABNORMAL,
            precondition = "Phiếu DRAFT của GV; đề tài đủ điều kiện; mốc TO_CHUC_HOI_DONG_BAO_VE của ngành đã qua endDate",
            input = "request = {details: [{c1: 8.0}]}",
            exception = "AppException: ADVISOR_GRADING_LOCKED (\"Đã qua thời gian tổ chức hội đồng bảo vệ, "
                    + "không thể chấm hoặc sửa điểm hướng dẫn\")")
    void UTC599_saveDraft_councilDeadlinePassed_throwAppException() {
        givenCurrentTeacher();
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        givenLockedSheet(draft);
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(expiredDeadline));

        assertThatThrownBy(() -> supervisorGradeService.saveDraft(draft.getPublicId(), request(null, score(c1, "8.0"))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ADVISOR_GRADING_LOCKED);
        verify(evaluationDetailRepository, never()).findBySheetId(any());
    }

    @Test
    @UnitTestCase(id = "UTC600", method = "saveDraft", type = Type.ABNORMAL,
            precondition = "evaluationSheetRepository.findByPublicIdForUpdate trả về rỗng",
            input = "sheetPublicId = <uuid không tồn tại>; request = {details: [{c1: 8.0}]}",
            exception = "AppException: EVALUATION_SHEET_NOT_FOUND (\"Không tìm thấy phiếu chấm\")")
    void UTC600_saveDraft_sheetNotFound_throwAppException() {
        givenCurrentTeacher();
        UUID unknown = UUID.randomUUID();
        when(evaluationSheetRepository.findByPublicIdForUpdate(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> supervisorGradeService.saveDraft(unknown, request(null, score(c1, "8.0"))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_SHEET_NOT_FOUND);
        verify(thesisTopicService, never()).getTopicByPublicId(any());
    }

    // ===== submit =====

    @Test
    @UnitTestCase(id = "UTC601", method = "submit", type = Type.NORMAL,
            precondition = "Phiếu DRAFT của GV chưa có điểm; đề tài đủ điều kiện; chưa khóa chấm",
            input = "request = {generalComment: \"Đạt yêu cầu\", details: [{c1(20%): 8.0}, {c2(30%): 7.5}, {c3(50%): 9.0}]}",
            returns = "Phiếu SUBMITTED, totalScore 8.35000, submittedAt được gán; gọi thesisScoreService.updateAdvisorScore(đề tài, 8.4); xét lại điểm bảo vệ (recalculateByTopicId); "
                    + "response canEdit = true, readonlyReason = null (còn được nộp lại), advisorScore 8.4",
            log = "Thông báo gửi SV: \"Giảng viên hướng dẫn đã chấm điểm hướng dẫn cho đồ án \\\"Hệ thống quản lý đồ án\\\" của bạn.\"")
    void UTC601_submit_fullScores_lockSheetAndSaveAdvisorScore() {
        givenCurrentTeacher();
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        givenLockedSheet(draft);
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of());
        when(evaluationDetailRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));

        givenAdvisorSheets(draft);
        EvaluationSheetResponse response = supervisorGradeService.submit(draft.getPublicId(),
                request("Đạt yêu cầu", score(c1, "8.0"), score(c2, "7.5"), score(c3, "9.0")));

        assertThat(draft.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(draft.getTotalScore()).isEqualByComparingTo("8.35");
        assertThat(draft.getSubmittedAt()).isNotNull();
        assertThat(draft.getGeneralComment()).isEqualTo("Đạt yêu cầu");

        verify(thesisScoreService).updateAdvisorScore(topic, new BigDecimal("8.4"));
        verify(defenseEvaluationService).recalculateByTopicId(topic.getId());

        verify(evaluationSheetCommandService).sendNotification(
                "Giảng viên hướng dẫn đã chấm điểm hướng dẫn cho đồ án \"Hệ thống quản lý đồ án\" của bạn.",
                studentAccount);

        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(response.getCanEdit()).isTrue();
        assertThat(response.getReadonlyReason()).isNull();
        assertThat(response.getGradedCount()).isEqualTo(3);
        assertThat(response.getAdvisorScore()).isEqualByComparingTo("8.4");
    }

    @Test
    @UnitTestCase(id = "UTC602", method = "submit", type = Type.NORMAL,
            precondition = "Phiếu DRAFT đủ điều kiện nộp",
            input = "request = {generalComment: \"Đạt yêu cầu\", details: [{c1: 8.0}, {c2: 7.5}, {c3: 9.0}]}",
            returns = "Khóa phiếu (findByPublicIdForUpdate) trước rồi mới gọi thesisScoreService.updateAdvisorScore 1 lần "
                    + "(thứ tự khóa phiếu trước, ThesisScore sau)")
    void UTC602_submit_validSheet_lockSheetBeforeUpdateThesisScore() {
        givenCurrentTeacher();
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        givenLockedSheet(draft);
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of());
        when(evaluationDetailRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));

        givenAdvisorSheets(draft);
        supervisorGradeService.submit(draft.getPublicId(),
                request("Đạt yêu cầu", score(c1, "8.0"), score(c2, "7.5"), score(c3, "9.0")));

        InOrder lockOrder = inOrder(evaluationSheetRepository, thesisScoreService);
        lockOrder.verify(evaluationSheetRepository).findByPublicIdForUpdate(draft.getPublicId());
        lockOrder.verify(thesisScoreService).updateAdvisorScore(topic, new BigDecimal("8.4"));
    }

    @Test
    @UnitTestCase(id = "UTC603", method = "submit", type = Type.ABNORMAL,
            precondition = "Phiếu DRAFT đủ điều kiện nộp; rubric có 3 tiêu chí",
            input = "request = {generalComment: \"Đạt yêu cầu\", details: [{c1: 8.0}, {c2: 7.5}]} (thiếu c3)",
            exception = "AppException: EVALUATION_SHEET_INCOMPLETE (\"Phải chấm đủ mọi tiêu chí trước khi nộp phiếu\")")
    void UTC603_submit_missingCriteria_throwAppException() {
        givenCurrentTeacher();
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        givenLockedSheet(draft);
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);

        assertThatThrownBy(() -> supervisorGradeService.submit(draft.getPublicId(),
                request("Đạt yêu cầu", score(c1, "8.0"), score(c2, "7.5"))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_SHEET_INCOMPLETE);
        assertThat(draft.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        verify(evaluationDetailRepository, never()).findBySheetId(any());
        verify(thesisScoreService, never()).updateAdvisorScore(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC604", method = "submit", type = Type.ABNORMAL,
            precondition = "Phiếu DRAFT đủ điều kiện nộp; rubric có 3 tiêu chí",
            input = "request = {generalComment: \"Đạt yêu cầu\", details: [{c1: 8.0}, {c2: 7.5}, {c3: null}]}",
            exception = "AppException: EVALUATION_SHEET_INCOMPLETE (\"Phải chấm đủ mọi tiêu chí trước khi nộp phiếu\")")
    void UTC604_submit_criteriaScoreNull_throwAppException() {
        givenCurrentTeacher();
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        givenLockedSheet(draft);
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);

        assertThatThrownBy(() -> supervisorGradeService.submit(draft.getPublicId(),
                request("Đạt yêu cầu", score(c1, "8.0"), score(c2, "7.5"), score(c3, null))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_SHEET_INCOMPLETE);
        verify(thesisScoreService, never()).updateAdvisorScore(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC605", method = "submit", type = Type.ABNORMAL,
            precondition = "Phiếu DRAFT đủ điều kiện nộp; chấm đủ 3 tiêu chí",
            input = "request = {generalComment: \"   \", details: [{c1: 8.0}, {c2: 7.5}, {c3: 9.0}]}",
            exception = "AppException: EVALUATION_GENERAL_COMMENT_REQUIRED (\"Vui lòng nhập nhận xét trước khi nộp phiếu\")")
    void UTC605_submit_blankComment_throwAppException() {
        givenCurrentTeacher();
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        givenLockedSheet(draft);
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);

        assertThatThrownBy(() -> supervisorGradeService.submit(draft.getPublicId(),
                request("   ", score(c1, "8.0"), score(c2, "7.5"), score(c3, "9.0"))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_GENERAL_COMMENT_REQUIRED);
        assertThat(draft.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        verify(thesisScoreService, never()).updateAdvisorScore(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC606", method = "submit", type = Type.NORMAL,
            precondition = "Phiếu DRAFT đủ điều kiện nộp; evaluationSheetCommandService.sendNotification ném RuntimeException",
            input = "request = {generalComment: \"Đạt yêu cầu\", details: [{c1: 8.0}, {c2: 7.5}, {c3: 9.0}]}",
            returns = "Không ném lỗi; phiếu vẫn SUBMITTED và vẫn gọi thesisScoreService.updateAdvisorScore (lỗi gửi thông báo không hủy việc nộp)")
    void UTC606_submit_notificationFails_stillSubmitted() {
        givenCurrentTeacher();
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        givenLockedSheet(draft);
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of());
        when(evaluationDetailRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));
        doThrow(new RuntimeException("SSE lỗi"))
                .when(evaluationSheetCommandService).sendNotification(any(), any());

        EvaluationSheetResponse response = supervisorGradeService.submit(draft.getPublicId(),
                request("Đạt yêu cầu", score(c1, "8.0"), score(c2, "7.5"), score(c3, "9.0")));

        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(draft.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        verify(thesisScoreService).updateAdvisorScore(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC607", method = "submit", type = Type.NORMAL,
            precondition = "Phiếu ADVISOR của GV đã SUBMITTED, tổng 8.35000 (c1 8.0 / c2 7.5 / c3 9.0); "
                    + "mốc TO_CHUC_HOI_DONG_BAO_VE của ngành chưa kết thúc",
            input = "request = {generalComment: \"Đã chỉnh sửa\", details: [{c1: 9.0}, {c2: 8.0}, {c3: 9.0}]}",
            returns = "Phiếu vẫn SUBMITTED, totalScore tính lại 8.70000, điểm tiêu chí cũ được cập nhật (không thêm mới); "
                    + "gọi thesisScoreService.updateAdvisorScore(đề tài, 8.7)",
            log = "Thông báo gửi SV: \"Giảng viên hướng dẫn đã cập nhật điểm hướng dẫn cho đồ án \\\"Hệ thống quản lý đồ án\\\" của bạn.\"")
    void UTC607_submit_resubmitBeforeLock_updateAdvisorScore() {
        givenCurrentTeacher();
        EvaluationSheet submitted = sheet(SHEET_ID, topic, EvaluationSheetStatus.SUBMITTED);
        submitted.setTotalScore(new BigDecimal("8.35000"));
        givenLockedSheet(submitted);
        EvaluationDetail d1 = detail(submitted, c1, "8.0");
        EvaluationDetail d2 = detail(submitted, c2, "7.5");
        EvaluationDetail d3 = detail(submitted, c3, "9.0");
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of(d1, d2, d3));
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));

        givenAdvisorSheets(submitted);
        EvaluationSheetResponse response = supervisorGradeService.submit(submitted.getPublicId(),
                request("Đã chỉnh sửa", score(c1, "9.0"), score(c2, "8.0"), score(c3, "9.0")));

        assertThat(submitted.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(submitted.getTotalScore()).isEqualByComparingTo("8.7");
        assertThat(submitted.getGeneralComment()).isEqualTo("Đã chỉnh sửa");
        assertThat(d1.getScore()).isEqualByComparingTo("9.0");
        assertThat(d2.getScore()).isEqualByComparingTo("8.0");
        verify(evaluationDetailRepository, never()).saveAll(anyList());
        verify(thesisScoreService).updateAdvisorScore(topic, new BigDecimal("8.7"));
        verify(evaluationSheetCommandService).sendNotification(
                "Giảng viên hướng dẫn đã cập nhật điểm hướng dẫn cho đồ án \"Hệ thống quản lý đồ án\" của bạn.",
                studentAccount);
        assertThat(response.getCanEdit()).isTrue();
        assertThat(response.getAdvisorScore()).isEqualByComparingTo("8.7");
    }

    @Test
    @UnitTestCase(id = "UTC608", method = "submit", type = Type.BOUNDARY,
            precondition = "Phiếu DRAFT đủ điều kiện nộp",
            input = "request = {generalComment: \"Chưa đạt\", details: [{c1: 0}, {c2: 0}, {c3: 0}]} (điểm tối thiểu)",
            returns = "totalScore = 0.00000; điểm hướng dẫn truyền vào thesisScoreService = 0.0; phiếu SUBMITTED")
    void UTC608_submit_allZeroScores_returnZeroTotal() {
        givenCurrentTeacher();
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        givenLockedSheet(draft);
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of());
        when(evaluationDetailRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));

        givenAdvisorSheets(draft);
        supervisorGradeService.submit(draft.getPublicId(),
                request("Chưa đạt", score(c1, "0"), score(c2, "0"), score(c3, "0")));

        assertThat(draft.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(draft.getTotalScore()).isEqualByComparingTo("0");
        verify(thesisScoreService).updateAdvisorScore(topic, new BigDecimal("0.0"));
    }

    @Test
    @UnitTestCase(id = "UTC609", method = "submit", type = Type.BOUNDARY,
            precondition = "Rubric có 2 tiêu chí trọng số 50% / 50%; phiếu DRAFT đủ điều kiện nộp",
            input = "request = {generalComment: \"Khá\", details: [{cA(50%): 7.0}, {cB(50%): 7.5}]}",
            returns = "totalScore = 7.25000 (đúng mốc làm tròn); điểm hướng dẫn truyền vào thesisScoreService = 7.3 (HALF_UP)")
    void UTC609_submit_totalAtRoundingHalf_roundAdvisorScoreUp() {
        givenCurrentTeacher();
        EvaluationCriteria cA = criteria(21L, 1, "Tiêu chí A", "50");
        EvaluationCriteria cB = criteria(22L, 2, "Tiêu chí B", "50");
        EvaluationSheet draft = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        givenLockedSheet(draft);
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(List.of(cA, cB));
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of());
        when(evaluationDetailRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));

        givenAdvisorSheets(draft);
        supervisorGradeService.submit(draft.getPublicId(), request("Khá", score(cA, "7.0"), score(cB, "7.5")));

        assertThat(draft.getTotalScore()).isEqualByComparingTo("7.25");
        verify(thesisScoreService).updateAdvisorScore(topic, new BigDecimal("7.3"));
    }

    // ===== Khóa chấm theo mốc TO_CHUC_HOI_DONG_BAO_VE của ngành =====

    @Test
    @UnitTestCase(id = "UTC623", method = "getTopics", type = Type.ABNORMAL,
            precondition = "Học kỳ có rubric 3 tiêu chí; 1 đề tài đủ điều kiện, chưa có phiếu; "
                    + "mốc TO_CHUC_HOI_DONG_BAO_VE của ngành đã qua endDate",
            input = "semesterPublicId = null",
            returns = "item: canGrade = false, readonlyReason = GRADING_LOCKED, lockAt = endDate mốc hội đồng")
    void UTC623_getTopics_councilDeadlinePassed_returnGradingLocked() {
        givenCurrentTeacher();
        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.of(semester));
        when(thesisTopicService.getTopicsForSupervisorInSemester(1L, semester.getPublicId())).thenReturn(List.of(topic));
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(expiredDeadline));
        when(evaluationSheetRepository.findByThesisTopicIdInAndType(anyList(), any())).thenReturn(List.of());
        when(evaluationTemplateService.countCriteriaByTemplateIds(Set.of(TEMPLATE_ID))).thenReturn(Map.of(TEMPLATE_ID, 3));

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(null);

        assertThat(response.getItems()).hasSize(1);
        AdvisorGradeTopicResponse item = response.getItems().get(0);
        assertThat(item.getCanGrade()).isFalse();
        assertThat(item.getReadonlyReason()).isEqualTo(GradingReadonlyReason.GRADING_LOCKED);
        assertThat(item.getLockAt()).isEqualTo(expiredDeadline.getEndDate());
    }

    @Test
    @UnitTestCase(id = "UTC624", method = "getTopics", type = Type.NORMAL,
            precondition = "Học kỳ có rubric 3 tiêu chí, chưa đề tài nào có phiếu; đề tài P (SV 2251001) và Q (SV 2251002) "
                    + "thuộc ngành 3 có mốc hội đồng đã qua endDate; đề tài R (SV 2251003) thuộc ngành 4 chưa có mốc",
            input = "semesterPublicId = null",
            returns = "R chấm được (lockAt = null) xếp trước; P, Q canGrade = false, GRADING_LOCKED; "
                    + "mốc của mỗi ngành chỉ truy vấn 1 lần")
    void UTC624_getTopics_topicsOfTwoMajors_queryDeadlineOncePerMajor() {
        givenCurrentTeacher();
        ThesisTopic topicP = topic(71L, "Đề tài P", "2251001", null, TopicStatus.IN_PROGRESS, ThesisStage.STAGE_4_REPORT_APPROVED);
        ThesisTopic topicQ = topic(72L, "Đề tài Q", "2251002", null, TopicStatus.IN_PROGRESS, ThesisStage.STAGE_4_REPORT_APPROVED);
        ThesisTopic topicR = topic(73L, "Đề tài R", "2251003", null, TopicStatus.IN_PROGRESS, ThesisStage.STAGE_4_REPORT_APPROVED);
        topicR.getStudent().setMajor(Major.builder().id(OTHER_MAJOR_ID).build());

        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.of(semester));
        when(thesisTopicService.getTopicsForSupervisorInSemester(1L, semester.getPublicId()))
                .thenReturn(List.of(topicP, topicQ, topicR));
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(expiredDeadline));
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, OTHER_MAJOR_ID)).thenReturn(Optional.empty());
        when(evaluationSheetRepository.findByThesisTopicIdInAndType(anyList(), any())).thenReturn(List.of());
        when(evaluationTemplateService.countCriteriaByTemplateIds(Set.of(TEMPLATE_ID))).thenReturn(Map.of(TEMPLATE_ID, 3));

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(null);

        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getTopicName)
                .containsExactly("Đề tài R", "Đề tài P", "Đề tài Q");
        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getCanGrade)
                .containsExactly(true, false, false);
        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getReadonlyReason)
                .containsExactly(null, GradingReadonlyReason.GRADING_LOCKED, GradingReadonlyReason.GRADING_LOCKED);
        assertThat(response.getItems().get(0).getLockAt()).isNull();
        verify(deadlineCheckService, times(1)).getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID);
        verify(deadlineCheckService, times(1)).getToChucHoiDongBaoVeDeadline(SEMESTER_ID, OTHER_MAJOR_ID);
    }

    @Test
    @UnitTestCase(id = "UTC625", method = "getTopics", type = Type.NORMAL,
            precondition = "Học kỳ có rubric 3 tiêu chí, chưa đề tài nào có phiếu; mốc hội đồng chưa kết thúc; "
                    + "đề tài M (SV 2251001, STAGE_5_REVIEW_PASSED), N (SV 2251002, STAGE_6_DEFENSE_COMPLETED)",
            input = "semesterPublicId = null",
            returns = "M canGrade = true, readonlyReason = null; N canGrade = false, readonlyReason = TOPIC_NOT_READY")
    void UTC625_getTopics_reviewPassedAndDefenseCompleted_onlyReviewPassedGradable() {
        givenCurrentTeacher();
        ThesisTopic topicM = topic(81L, "Đề tài M", "2251001", null, TopicStatus.IN_PROGRESS, ThesisStage.STAGE_5_REVIEW_PASSED);
        ThesisTopic topicN = topic(82L, "Đề tài N", "2251002", null, TopicStatus.IN_PROGRESS, ThesisStage.STAGE_6_DEFENSE_COMPLETED);

        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.of(semester));
        when(thesisTopicService.getTopicsForSupervisorInSemester(1L, semester.getPublicId()))
                .thenReturn(List.of(topicM, topicN));
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(openDeadline));
        when(evaluationSheetRepository.findByThesisTopicIdInAndType(anyList(), any())).thenReturn(List.of());
        when(evaluationTemplateService.countCriteriaByTemplateIds(Set.of(TEMPLATE_ID))).thenReturn(Map.of(TEMPLATE_ID, 3));

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(null);

        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getTopicName)
                .containsExactly("Đề tài M", "Đề tài N");
        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getCanGrade)
                .containsExactly(true, false);
        assertThat(response.getItems().get(0).getReadonlyReason()).isNull();
        assertThat(response.getItems().get(1).getReadonlyReason()).isEqualTo(GradingReadonlyReason.TOPIC_NOT_READY);
    }

    @Test
    @UnitTestCase(id = "UTC626", method = "openSheet", type = Type.NORMAL,
            precondition = "GV là GVHD chính; đề tài đủ điều kiện, chưa có phiếu ADVISOR; ngành của SV chưa có mốc "
                    + "TO_CHUC_HOI_DONG_BAO_VE; học kỳ có rubric hướng dẫn 3 tiêu chí",
            input = "topicPublicId = <publicId đề tài>",
            returns = "Vẫn tạo phiếu DRAFT; canEdit = true, readonlyReason = null, deadline = null")
    void UTC626_openSheet_majorWithoutCouncilDeadline_createDraftSheet() {
        givenCurrentTeacher();
        EvaluationSheet created = sheet(SHEET_ID, topic, EvaluationSheetStatus.DRAFT);
        when(thesisTopicService.getTopicByPublicId(topic.getPublicId())).thenReturn(Optional.of(topic));
        when(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(TOPIC_ID, EvaluationType.ADVISOR, teacher.getId())).thenReturn(Optional.empty());
        when(evaluationSheetCommandService.createSheet(topic, teacher, template, EvaluationType.ADVISOR)).thenReturn(SHEET_ID);
        when(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorIdForUpdate(TOPIC_ID, EvaluationType.ADVISOR, teacher.getId()))
                .thenReturn(Optional.of(created));
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of());
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.empty());

        EvaluationSheetResponse response = supervisorGradeService.openSheet(topic.getPublicId());

        verify(evaluationSheetCommandService).createSheet(topic, teacher, template, EvaluationType.ADVISOR);
        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(response.getCanEdit()).isTrue();
        assertThat(response.getReadonlyReason()).isNull();
        assertThat(response.getDeadline()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC627", method = "getSheet", type = Type.ABNORMAL,
            precondition = "Phiếu ADVISOR SUBMITTED của GV, đã chấm đủ 3 tiêu chí; mốc TO_CHUC_HOI_DONG_BAO_VE của ngành đã qua endDate",
            input = "sheetPublicId = <publicId phiếu>",
            returns = "status SUBMITTED, canEdit = false, readonlyReason = GRADING_LOCKED, deadline.locked = true")
    void UTC627_getSheet_councilDeadlinePassed_returnReadonlyDetail() {
        givenCurrentTeacher();
        EvaluationSheet submitted = sheet(SHEET_ID, topic, EvaluationSheetStatus.SUBMITTED);
        submitted.setTotalScore(new BigDecimal("8.35000"));
        when(evaluationSheetRepository.findDetailByPublicId(submitted.getPublicId())).thenReturn(Optional.of(submitted));
        when(thesisTopicService.getTopicByPublicId(topic.getPublicId())).thenReturn(Optional.of(topic));
        when(evaluationDetailRepository.findBySheetId(SHEET_ID)).thenReturn(List.of(
                detail(submitted, c1, "8.0"), detail(submitted, c2, "7.5"), detail(submitted, c3, "9.0")));
        when(evaluationTemplateService.getCriteriaOfTemplate(TEMPLATE_ID)).thenReturn(criteriaList);
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(expiredDeadline));

        EvaluationSheetResponse response = supervisorGradeService.getSheet(submitted.getPublicId());

        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(response.getCanEdit()).isFalse();
        assertThat(response.getReadonlyReason()).isEqualTo(GradingReadonlyReason.GRADING_LOCKED);
        assertThat(response.getDeadline().getLocked()).isTrue();
        assertThat(response.getDeadline().getEndDate()).isEqualTo(expiredDeadline.getEndDate());
    }

    @Test
    @UnitTestCase(id = "UTC628", method = "submit", type = Type.ABNORMAL,
            precondition = "Phiếu ADVISOR của GV đã SUBMITTED; mốc TO_CHUC_HOI_DONG_BAO_VE của ngành đã qua endDate",
            input = "request = {generalComment: \"Đã chỉnh sửa\", details: [{c1: 9.0}, {c2: 8.0}, {c3: 9.0}]}",
            exception = "AppException: ADVISOR_GRADING_LOCKED (\"Đã qua thời gian tổ chức hội đồng bảo vệ, "
                    + "không thể chấm hoặc sửa điểm hướng dẫn\")")
    void UTC628_submit_resubmitAfterLock_throwAppException() {
        givenCurrentTeacher();
        EvaluationSheet submitted = sheet(SHEET_ID, topic, EvaluationSheetStatus.SUBMITTED);
        givenLockedSheet(submitted);
        when(deadlineCheckService.getToChucHoiDongBaoVeDeadline(SEMESTER_ID, MAJOR_ID)).thenReturn(Optional.of(expiredDeadline));

        assertThatThrownBy(() -> supervisorGradeService.submit(submitted.getPublicId(),
                request("Đã chỉnh sửa", score(c1, "9.0"), score(c2, "8.0"), score(c3, "9.0"))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ADVISOR_GRADING_LOCKED);
        verify(evaluationDetailRepository, never()).findBySheetId(any());
        verify(thesisScoreService, never()).updateAdvisorScore(any(), any());
        verify(evaluationSheetCommandService, never()).sendNotification(any(), any());
    }
}
