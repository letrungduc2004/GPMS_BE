package com.example.tlu_gpms_system.features.outline.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.dto.request.TopicTitleReviewRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.TopicTitleSubmitRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentTopicOverviewResponse;
import com.example.tlu_gpms_system.features.outline.dto.response.TopicTitleHistoryResponse;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.entity.TopicTitleHistory;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;
import com.example.tlu_gpms_system.features.outline.mapper.TopicTitleMapping;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.outline.repository.TopicTitleHistoryRepository;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith({ MockitoExtension.class, UtcReportExtension.class })
class TopicTitleServiceImplTest {

        @Mock
        private TopicTitleHistoryRepository topicTitleHistoryRepository;

        @Mock
        private ThesisTopicRepository thesisTopicRepository;

        @Spy
        private TopicTitleMapping topicTitleMapping=new TopicTitleMapping(){};

        @Mock
        private AuthenticationService authenticationService;

        @Mock
        private TeacherService teacherService;

        @Mock
        private SemesterService semesterService;

        @Mock
        private DeadlineCheckService deadlineCheckService;

        @Mock
        private NotificationService notificationService;

        @InjectMocks
        private TopicTitleServiceImpl topicTitleService;

        private Account studentAccount;
        private Student student;
        private Account teacherAccount;
        private Teacher mainTeacher;
        private Account coTeacherAccount;
        private Teacher coTeacher;
        private Semester ongoingSemester;
        private SemesterDeadline openConfirmationDeadline;
        private ThesisTopic stage1Topic;
        private ThesisTopic stage2Topic;

        @BeforeEach
        void setUp() {
                studentAccount = Account.builder()
                                .id(100L)
                                .email("sv01@tlu.edu.vn")
                                .firstName("An")
                                .lastName("Nguyễn Văn")
                                .status(true)
                                .build();

                student = Student.builder()
                                .id(10L)
                                .studentCode("2051060001")
                                .account(studentAccount)
                                .build();

                teacherAccount = Account.builder()
                                .id(200L)
                                .email("gv01@tlu.edu.vn")
                                .firstName("Bình")
                                .lastName("Trần Văn")
                                .status(true)
                                .build();

                mainTeacher = Teacher.builder()
                                .id(20L)
                                .teacherCode("GV001")
                                .account(teacherAccount)
                                .build();

                coTeacherAccount = Account.builder()
                                .id(300L)
                                .email("gv02@tlu.edu.vn")
                                .firstName("Cường")
                                .lastName("Lê Văn")
                                .status(true)
                                .build();

                coTeacher = Teacher.builder()
                                .id(30L)
                                .teacherCode("GV002")
                                .account(coTeacherAccount)
                                .build();

                ongoingSemester = Semester.builder()
                                .id(1L)
                                .name("Học kỳ 1 năm 2026")
                                .academicYear("2025-2026")
                                .term("Học kỳ 1")
                                .status(SemesterStatus.ONGOING)
                                .build();

                DeadlineTemplate template = DeadlineTemplate.builder()
                                .id(1L)
                                .code(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG)
                                .name("Chốt tên đề tài & nộp lại đề cương")
                                .build();

                openConfirmationDeadline = SemesterDeadline.builder()
                                .id(101L)
                                .semester(ongoingSemester)
                                .template(template)
                                .startDate(LocalDateTime.now().minusDays(3))
                                .endDate(LocalDateTime.now().plusDays(4))
                                .build();

                stage1Topic = ThesisTopic.builder()
                                .id(501L)
                                .semester(ongoingSemester)
                                .student(student)
                                .lecturer(mainTeacher)
                                .coLecturer(coTeacher)
                                .name(null)
                                .currentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED)
                                .status(TopicStatus.IN_PROGRESS)
                                .build();

