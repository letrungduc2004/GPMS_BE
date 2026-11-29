package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreBoardResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.enums.ScoreBoardAccess;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.service.CouncilPermissionService;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreSnapshotService;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreSnapshot;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DefenseScoreBoardServiceImplTest {

    private static final String PRECONDITION = "The viewer is the chairperson of the council (may see all council "
            + "scores) and is also one of the two reviewers of the student. The supervisor has submitted a score of 8.0. ";

    @Mock DefenseAssignmentRepository assignmentRepository;
    @Mock DefenseCouncilMemberRepository memberRepository;
    @Mock AccountQueryService accountQueryService;
    @Mock AuthenticationService authenticationService;
    @Mock CouncilPermissionService councilPermissionService;
    @Mock DefenseScoreSnapshotService scoreSnapshotService;
    @InjectMocks DefenseScoreBoardServiceImpl service;

    private Teacher me;
    private Teacher advisor;
    private DefenseCouncil council;
    private DefenseCouncilMember myMembership;
    private DefenseAssignment assignment;

    @BeforeEach
    void setUp() {
        Account account = Account.builder().id(70L).firstName("Nguyễn Văn").lastName("Hùng").build();
        me = Teacher.builder().id(7L).account(account).build();
        advisor = Teacher.builder().id(8L)
                .account(Account.builder().id(80L).firstName("Đỗ").lastName("Cường").build()).build();
        council = DefenseCouncil.builder().id(1L).code("HD01").semester(Semester.builder().id(5L).build()).build();
        myMembership = DefenseCouncilMember.builder().council(council).teacher(me)
                .role(CouncilMemberRole.CHAIRPERSON).build();
        assignment = DefenseAssignment.builder().id(100L).council(council)
                .defenseStatus(DefenseStatus.ASSIGNED_TO_COUNCIL).build();

        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        given(authenticationService.getAccountInfo()).willReturn(account);
        given(accountQueryService.findTeacherByAccountId(70L)).willReturn(Optional.of(me));
        given(memberRepository.findMembership(1L, 5L, 7L)).willReturn(Optional.of(myMembership));
        given(councilPermissionService.hasPermission(myMembership, CouncilPermissionService.VIEW_COUNCIL_FINAL_SCORES))
                .willReturn(true);
    }

    private EvaluationSheet sheet(Teacher teacher, EvaluationSheetStatus status, String total) {
        return EvaluationSheet.builder().evaluator(teacher).status(status).totalScore(new BigDecimal(total)).build();
    }

    private void stubSnapshot(EvaluationSheetStatus myReviewStatus) {
        ExaminerAssignment mine = ExaminerAssignment.builder().councilMember(myMembership).examinerOrder(1).build();
        given(scoreSnapshotService.load(assignment)).willReturn(new DefenseScoreSnapshot(assignment,
                List.of(advisor), Map.of(8L, sheet(advisor, EvaluationSheetStatus.SUBMITTED, "8.00000")),
                List.of(mine), Map.of(7L, sheet(me, myReviewStatus, "7.00000")),
                List.of(), Map.of(), 0, null, Map.of(), Map.of()));
    }

    @Test
    @UnitTestCase(id = "UTC001", method = "getScoreBoard", type = Type.ABNORMAL,
            precondition = PRECONDITION + "The viewer's review sheet is still a draft",
            input = "defenseAssignmentPublicId = that student",
            returns = "The supervision score and the totals are hidden although the viewer is the chairperson")
    void UTC001_getScoreBoard_pendingReviewer_hideAdvisorScore() {
        stubSnapshot(EvaluationSheetStatus.DRAFT);

        DefenseScoreBoardResponse board = service.getScoreBoard(assignment.getPublicId());

        assertThat(board.getAdvisor().getScore()).isNull();
        assertThat(board.getFinalScore()).isNull();
        assertThat(board.isScoreHidden()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "resolveAccess", type = Type.ABNORMAL,
            precondition = PRECONDITION + "The viewer's review sheet is still a draft",
            input = "subscribe to the full live score board of that student",
            returns = "Only limited access, so the full live board is not available")
    void UTC002_resolveAccess_pendingReviewer_limited() {
        stubSnapshot(EvaluationSheetStatus.DRAFT);

        assertThat(service.resolveAccess(assignment.getPublicId())).isEqualTo(ScoreBoardAccess.LIMITED);
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "resolveAccess", type = Type.NORMAL,
            precondition = PRECONDITION + "The viewer has submitted the review sheet",
            input = "subscribe to the full live score board of that student",
            returns = "Full access as chairperson")
    void UTC003_resolveAccess_submittedReviewer_full() {
        stubSnapshot(EvaluationSheetStatus.SUBMITTED);

        assertThat(service.resolveAccess(assignment.getPublicId())).isEqualTo(ScoreBoardAccess.FULL);
    }
}
