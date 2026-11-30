package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseSessionRepository;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DefenseScheduleGuardServiceImplTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 11, 21, 8, 0);
    private static final LocalDateTime END = LocalDateTime.of(2026, 11, 21, 8, 45);

    @Mock DefenseAssignmentRepository assignmentRepository;
    @Mock DefenseSessionRepository sessionRepository;
    @Mock DefenseCouncilMemberRepository memberRepository;
    @Mock DeadlineCheckService deadlineCheckService;
    @Mock NotificationService notificationService;
    @InjectMocks DefenseScheduleGuardServiceImpl guardService;

    private DefenseCouncil council;
    private Account studentAccount;

    @BeforeEach
    void setUp() {
        council = DefenseCouncil.builder().id(1L).code("KTPM202601").location("301")
                .defenseStartTime(LocalDateTime.of(2026, 11, 21, 7, 0))
                .defenseEndTime(LocalDateTime.of(2026, 11, 23, 17, 0)).build();
        studentAccount = Account.builder().id(500L).firstName("Nguyễn Hoàng").lastName("An").build();
    }

    private DefenseAssignment assignment(Long id, DefenseStatus status, String room, boolean hasTime) {
        Student student = Student.builder().id(100L + id).studentCode("22511900" + id).account(studentAccount).build();
        return DefenseAssignment.builder().id(id).council(council)
                .thesisTopic(ThesisTopic.builder().id(200L + id).student(student).build())
                .defenseStatus(status).room(room)
                .defenseStartTime(hasTime ? START : null).defenseEndTime(hasTime ? END : null)
                .build();
    }

    @Test
    @UnitTestCase(id = "UTC001", method = "applyCouncilRoom", type = Type.NORMAL,
            precondition = "Council KTPM202601 changes its room to \"301\". Student 225119001 has a defense slot on 21/11/2026 08:00 - 08:45 in \"P.302 – Nhà C1\" (Đã xếp ca); student 225119002 is waiting for a slot; student 225119003 has finished the defense in \"P.302 – Nhà C1\"",
            input = "council = KTPM202601 with location \"301\"",
            returns = "The scheduled student and the waiting student get the room \"301\"; the finished student keeps \"P.302 – Nhà C1\"",
            log = "Student 225119001: \"Phòng bảo vệ đồ án của bạn đã đổi sang 301, thời gian giữ nguyên 08:00 21/11/2026 (Hội đồng KTPM202601).\"")
    void UTC001_applyCouncilRoom_scheduledAndWaiting_useNewRoom() {
        DefenseAssignment scheduled = assignment(1L, DefenseStatus.SCHEDULED, "P.302 – Nhà C1", true);
        DefenseAssignment waiting = assignment(2L, DefenseStatus.READY_FOR_DEFENSE, null, false);
        DefenseAssignment completed = assignment(3L, DefenseStatus.COMPLETED, "P.302 – Nhà C1", true);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(scheduled, waiting, completed));

        guardService.applyCouncilRoom(council);

        assertThat(scheduled.getRoom()).isEqualTo("301");
        assertThat(waiting.getRoom()).isEqualTo("301");
        assertThat(completed.getRoom()).isEqualTo("P.302 – Nhà C1");
        verify(assignmentRepository, never()).save(completed);
        verify(notificationService).pushNotification(
                eq("Phòng bảo vệ đồ án của bạn đã đổi sang 301, thời gian giữ nguyên 08:00 21/11/2026 (Hội đồng KTPM202601)."),
                eq(studentAccount));
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "applyCouncilRoom", type = Type.ABNORMAL,
            precondition = "Council KTPM202601 changes its room to \"301\". Its student 225119001 has a defense slot on 21/11/2026 08:00 - 08:45; council KTPM202602 already has a slot in room \"301\" at an overlapping time",
            input = "council = KTPM202601 with location \"301\"",
            exception = "Phòng 301 đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 21/11/2026 - 09:15 21/11/2026)")
    void UTC002_applyCouncilRoom_roomTakenByOtherCouncil_throwAppException() {
        DefenseAssignment scheduled = assignment(1L, DefenseStatus.SCHEDULED, "P.302 – Nhà C1", true);
        DefenseCouncil other = DefenseCouncil.builder().id(2L).code("KTPM202602").build();
        DefenseAssignment otherSlot = DefenseAssignment.builder().id(9L).council(other).room(" 301 ")
                .defenseStartTime(LocalDateTime.of(2026, 11, 21, 8, 30))
                .defenseEndTime(LocalDateTime.of(2026, 11, 21, 9, 15)).build();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(scheduled));
        given(assignmentRepository.findOverlapsInOtherCouncils(1L, START, END)).willReturn(List.of(otherSlot));

        assertThatThrownBy(() -> guardService.applyCouncilRoom(council))
                .isInstanceOf(AppException.class)
                .hasMessage("Phòng 301 đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 21/11/2026 - 09:15 21/11/2026)")
                .extracting("errorCode").isEqualTo(ErrorCode.DEFENSE_SLOT_ROOM_CONFLICT);
        verify(assignmentRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "applyCouncilRoom", type = Type.BOUNDARY,
            precondition = "Council KTPM202601 clears its room (blank). Student 225119001 has a defense slot in \"P.302 – Nhà C1\"; student 225119002 is waiting for a slot in \"P.302 – Nhà C1\"",
            input = "council = KTPM202601 with location \"\"",
            returns = "The scheduled slot keeps \"P.302 – Nhà C1\" (a scheduled slot must have a room); the waiting student follows the blank room; nobody is notified")
    void UTC003_applyCouncilRoom_blankRoom_keepScheduledRoom() {
        council.setLocation("");
        DefenseAssignment scheduled = assignment(1L, DefenseStatus.SCHEDULED, "P.302 – Nhà C1", true);
        DefenseAssignment waiting = assignment(2L, DefenseStatus.READY_FOR_DEFENSE, "P.302 – Nhà C1", false);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(scheduled, waiting));

        guardService.applyCouncilRoom(council);

        assertThat(scheduled.getRoom()).isEqualTo("P.302 – Nhà C1");
        assertThat(waiting.getRoom()).isEmpty();
        verify(notificationService, never()).pushNotification(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "applyCouncilRoom", type = Type.BOUNDARY,
            precondition = "Council KTPM202601 changes its room to \"301\". Student 225119001 has a defense slot already in room \" 301 \" (same room written with spaces)",
            input = "council = KTPM202601 with location \"301\"",
            returns = "The slot is already in the same room: nothing is saved and the student is not notified")
    void UTC004_applyCouncilRoom_sameRoom_noChange() {
        DefenseAssignment scheduled = assignment(1L, DefenseStatus.SCHEDULED, " 301 ", true);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(scheduled));

        guardService.applyCouncilRoom(council);

        verify(assignmentRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }
}