                stage2Topic = ThesisTopic.builder()
                                .id(502L)
                                .semester(ongoingSemester)
                                .student(student)
                                .lecturer(mainTeacher)
                                .coLecturer(coTeacher)
                                .name("Xây dựng hệ thống GPMS")
                                .currentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED)
                                .status(TopicStatus.IN_PROGRESS)
                                .build();
        }

        // =========================================================
        // confirmInitialTitle (UTC318 - UTC327)
        // =========================================================

        @Test
        @UnitTestCase(id = "UTC318", method = "confirmInitialTitle", type = Type.ABNORMAL, precondition = "thesisTopicRepository.findByStudentAccountIdAndSemesterId trả về empty", input = "request = {newName: \"Phát triển phần mềm GPMS\"}", exception = "AppException: FORBIDDEN (\"Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này\")")
        void UTC318_confirmInitialTitle_topicNotFound_throwAppException() {
                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.empty());

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("Phát triển phần mềm GPMS")
                                .build();

                assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.FORBIDDEN);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        @Test
        @UnitTestCase(id = "UTC319", method = "confirmInitialTitle", type = Type.ABNORMAL, precondition = "Đề tài ở trạng thái DISQUALIFIED (không phải IN_PROGRESS)", input = "request = {newName: \"Phát triển phần mềm GPMS\"}", exception = "AppException: TOPIC_NOT_IN_PROGRESS (\"Đề tài không ở trạng thái đang thực hiện\")")
        void UTC319_confirmInitialTitle_topicNotInProgress_throwAppException() {
                stage1Topic.setStatus(TopicStatus.DISQUALIFIED);

                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage1Topic));

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("Phát triển phần mềm GPMS")
                                .build();

                assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_NOT_IN_PROGRESS);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        @Test
        @UnitTestCase(id = "UTC320", method = "confirmInitialTitle", type = Type.ABNORMAL, precondition = "Đề tài đã có tên (topic.name != null)", input = "request = {newName: \"Phát triển phần mềm GPMS\"}", exception = "AppException: TOPIC_STAGE_INVALID_FOR_TITLE (\"Đề tài không ở giai đoạn xác nhận tên đề tài lần đầu\")")
        void UTC320_confirmInitialTitle_alreadyHasName_throwAppException() {
                stage1Topic.setName("Tên cũ");

                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage1Topic));

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("Phát triển phần mềm GPMS")
                                .build();

                assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_STAGE_INVALID_FOR_TITLE);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        @Test
        @UnitTestCase(id = "UTC321", method = "confirmInitialTitle", type = Type.ABNORMAL, precondition = "Chưa cấu hình mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG", input = "request = {newName: \"Phát triển phần mềm GPMS\"}", exception = "AppException: TOPIC_CONFIRMATION_DEADLINE_NOT_FOUND (\"Chưa cấu hình thời hạn nộp đề cương và cập nhật tên đề tài cho học kỳ này\")")
        void UTC321_confirmInitialTitle_deadlineNotFound_throwAppException() {
                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage1Topic));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.empty());

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("Phát triển phần mềm GPMS")
                                .build();

                assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_DEADLINE_NOT_FOUND);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        @Test
        @UnitTestCase(id = "UTC322", method = "confirmInitialTitle", type = Type.ABNORMAL, precondition = "Deadline đã hết hạn nộp (endDate < now)", input = "request = {newName: \"Phát triển phần mềm GPMS\"}", exception = "AppException: TOPIC_CONFIRMATION_DEADLINE_CLOSED (\"Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc\")")
        void UTC322_confirmInitialTitle_deadlineClosed_throwAppException() {
                openConfirmationDeadline.setEndDate(LocalDateTime.now().minusDays(1));

                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage1Topic));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("Phát triển phần mềm GPMS")
                                .build();

                assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_DEADLINE_CLOSED);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        @Test
        @UnitTestCase(id = "UTC323", method = "confirmInitialTitle", type = Type.ABNORMAL, precondition = "topicTitleHistoryRepository.existsByThesisTopicIdAndStatus trả về true với PENDING", input = "request = {newName: \"Phát triển phần mềm GPMS\"}", exception = "AppException: TOPIC_TITLE_PENDING_EXISTS (\"Đề tài đang có yêu cầu chờ giảng viên hướng dẫn xác nhận\")")
        void UTC323_confirmInitialTitle_pendingExists_throwAppException() {
                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage1Topic));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(stage1Topic.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(true);

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("Phát triển phần mềm GPMS")
                                .build();

                assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_TITLE_PENDING_EXISTS);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        @Test
        @UnitTestCase(id = "UTC324", method = "confirmInitialTitle", type = Type.ABNORMAL, precondition = "Đầu vào tên đề tài rỗng hoặc toàn khoảng trắng", input = "request = {newName: \"   \"}", exception = "AppException: TOPIC_NAME_EMPTY (\"Tên đề tài không được để trống\")")
        void UTC324_confirmInitialTitle_blankName_throwAppException() {
                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage1Topic));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(stage1Topic.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(false);

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("   ")
                                .build();

                assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_NAME_EMPTY);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        @Test
        @UnitTestCase(id = "UTC325", method = "confirmInitialTitle", type = Type.ABNORMAL, precondition = "Tên đề tài dài 501 ký tự (vượt quá giới hạn 500 ký tự)", input = "request = {newName: \"A\" * 501}", exception = "AppException: ADVISOR_TOPIC_NAME_TOO_LONG (\"Tên đề tài không được vượt quá 500 ký tự\")")
        void UTC325_confirmInitialTitle_nameTooLong_throwAppException() {
                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage1Topic));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(stage1Topic.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(false);

                String tooLongName = "A".repeat(501);
                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName(tooLongName)
                                .build();

                assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        @Test
        @UnitTestCase(id = "UTC326", method = "confirmInitialTitle", type = Type.BOUNDARY, precondition = "Tên đề tài đúng 500 ký tự biên hợp lệ, trong hạn chốt nộp", input = "request = {newName: \"B\" * 500}", returns = "void; lưu TopicTitleHistory PENDING và push thông báo cho GVHD chính")
        void UTC326_confirmInitialTitle_exact500Chars_success() {
                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage1Topic));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(stage1Topic.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(false);

                String exact500Name = "B".repeat(500);
                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName(exact500Name)
                                .build();

                topicTitleService.confirmInitialTitle(request);

                ArgumentCaptor<TopicTitleHistory> historyCaptor = ArgumentCaptor.forClass(TopicTitleHistory.class);
                verify(topicTitleHistoryRepository).save(historyCaptor.capture());
                TopicTitleHistory saved = historyCaptor.getValue();

                assertThat(saved.getThesisTopic()).isEqualTo(stage1Topic);
                assertThat(saved.getOldName()).isNull();
                assertThat(saved.getNewName()).isEqualTo(exact500Name);
                assertThat(saved.getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
                verify(notificationService).pushNotification(any(), eq(teacherAccount));
        }

        @Test
        @UnitTestCase(id = "UTC327", method = "confirmInitialTitle", type = Type.NORMAL, precondition = "Đề tài hợp lệ ở STAGE_1, hạn nộp mở, không có PENDING", input = "request = {newName: \"  Nghiên cứu kiến trúc Microservices  \"}", returns = "void; lưu TopicTitleHistory PENDING đã chuẩn hóa khoảng trắng và push thông báo cho GVHD")
        void UTC327_confirmInitialTitle_validInput_success() {
                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage1Topic));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(stage1Topic.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(false);

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("  Nghiên cứu kiến trúc Microservices  ")
                                .build();

                topicTitleService.confirmInitialTitle(request);

                ArgumentCaptor<TopicTitleHistory> historyCaptor = ArgumentCaptor.forClass(TopicTitleHistory.class);
                verify(topicTitleHistoryRepository).save(historyCaptor.capture());
                TopicTitleHistory saved = historyCaptor.getValue();

                assertThat(saved.getNewName()).isEqualTo("Nghiên cứu kiến trúc Microservices");
                assertThat(saved.getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
                verify(notificationService).pushNotification(any(), eq(teacherAccount));
        }

        @Test
        @UnitTestCase(id = "UTC388", method = "confirmInitialTitle", type = Type.ABNORMAL, precondition = "Mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG đang ở trạng thái EXTENDED (gia hạn chấm cho GV)", input = "request = {newName: \"Phát triển phần mềm GPMS\"}", exception = "AppException: TOPIC_CONFIRMATION_DEADLINE_CLOSED (\"Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc\")")
        void UTC388_confirmInitialTitle_deadlineExtended_throwAppException() {
                openConfirmationDeadline.setStatus(DeadlineStatus.EXTENDED);

                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage1Topic));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("Phát triển phần mềm GPMS")
                                .build();

                assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_DEADLINE_CLOSED);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        // =========================================================
        // requestChangeTitle (UTC328 - UTC331)
        // =========================================================

        @Test
        @UnitTestCase(id = "UTC328", method = "requestChangeTitle", type = Type.ABNORMAL, precondition = "Đề tài chưa chốt tên (đang ở STAGE_1_ADVISOR_ASSIGNED)", input = "request = {newName: \"Tên đề tài đổi mới\"}", exception = "AppException: TOPIC_STAGE_INVALID_FOR_TITLE (\"Chỉ được xin đổi tên khi đề tài đã được chốt tên chính thức và đề cương chưa được duyệt đạt\")")
        void UTC328_requestChangeTitle_notConfirmedStage_throwAppException() {
                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage1Topic));

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("Tên đề tài đổi mới")
                                .build();

                assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_STAGE_INVALID_FOR_TITLE);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        @Test
        @UnitTestCase(id = "UTC446", method = "requestChangeTitle", type = Type.BOUNDARY, precondition = "Đề cương đã được duyệt ĐẠT (đề tài ở STAGE_3_OUTLINE_APPROVED, đã có tên chính thức)", input = "request = {newName: \"Tên đề tài đổi mới\"}", exception = "AppException: TOPIC_STAGE_INVALID_FOR_TITLE (\"Chỉ được xin đổi tên khi đề tài đã được chốt tên chính thức và đề cương chưa được duyệt đạt\")")
        void UTC446_requestChangeTitle_afterOutlineApproved_throwAppException() {
                stage1Topic.setCurrentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED);
                stage1Topic.setName("Tên đề tài chính thức");
                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage1Topic));

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("Tên đề tài đổi mới")
                                .build();

                assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_STAGE_INVALID_FOR_TITLE);

                verify(topicTitleHistoryRepository, never()).save(any());
                assertThat(stage1Topic.getName()).isEqualTo("Tên đề tài chính thức");
        }

        @Test
        @UnitTestCase(id = "UTC329", method = "requestChangeTitle", type = Type.ABNORMAL, precondition = "Đề tài đã có yêu cầu đổi tên PENDING", input = "request = {newName: \"Tên đề tài đổi mới\"}", exception = "AppException: TOPIC_TITLE_PENDING_EXISTS (\"Đề tài đang có yêu cầu đổi tên chờ giảng viên hướng dẫn xác nhận\")")
        void UTC329_requestChangeTitle_pendingExists_throwAppException() {
                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage2Topic));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(stage2Topic.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(true);

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("Tên đề tài đổi mới")
                                .build();

                assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_TITLE_PENDING_EXISTS);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        @Test
        @UnitTestCase(id = "UTC330", method = "requestChangeTitle", type = Type.ABNORMAL, precondition = "Tên đề tài mới trùng với tên đề tài hiện tại (không phân biệt chữ hoa thường)", input = "request = {newName: \"xây dựng hệ thống gpms\"}", exception = "AppException: TOPIC_NEW_NAME_UNCHANGED (\"Tên đề tài mới trùng với tên đề tài hiện tại\")")
        void UTC330_requestChangeTitle_sameName_throwAppException() {
                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage2Topic));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(stage2Topic.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(false);

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("xây dựng hệ thống gpms")
                                .build();

                assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_NEW_NAME_UNCHANGED);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        @Test
        @UnitTestCase(id = "UTC331", method = "requestChangeTitle", type = Type.NORMAL, precondition = "Đề tài ở STAGE_2, mốc thời hạn nộp đề cương đang OPEN, tên mới khác tên cũ, không có PENDING", input = "request = {newName: \"Xây dựng hệ thống GPMS nâng cao\"}", returns = "void; lưu TopicTitleHistory PENDING với oldName là tên cũ, push thông báo cho GVHD")
        void UTC331_requestChangeTitle_validInput_success() {
                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage2Topic));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(stage2Topic.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(false);

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("Xây dựng hệ thống GPMS nâng cao")
                                .build();

                topicTitleService.requestChangeTitle(request);

                ArgumentCaptor<TopicTitleHistory> historyCaptor = ArgumentCaptor.forClass(TopicTitleHistory.class);
                verify(topicTitleHistoryRepository).save(historyCaptor.capture());
                TopicTitleHistory saved = historyCaptor.getValue();

                assertThat(saved.getOldName()).isEqualTo("Xây dựng hệ thống GPMS");
                assertThat(saved.getNewName()).isEqualTo("Xây dựng hệ thống GPMS nâng cao");
                assertThat(saved.getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
                verify(notificationService).pushNotification(any(), eq(teacherAccount));
        }

        @Test
        @UnitTestCase(id = "UTC389", method = "requestChangeTitle", type = Type.ABNORMAL, precondition = "Đề tài ở STAGE_2 nhưng học kỳ chưa cấu hình mốc thời hạn nộp đề cương", input = "request = {newName: \"Xây dựng hệ thống GPMS nâng cao\"}", exception = "AppException: TOPIC_CONFIRMATION_DEADLINE_NOT_FOUND")
        void UTC389_requestChangeTitle_deadlineNotConfigured_throwAppException() {
                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage2Topic));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.empty());

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("Xây dựng hệ thống GPMS nâng cao")
                                .build();

                assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_DEADLINE_NOT_FOUND);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        @Test
        @UnitTestCase(id = "UTC390", method = "requestChangeTitle", type = Type.ABNORMAL, precondition = "Đề tài ở STAGE_2, mốc thời hạn nộp đề cương đang EXTENDED hoặc hết hạn", input = "request = {newName: \"Xây dựng hệ thống GPMS nâng cao\"}", exception = "AppException: TOPIC_CONFIRMATION_DEADLINE_CLOSED")
        void UTC390_requestChangeTitle_deadlineExtended_throwAppException() {
                openConfirmationDeadline.setStatus(DeadlineStatus.EXTENDED);

                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage2Topic));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));

                TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                                .newName("Xây dựng hệ thống GPMS nâng cao")
                                .build();

                assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_DEADLINE_CLOSED);

                verify(topicTitleHistoryRepository, never()).save(any());
        }

        // =========================================================
        // reviewTopicTitle (UTC332 - UTC344)
        // =========================================================

        @Test
        @UnitTestCase(id = "UTC332", method = "reviewTopicTitle", type = Type.ABNORMAL, precondition = "Request decision là null", input = "historyPublicId, request = {decision: null}", exception = "AppException: TOPIC_TITLE_DECISION_NULL")
        void UTC332_reviewTopicTitle_decisionNull_throwAppException() {
                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(null)
                                .build();

                assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(UUID.randomUUID(), request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_TITLE_DECISION_NULL);
        }

        @Test
        @UnitTestCase(id = "UTC333", method = "reviewTopicTitle", type = Type.ABNORMAL, precondition = "Request decision là PENDING (chỉ cho phép APPROVED hoặc REJECTED)", input = "historyPublicId, request = {decision: PENDING}", exception = "AppException: TOPIC_TITLE_DECISION_INVALID")
        void UTC333_reviewTopicTitle_decisionPending_throwAppException() {
                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.PENDING)
                                .build();

                assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(UUID.randomUUID(), request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_TITLE_DECISION_INVALID);
        }

        @Test
        @UnitTestCase(id = "UTC334", method = "reviewTopicTitle", type = Type.ABNORMAL, precondition = "topicTitleHistoryRepository.findByPublicId trả về empty", input = "randomUuid, request = {decision: APPROVED}", exception = "AppException: TOPIC_TITLE_HISTORY_NOT_FOUND (\"Không tìm thấy yêu cầu chốt/đổi tên đề tài\")")
        void UTC334_reviewTopicTitle_historyNotFound_throwAppException() {
                UUID randomUuid = UUID.randomUUID();
                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(topicTitleHistoryRepository.findByPublicId(randomUuid)).willReturn(Optional.empty());

                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.APPROVED)
                                .build();

                assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(randomUuid, request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_TITLE_HISTORY_NOT_FOUND);
        }

        @Test
        @UnitTestCase(id = "UTC335", method = "reviewTopicTitle", type = Type.ABNORMAL, precondition = "Người gọi là GVHD phụ (coLecturer, teacher.id == 30L)", input = "historyPublicId, request = {decision: APPROVED}", exception = "AppException: FORBIDDEN (\"Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền duyệt tên đề tài\")")
        void UTC335_reviewTopicTitle_coLecturerCannotReview_throwAppException() {
                TopicTitleHistory history = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage1Topic)
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(coTeacherAccount);
                given(teacherService.findTeacherByEmail(coTeacherAccount.getEmail()))
                                .willReturn(Optional.of(coTeacher));
                given(topicTitleHistoryRepository.findByPublicId(history.getPublicId()))
                                .willReturn(Optional.of(history));

                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.APPROVED)
                                .build();

                assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.FORBIDDEN);
        }

        @Test
        @UnitTestCase(id = "UTC336", method = "reviewTopicTitle", type = Type.ABNORMAL, precondition = "Người gọi là giảng viên khác không liên quan đến đề tài", input = "historyPublicId, request = {decision: APPROVED}", exception = "AppException: FORBIDDEN (\"Bạn không có quyền xử lý yêu cầu của đề tài này\")")
        void UTC336_reviewTopicTitle_otherTeacher_throwAppException() {
                Teacher otherTeacher = Teacher.builder().id(99L).build();
                Account otherAccount = Account.builder().id(990L).email("other@tlu.edu.vn").status(true).build();

                TopicTitleHistory history = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage1Topic)
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(otherAccount);
                given(teacherService.findTeacherByEmail(otherAccount.getEmail())).willReturn(Optional.of(otherTeacher));
                given(topicTitleHistoryRepository.findByPublicId(history.getPublicId()))
                                .willReturn(Optional.of(history));

                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.APPROVED)
                                .build();

                assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.FORBIDDEN);
        }

        @Test
        @UnitTestCase(id = "UTC337", method = "reviewTopicTitle", type = Type.ABNORMAL, precondition = "Yêu cầu đã được duyệt trước đó (history.status != PENDING)", input = "historyPublicId, request = {decision: APPROVED}", exception = "AppException: TOPIC_TITLE_NOT_PENDING (\"Yêu cầu này đã được xử lý trước đó\")")
        void UTC337_reviewTopicTitle_notPending_throwAppException() {
                TopicTitleHistory history = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage1Topic)
                                .status(TopicTitleChangeStatus.APPROVED)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(topicTitleHistoryRepository.findByPublicId(history.getPublicId()))
                                .willReturn(Optional.of(history));

                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.APPROVED)
                                .build();

                assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_TITLE_NOT_PENDING);
        }

        @Test
        @UnitTestCase(id = "UTC338", method = "reviewTopicTitle", type = Type.ABNORMAL, precondition = "Đề tài ở STAGE_1 và đã hết hạn xác nhận (now > endDate)", input = "historyPublicId, request = {decision: APPROVED}", exception = "AppException: TOPIC_CONFIRMATION_GRADING_CLOSED")
        void UTC338_reviewTopicTitle_gradingClosed_throwAppException() {
                openConfirmationDeadline.setEndDate(LocalDateTime.now().minusDays(1));
                TopicTitleHistory history = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage1Topic)
                                .newName("Tên đề tài")
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(topicTitleHistoryRepository.findByPublicId(history.getPublicId()))
                                .willReturn(Optional.of(history));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));

                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.APPROVED)
                                .build();

                assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_GRADING_CLOSED);
        }

        @Test
        @UnitTestCase(id = "UTC339", method = "reviewTopicTitle", type = Type.NORMAL, precondition = "STAGE_1, GVHD duyệt APPROVED trong hạn chấm", input = "historyPublicId, request = {decision: APPROVED}", returns = "void; topic cập nhật name mới, chuyển STAGE_2_TOPIC_CONFIRMED, history APPROVED, push thông báo SV")
        void UTC339_reviewTopicTitle_stage1Approved_success() {
                TopicTitleHistory history = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage1Topic)
                                .newName("Xây dựng hệ thống Quản lý đồ án TLU")
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(topicTitleHistoryRepository.findByPublicId(history.getPublicId()))
                                .willReturn(Optional.of(history));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));

                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.APPROVED)
                                .build();

                topicTitleService.reviewTopicTitle(history.getPublicId(), request);

                assertThat(stage1Topic.getName()).isEqualTo("Xây dựng hệ thống Quản lý đồ án TLU");
                assertThat(stage1Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
                assertThat(history.getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
                assertThat(history.getReviewer()).isEqualTo(mainTeacher);
                verify(thesisTopicRepository).save(stage1Topic);
                verify(topicTitleHistoryRepository).save(history);
                verify(notificationService).pushNotification(any(), eq(studentAccount));
        }

        @Test
        @UnitTestCase(id = "UTC340", method = "reviewTopicTitle", type = Type.NORMAL, precondition = "STAGE_1, GVHD từ chối REJECTED khi còn trong thời gian nộp (now <= endDate)", input = "historyPublicId, request = {decision: REJECTED}", returns = "void; topic giữ nguyên name=null và STAGE_1 để sinh viên gửi lại tên khác, history REJECTED")
        void UTC340_reviewTopicTitle_stage1RejectedDuringSubmissionPeriod_notDisqualified() {
                // now <= endDate: sinh viên vẫn còn thời gian gửi lại tên khác
                openConfirmationDeadline.setEndDate(LocalDateTime.now().plusDays(2));
                TopicTitleHistory history = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage1Topic)
                                .newName("Tên chưa đạt yêu cầu")
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(topicTitleHistoryRepository.findByPublicId(history.getPublicId()))
                                .willReturn(Optional.of(history));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));

                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.REJECTED)
                                .build();

                topicTitleService.reviewTopicTitle(history.getPublicId(), request);

                assertThat(stage1Topic.getName()).isNull();
                assertThat(stage1Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
                assertThat(stage1Topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
                assertThat(history.getStatus()).isEqualTo(TopicTitleChangeStatus.REJECTED);
                verify(thesisTopicRepository, never()).save(stage1Topic);
                verify(topicTitleHistoryRepository).save(history);
        }

        @Test
        @UnitTestCase(id = "UTC341", method = "reviewTopicTitle", type = Type.ABNORMAL, precondition = "STAGE_1, mốc thời hạn xác nhận tên đề tài chưa mở (now < startDate)", input = "historyPublicId, request = {decision: APPROVED}", exception = "AppException: TOPIC_CONFIRMATION_DEADLINE_CLOSED")
        void UTC341_reviewTopicTitle_stage1BeforeStartDate_throwDeadlineClosed() {
                openConfirmationDeadline.setStartDate(LocalDateTime.now().plusDays(1));
                openConfirmationDeadline.setEndDate(LocalDateTime.now().plusDays(5));

                TopicTitleHistory history = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage1Topic)
                                .newName("Tên đề tài")
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(topicTitleHistoryRepository.findByPublicId(history.getPublicId()))
                                .willReturn(Optional.of(history));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));

                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.APPROVED)
                                .build();

                assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_DEADLINE_CLOSED);
        }

        @Test
        @UnitTestCase(id = "UTC342", method = "reviewTopicTitle", type = Type.ABNORMAL, precondition = "Học kỳ của đề tài không còn ở trạng thái ONGOING (đã COMPLETED)", input = "historyPublicId, request = {decision: APPROVED}", exception = "AppException: FORBIDDEN (\"Học kỳ không còn trong thời gian xử lý tên đề tài\")")
        void UTC342_reviewTopicTitle_semesterNotOngoing_throwForbidden() {
                ongoingSemester.setStatus(SemesterStatus.COMPLETED);

                TopicTitleHistory history = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage2Topic)
                                .oldName(stage2Topic.getName())
                                .newName("Tên đề tài mới")
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(topicTitleHistoryRepository.findByPublicId(history.getPublicId()))
                                .willReturn(Optional.of(history));

                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.APPROVED)
                                .build();

                assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.FORBIDDEN);
        }

        @Test
        @UnitTestCase(id = "UTC343", method = "reviewTopicTitle", type = Type.NORMAL, precondition = "STAGE_2 (xin đổi tên), mốc thời hạn nộp đề cương đang mở, GVHD duyệt APPROVED", input = "historyPublicId, request = {decision: APPROVED}", returns = "void; topic cập nhật name mới, giữ nguyên STAGE_2, history APPROVED, push thông báo SV")
        void UTC343_reviewTopicTitle_stage2Approved_success() {
                TopicTitleHistory history = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage2Topic)
                                .oldName(stage2Topic.getName())
                                .newName("Xây dựng hệ thống GPMS v2.0")
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(topicTitleHistoryRepository.findByPublicId(history.getPublicId()))
                                .willReturn(Optional.of(history));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));

                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.APPROVED)
                                .build();

                topicTitleService.reviewTopicTitle(history.getPublicId(), request);

                assertThat(stage2Topic.getName()).isEqualTo("Xây dựng hệ thống GPMS v2.0");
                assertThat(stage2Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
                assertThat(history.getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
                verify(thesisTopicRepository).save(stage2Topic);
                verify(topicTitleHistoryRepository).save(history);
                verify(notificationService).pushNotification(any(), eq(studentAccount));
        }

        @Test
        @UnitTestCase(id = "UTC344", method = "reviewTopicTitle", type = Type.NORMAL, precondition = "STAGE_2 (xin đổi tên), mốc thời hạn nộp đề cương đang mở, GVHD từ chối REJECTED", input = "historyPublicId, request = {decision: REJECTED}", returns = "void; topic giữ nguyên tên cũ, history REJECTED, push thông báo SV")
        void UTC344_reviewTopicTitle_stage2Rejected_keepsOldName() {
                String originalName = stage2Topic.getName();
                TopicTitleHistory history = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage2Topic)
                                .oldName(originalName)
                                .newName("Tên đề tài không phù hợp")
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(topicTitleHistoryRepository.findByPublicId(history.getPublicId()))
                                .willReturn(Optional.of(history));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));

                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.REJECTED)
                                .build();

                topicTitleService.reviewTopicTitle(history.getPublicId(), request);

                assertThat(stage2Topic.getName()).isEqualTo(originalName);
                assertThat(history.getStatus()).isEqualTo(TopicTitleChangeStatus.REJECTED);
                verify(thesisTopicRepository, never()).save(stage2Topic);
                verify(topicTitleHistoryRepository).save(history);
                verify(notificationService).pushNotification(any(), eq(studentAccount));
        }

        @Test
        @UnitTestCase(id = "UTC391", method = "reviewTopicTitle", type = Type.BOUNDARY, precondition = "STAGE_2 (xin đổi tên), mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG đang ở trạng thái gia hạn chấm EXTENDED", input = "historyPublicId, request = {decision: APPROVED}", returns = "void; GVHD chính vẫn duyệt thành công các yêu cầu PENDING đã gửi trước đó")
        void UTC391_reviewTopicTitle_stage2ExtendedDeadline_approvedSuccess() {
                openConfirmationDeadline.setStatus(DeadlineStatus.EXTENDED);
                TopicTitleHistory history = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage2Topic)
                                .oldName(stage2Topic.getName())
                                .newName("Xây dựng hệ thống GPMS bản gia hạn")
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(topicTitleHistoryRepository.findByPublicId(history.getPublicId()))
                                .willReturn(Optional.of(history));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));

                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.APPROVED)
                                .build();

                topicTitleService.reviewTopicTitle(history.getPublicId(), request);

                assertThat(stage2Topic.getName()).isEqualTo("Xây dựng hệ thống GPMS bản gia hạn");
                assertThat(history.getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
                verify(thesisTopicRepository).save(stage2Topic);
                verify(topicTitleHistoryRepository).save(history);
        }

        @Test
        @UnitTestCase(id = "UTC392", method = "reviewTopicTitle", type = Type.ABNORMAL, precondition = "STAGE_2 (xin đổi tên) nhưng mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG đã hết hạn (now > endDate)", input = "historyPublicId, request = {decision: APPROVED}", exception = "AppException: TOPIC_CONFIRMATION_GRADING_CLOSED")
        void UTC392_reviewTopicTitle_stage2GradingClosed_throwAppException() {
                openConfirmationDeadline.setEndDate(LocalDateTime.now().minusDays(1));
                TopicTitleHistory history = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage2Topic)
                                .oldName(stage2Topic.getName())
                                .newName("Tên đề tài quá hạn")
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(topicTitleHistoryRepository.findByPublicId(history.getPublicId()))
                                .willReturn(Optional.of(history));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));

                TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                                .decision(TopicTitleChangeStatus.APPROVED)
                                .build();

                assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_GRADING_CLOSED);

                verify(thesisTopicRepository, never()).save(any());
                verify(topicTitleHistoryRepository, never()).save(any());
        }

        // =========================================================
        // getMyTopicAndHistory (UTC345)
        // =========================================================

        @Test
        @UnitTestCase(id = "UTC345", method = "getMyTopicAndHistory", type = Type.NORMAL, precondition = "Sinh viên đã có đề tài và 1 bản ghi lịch sử tên trong học kỳ", input = "semesterPublicId = null", returns = "StudentTopicOverviewResponse chứa thông tin đề tài và 1 history item")
        void UTC345_getMyTopicAndHistory_hasTopic_returnOverview() {
                TopicTitleHistory history = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage2Topic)
                                .newName("Xây dựng hệ thống GPMS")
                                .status(TopicTitleChangeStatus.APPROVED)
                                .requestedAt(LocalDateTime.now())
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage2Topic));
                given(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(stage2Topic.getId()))
                                .willReturn(List.of(history));

                StudentTopicOverviewResponse response = topicTitleService.getMyTopicAndHistory(null);

                assertThat(response).isNotNull();
                assertThat(response.getOfficialName()).isEqualTo("Xây dựng hệ thống GPMS");
                assertThat(response.getHistories()).hasSize(1);
                assertThat(response.getHistories().get(0).getNewName()).isEqualTo("Xây dựng hệ thống GPMS");
        }

        @Test
        @UnitTestCase(id = "UTC384", method = "getMyTopicAndHistory", type = Type.NORMAL, precondition = "Sinh viên có đề tài và mốc thời hạn nộp đề cương đang OPEN", input = "semesterPublicId = null", returns = "StudentTopicOverviewResponse kèm đầy đủ thông tin deadlineName, deadlineStartDate, deadlineEndDate, deadlineActive=true, deadlineStatus=OPEN")
        void UTC384_getMyTopicAndHistory_withOpenDeadline_returnDeadlineInfo() {
                openConfirmationDeadline.setStatus(DeadlineStatus.IN_PROGRESS);

                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.of(stage1Topic));
                given(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(stage1Topic.getId()))
                                .willReturn(Collections.emptyList());

                StudentTopicOverviewResponse response = topicTitleService.getMyTopicAndHistory(null);

                assertThat(response).isNotNull();
                assertThat(response.getTopicPublicId()).isEqualTo(stage1Topic.getPublicId());
                assertThat(response.getDeadlineName()).isEqualTo("Chốt tên đề tài & nộp lại đề cương");
                assertThat(response.getDeadlineStartDate()).isEqualTo(openConfirmationDeadline.getStartDate());
                assertThat(response.getDeadlineEndDate()).isEqualTo(openConfirmationDeadline.getEndDate());
                assertThat(response.getDeadlineActive()).isTrue();
                assertThat(response.getDeadlineStatus()).isEqualTo("OPEN");
        }

        @Test
        @UnitTestCase(id = "UTC385", method = "getMyTopicAndHistory", type = Type.BOUNDARY, precondition = "Sinh viên chưa có đề tài trong học kỳ; mốc thời hạn đang ở trạng thái EXTENDED", input = "semesterPublicId = null", returns = "StudentTopicOverviewResponse với topicPublicId = null, histories rỗng, deadlineStatus = EXTENDED")
        void UTC385_getMyTopicAndHistory_noTopicWithExtendedDeadline_returnDeadlineOnly() {
                openConfirmationDeadline.setStatus(DeadlineStatus.EXTENDED);

                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.empty());

                StudentTopicOverviewResponse response = topicTitleService.getMyTopicAndHistory(null);

                assertThat(response).isNotNull();
                assertThat(response.getTopicPublicId()).isNull();
                assertThat(response.getHistories()).isEmpty();
                assertThat(response.getDeadlineName()).isEqualTo("Chốt tên đề tài & nộp lại đề cương");
                assertThat(response.getDeadlineActive()).isTrue();
                assertThat(response.getDeadlineStatus()).isEqualTo("EXTENDED");
        }

        // =========================================================
        // getRequestsForSupervisor (UTC346)
        // =========================================================

        @Test
        @UnitTestCase(id = "UTC346", method = "getRequestsForSupervisor", type = Type.NORMAL, precondition = "Giảng viên là GVHD chính của topic 1 (canReview=true) và GVHD phụ của topic 2 (canReview=false)", input = "semesterPublicId = null, status = PENDING", returns = "List<TopicTitleHistoryResponse> với đúng flag canReview theo từng đề tài")
        void UTC346_getRequestsForSupervisor_returnsListWithCorrectCanReview() {
                ThesisTopic topicMain = ThesisTopic.builder()
                                .id(1L)
                                .lecturer(mainTeacher)
                                .coLecturer(coTeacher)
                                .build();

                ThesisTopic topicCo = ThesisTopic.builder()
                                .id(2L)
                                .lecturer(coTeacher)
                                .coLecturer(mainTeacher)
                                .build();

                TopicTitleHistory h1 = TopicTitleHistory.builder()
                                .id(10L)
                                .thesisTopic(topicMain)
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                TopicTitleHistory h2 = TopicTitleHistory.builder()
                                .id(20L)
                                .thesisTopic(topicCo)
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(topicTitleHistoryRepository.findForAdvisorView(mainTeacher.getId(), ongoingSemester.getPublicId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(List.of(h1, h2));

                List<TopicTitleHistoryResponse> result = topicTitleService.getRequestsForSupervisor(null,
                                TopicTitleChangeStatus.PENDING);

                assertThat(result).hasSize(2);
                assertThat(result.get(0).getCanReview()).isTrue();
                assertThat(result.get(1).getCanReview()).isFalse();
        }

        // =========================================================
        // getTopicHistoryForSupervisor (UTC347 - UTC348)
        // =========================================================

        @Test
        @UnitTestCase(id = "UTC347", method = "getTopicHistoryForSupervisor", type = Type.ABNORMAL, precondition = "Giảng viên không phải là GVHD chính cũng không phải đồng GVHD của đề tài", input = "topicPublicId = stage1Topic.publicId", exception = "AppException: FORBIDDEN (\"Bạn không có quyền truy cập thông tin đề tài này\")")
        void UTC347_getTopicHistoryForSupervisor_notSupervisor_throwAppException() {
                Teacher stranger = Teacher.builder().id(999L).build();
                Account strangerAccount = Account.builder().id(9990L).email("stranger@tlu.edu.vn").status(true).build();

                given(authenticationService.getAccountInfo()).willReturn(strangerAccount);
                given(teacherService.findTeacherByEmail(strangerAccount.getEmail())).willReturn(Optional.of(stranger));
                given(thesisTopicRepository.findByPublicId(stage1Topic.getPublicId()))
                                .willReturn(Optional.of(stage1Topic));

                assertThatThrownBy(() -> topicTitleService.getTopicHistoryForSupervisor(stage1Topic.getPublicId()))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.FORBIDDEN);
        }

        @Test
        @UnitTestCase(id = "UTC348", method = "getTopicHistoryForSupervisor", type = Type.NORMAL, precondition = "Giảng viên là GVHD chính của đề tài có 2 bản ghi lịch sử", input = "topicPublicId = stage2Topic.publicId", returns = "List<TopicTitleHistoryResponse> gồm 2 phần tử với canReview=true")
        void UTC348_getTopicHistoryForSupervisor_mainSupervisor_returnList() {
                TopicTitleHistory h1 = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage2Topic)
                                .status(TopicTitleChangeStatus.APPROVED)
                                .build();
                TopicTitleHistory h2 = TopicTitleHistory.builder()
                                .id(2L)
                                .thesisTopic(stage2Topic)
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(thesisTopicRepository.findByPublicId(stage2Topic.getPublicId()))
                                .willReturn(Optional.of(stage2Topic));
                given(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(stage2Topic.getId()))
                                .willReturn(List.of(h1, h2));

                List<TopicTitleHistoryResponse> result = topicTitleService
                                .getTopicHistoryForSupervisor(stage2Topic.getPublicId());

                assertThat(result).hasSize(2);
                assertThat(result.get(0).getCanReview()).isTrue();
                assertThat(result.get(1).getCanReview()).isTrue();
        }

        // =========================================================
        // processExpiredTopicConfirmationDeadlines (UTC349 - UTC351)
        // =========================================================

        @Test
        @UnitTestCase(id = "UTC349", method = "processExpiredTopicConfirmationDeadlines", type = Type.NORMAL, precondition = "Hết hạn mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG nhưng đề tài có bản ghi PENDING (GVHD chưa kịp duyệt)", input = "Không có", returns = "void; job bỏ qua đề tài có PENDING, không phạt sinh viên")
        void UTC349_processExpiredTopicConfirmationDeadlines_pendingTopic_ignored() {
                openConfirmationDeadline.setEndDate(LocalDateTime.now().minusDays(1));

                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.findTopicIdsWithStatusInSemester(ongoingSemester.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(Set.of(stage1Topic.getId()));
                given(thesisTopicRepository.findStage1TopicsForConfirmationScan(ongoingSemester.getId()))
                                .willReturn(List.of(stage1Topic));

                topicTitleService.processExpiredTopicConfirmationDeadlines();

                assertThat(stage1Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
                assertThat(stage1Topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
                verify(thesisTopicRepository, never()).save(stage1Topic);
        }

        @Test
        @UnitTestCase(id = "UTC350", method = "processExpiredTopicConfirmationDeadlines", type = Type.NORMAL, precondition = "Hết hạn mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG, không có PENDING, đơn đăng ký GVHD vẫn có tên dự kiến", input = "Không có", returns = "void; KHÔNG dùng tên dự kiến, topic chuyển DISQUALIFIED do không chốt tên đúng hạn")
        void UTC350_processExpiredTopicConfirmationDeadlines_noPendingWithProvisional_disqualified() {
                openConfirmationDeadline.setEndDate(LocalDateTime.now().minusDays(1));
                AdvisorRegistration reg = AdvisorRegistration.builder()
                                .topicName("Tên dự kiến ban đầu")
                                .build();
                stage1Topic.setAdvisorRegistration(reg);

                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.findTopicIdsWithStatusInSemester(ongoingSemester.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(Collections.emptySet());
                given(thesisTopicRepository.findStage1TopicsForConfirmationScan(ongoingSemester.getId()))
                                .willReturn(List.of(stage1Topic));

                topicTitleService.processExpiredTopicConfirmationDeadlines();

                assertThat(stage1Topic.getName()).isNull();
                assertThat(stage1Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
                assertThat(stage1Topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
                assertThat(stage1Topic.getDisqualificationReason()).isEqualTo("Không chốt tên đề tài đúng hạn");
                verify(thesisTopicRepository).save(stage1Topic);
        }

        @Test
        @UnitTestCase(id = "UTC351", method = "processExpiredTopicConfirmationDeadlines", type = Type.NORMAL, precondition = "Hết hạn mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG, không có PENDING, KHÔNG có tên dự kiến", input = "Không có", returns = "void; topic chuyển DISQUALIFIED do không chốt tên đúng hạn")
        void UTC351_processExpiredTopicConfirmationDeadlines_noPending_noProvisional_disqualified() {
                openConfirmationDeadline.setEndDate(LocalDateTime.now().minusDays(1));
                stage1Topic.setAdvisorRegistration(null);

                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.findTopicIdsWithStatusInSemester(ongoingSemester.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(Collections.emptySet());
                given(thesisTopicRepository.findStage1TopicsForConfirmationScan(ongoingSemester.getId()))
                                .willReturn(List.of(stage1Topic));

                topicTitleService.processExpiredTopicConfirmationDeadlines();

                assertThat(stage1Topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
                assertThat(stage1Topic.getDisqualificationReason()).isEqualTo("Không chốt tên đề tài đúng hạn");
                verify(thesisTopicRepository).save(stage1Topic);
        }

}

        method="getMyTopicAndHistory",type=Type.BOUNDARY,precondition="Sinh viên chưa có đề tài trong học kỳ; mốc thời hạn đang ở trạng thái EXTENDED",input="semesterPublicId = null",returns="StudentTopicOverviewResponse với topicPublicId = null, histories rỗng, deadlineStatus = EXTENDED")

        void UTC385_getMyTopicAndHistory_noTopicWithExtendedDeadline_returnDeadlineOnly() {
                openConfirmationDeadline.setStatus(DeadlineStatus.EXTENDED);

                given(authenticationService.getAccountInfo()).willReturn(studentAccount);
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(),
                                ongoingSemester.getId()))
                                .willReturn(Optional.empty());

                StudentTopicOverviewResponse response = topicTitleService.getMyTopicAndHistory(null);

                assertThat(response).isNotNull();
                assertThat(response.getTopicPublicId()).isNull();
                assertThat(response.getHistories()).isEmpty();
                assertThat(response.getDeadlineName()).isEqualTo("Chốt tên đề tài & nộp lại đề cương");
                assertThat(response.getDeadlineActive()).isTrue();
                assertThat(response.getDeadlineStatus()).isEqualTo("EXTENDED");
        }

        // =========================================================
        // getRequestsForSupervisor (UTC346)
        // =========================================================

        @Test
        @UnitTestCase(id = "UTC346", method = "getRequestsForSupervisor", type = Type.NORMAL, precondition = "Giảng viên là GVHD chính của topic 1 (canReview=true) và GVHD phụ của topic 2 (canReview=false)", input = "semesterPublicId = null, status = PENDING", returns = "List<TopicTitleHistoryResponse> với đúng flag canReview theo từng đề tài")
        void UTC346_getRequestsForSupervisor_returnsListWithCorrectCanReview() {
                ThesisTopic topicMain = ThesisTopic.builder()
                                .id(1L)
                                .lecturer(mainTeacher)
                                .coLecturer(coTeacher)
                                .build();

                ThesisTopic topicCo = ThesisTopic.builder()
                                .id(2L)
                                .lecturer(coTeacher)
                                .coLecturer(mainTeacher)
                                .build();

                TopicTitleHistory h1 = TopicTitleHistory.builder()
                                .id(10L)
                                .thesisTopic(topicMain)
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                TopicTitleHistory h2 = TopicTitleHistory.builder()
                                .id(20L)
                                .thesisTopic(topicCo)
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(topicTitleHistoryRepository.findForAdvisorView(mainTeacher.getId(), ongoingSemester.getPublicId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(List.of(h1, h2));

                List<TopicTitleHistoryResponse> result = topicTitleService.getRequestsForSupervisor(null,
                                TopicTitleChangeStatus.PENDING);

                assertThat(result).hasSize(2);
                assertThat(result.get(0).getCanReview()).isTrue();
                assertThat(result.get(1).getCanReview()).isFalse();
        }

        // =========================================================
        // getTopicHistoryForSupervisor (UTC347 - UTC348)
        // =========================================================

        @Test
        @UnitTestCase(id = "UTC347", method = "getTopicHistoryForSupervisor", type = Type.ABNORMAL, precondition = "Giảng viên không phải là GVHD chính cũng không phải đồng GVHD của đề tài", input = "topicPublicId = stage1Topic.publicId", exception = "AppException: FORBIDDEN (\"Bạn không có quyền truy cập thông tin đề tài này\")")
        void UTC347_getTopicHistoryForSupervisor_notSupervisor_throwAppException() {
                Teacher stranger = Teacher.builder().id(999L).build();
                Account strangerAccount = Account.builder().id(9990L).email("stranger@tlu.edu.vn").status(true).build();

                given(authenticationService.getAccountInfo()).willReturn(strangerAccount);
                given(teacherService.findTeacherByEmail(strangerAccount.getEmail())).willReturn(Optional.of(stranger));
                given(thesisTopicRepository.findByPublicId(stage1Topic.getPublicId()))
                                .willReturn(Optional.of(stage1Topic));

                assertThatThrownBy(() -> topicTitleService.getTopicHistoryForSupervisor(stage1Topic.getPublicId()))
                                .isInstanceOf(AppException.class)
                                .extracting("errorCode")
                                .isEqualTo(ErrorCode.FORBIDDEN);
        }

        @Test
        @UnitTestCase(id = "UTC348", method = "getTopicHistoryForSupervisor", type = Type.NORMAL, precondition = "Giảng viên là GVHD chính của đề tài có 2 bản ghi lịch sử", input = "topicPublicId = stage2Topic.publicId", returns = "List<TopicTitleHistoryResponse> gồm 2 phần tử với canReview=true")
        void UTC348_getTopicHistoryForSupervisor_mainSupervisor_returnList() {
                TopicTitleHistory h1 = TopicTitleHistory.builder()
                                .id(1L)
                                .thesisTopic(stage2Topic)
                                .status(TopicTitleChangeStatus.APPROVED)
                                .build();
                TopicTitleHistory h2 = TopicTitleHistory.builder()
                                .id(2L)
                                .thesisTopic(stage2Topic)
                                .status(TopicTitleChangeStatus.PENDING)
                                .build();

                given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
                given(teacherService.findTeacherByEmail(teacherAccount.getEmail()))
                                .willReturn(Optional.of(mainTeacher));
                given(thesisTopicRepository.findByPublicId(stage2Topic.getPublicId()))
                                .willReturn(Optional.of(stage2Topic));
                given(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(stage2Topic.getId()))
                                .willReturn(List.of(h1, h2));

                List<TopicTitleHistoryResponse> result = topicTitleService
                                .getTopicHistoryForSupervisor(stage2Topic.getPublicId());

                assertThat(result).hasSize(2);
                assertThat(result.get(0).getCanReview()).isTrue();
                assertThat(result.get(1).getCanReview()).isTrue();
        }

        // =========================================================
        // processExpiredTopicConfirmationDeadlines (UTC349 - UTC351)
        // =========================================================

        @Test
        @UnitTestCase(id = "UTC349", method = "processExpiredTopicConfirmationDeadlines", type = Type.NORMAL, precondition = "Hết hạn mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG nhưng đề tài có bản ghi PENDING (GVHD chưa kịp duyệt)", input = "Không có", returns = "void; job bỏ qua đề tài có PENDING, không phạt sinh viên")
        void UTC349_processExpiredTopicConfirmationDeadlines_pendingTopic_ignored() {
                openConfirmationDeadline.setEndDate(LocalDateTime.now().minusDays(1));

                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.findTopicIdsWithStatusInSemester(ongoingSemester.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(Set.of(stage1Topic.getId()));
                given(thesisTopicRepository.findStage1TopicsForConfirmationScan(ongoingSemester.getId()))
                                .willReturn(List.of(stage1Topic));

                topicTitleService.processExpiredTopicConfirmationDeadlines();

                assertThat(stage1Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
                assertThat(stage1Topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
                verify(thesisTopicRepository, never()).save(stage1Topic);
        }

        @Test
        @UnitTestCase(id = "UTC350", method = "processExpiredTopicConfirmationDeadlines", type = Type.NORMAL, precondition = "Hết hạn mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG, không có PENDING, đơn đăng ký GVHD vẫn có tên dự kiến", input = "Không có", returns = "void; KHÔNG dùng tên dự kiến, topic chuyển DISQUALIFIED do không chốt tên đúng hạn")
        void UTC350_processExpiredTopicConfirmationDeadlines_noPendingWithProvisional_disqualified() {
                openConfirmationDeadline.setEndDate(LocalDateTime.now().minusDays(1));
                AdvisorRegistration reg = AdvisorRegistration.builder()
                                .topicName("Tên dự kiến ban đầu")
                                .build();
                stage1Topic.setAdvisorRegistration(reg);

                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.findTopicIdsWithStatusInSemester(ongoingSemester.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(Collections.emptySet());
                given(thesisTopicRepository.findStage1TopicsForConfirmationScan(ongoingSemester.getId()))
                                .willReturn(List.of(stage1Topic));

                topicTitleService.processExpiredTopicConfirmationDeadlines();

                assertThat(stage1Topic.getName()).isNull();
                assertThat(stage1Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
                assertThat(stage1Topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
                assertThat(stage1Topic.getDisqualificationReason()).isEqualTo("Không chốt tên đề tài đúng hạn");
                verify(thesisTopicRepository).save(stage1Topic);
        }

        @Test
        @UnitTestCase(id = "UTC351", method = "processExpiredTopicConfirmationDeadlines", type = Type.NORMAL, precondition = "Hết hạn mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG, không có PENDING, KHÔNG có tên dự kiến", input = "Không có", returns = "void; topic chuyển DISQUALIFIED do không chốt tên đúng hạn")
        void UTC351_processExpiredTopicConfirmationDeadlines_noPending_noProvisional_disqualified() {
                openConfirmationDeadline.setEndDate(LocalDateTime.now().minusDays(1));
                stage1Topic.setAdvisorRegistration(null);

                given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
                given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                                .willReturn(Optional.of(openConfirmationDeadline));
                given(topicTitleHistoryRepository.findTopicIdsWithStatusInSemester(ongoingSemester.getId(),
                                TopicTitleChangeStatus.PENDING))
                                .willReturn(Collections.emptySet());
                given(thesisTopicRepository.findStage1TopicsForConfirmationScan(ongoingSemester.getId()))
                                .willReturn(List.of(stage1Topic));

                topicTitleService.processExpiredTopicConfirmationDeadlines();

                assertThat(stage1Topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
                assertThat(stage1Topic.getDisqualificationReason()).isEqualTo("Không chốt tên đề tài đúng hạn");
                verify(thesisTopicRepository).save(stage1Topic);
        }
}
