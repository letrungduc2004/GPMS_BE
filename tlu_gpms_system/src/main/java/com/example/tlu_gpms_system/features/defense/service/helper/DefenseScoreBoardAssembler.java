package com.example.tlu_gpms_system.features.defense.service.helper;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreEntryResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.defense.enums.ScoreEntryStatus;
import com.example.tlu_gpms_system.features.score_config.constant.ScoreConstants;
import com.example.tlu_gpms_system.features.score_config.entity.enums.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.score_config.entity.evaluate.EvaluationSheet;

import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Dựng DefenseScoreBoardResponse từ DefenseScoreSnapshot theo quy tắc xem điểm (Bước 14 – Pha 1c):
 * - fullView (Chủ tịch, Thư ký, TBM, ADMIN): thấy điểm mọi phiếu đã SUBMITTED.
 * - Không fullView (Ủy viên / topic chung): chỉ thấy điểm của chính mình + trạng thái người khác;
 *   đủ 5/5 phiếu Hội đồng SUBMITTED thì thấy toàn bộ.
 * - Phiếu DRAFT chỉ hiện trạng thái, không hiện điểm.
 */
public final class DefenseScoreBoardAssembler {

    private DefenseScoreBoardAssembler() {
    }

    /**
     * @param viewerTeacherId giảng viên đang xem (null: bản tin chung, không có "phiếu của tôi")
     */
    public static DefenseScoreBoardResponse toResponse(DefenseScoreSnapshot snapshot, Long viewerTeacherId,
                                                       boolean fullView, long version) {
        boolean showAll = fullView || snapshot.allCouncilSubmitted();
        DefenseScoreCalculator.Outcome outcome = snapshot.outcome();

        DefenseScoreEntryResponse advisor = snapshot.advisorTeacher() == null ? null
                : entry(snapshot, snapshot.advisorTeacher(), snapshot.advisorSheet(), viewerTeacherId, showAll)
                        .build();

        List<DefenseScoreEntryResponse> examiners = snapshot.examiners().stream()
                .map(ea -> examinerEntry(snapshot, ea, viewerTeacherId, showAll))
                .toList();

        List<DefenseScoreEntryResponse> council = snapshot.members().stream()
                .map(m -> memberEntry(snapshot, m, viewerTeacherId, showAll))
                .toList();

        return DefenseScoreBoardResponse.builder()
                .defenseAssignmentPublicId(snapshot.assignment().getPublicId())
                .version(version)
                .updatedAt(LocalDateTime.now())
                .defenseStatus(snapshot.assignment().getDefenseStatus())
                .advisor(advisor)
                .examiners(examiners)
                .council(council)
                .submittedCouncilCount(snapshot.submittedCouncilCount())
                .councilScore(showAll ? outcome.councilScore() : null)
                .finalScore(showAll ? outcome.finalScore() : null)
                .result(showAll ? outcome.result() : null)
                .allInvalidGroup(showAll ? outcome.allInvalidGroup() : null)
                .scoreHidden(!showAll)
                .build();
    }

    private static DefenseScoreEntryResponse examinerEntry(DefenseScoreSnapshot snapshot, ExaminerAssignment ea,
                                                           Long viewerTeacherId, boolean showAll) {
        Teacher teacher = ea.getCouncilMember().getTeacher();
        return entry(snapshot, teacher, snapshot.examinerSheetByTeacherId().get(teacher.getId()), viewerTeacherId, showAll)
                .order(ea.getExaminerOrder())
                .build();
    }

    private static DefenseScoreEntryResponse memberEntry(DefenseScoreSnapshot snapshot, DefenseCouncilMember m,
                                                         Long viewerTeacherId, boolean showAll) {
        Teacher teacher = m.getTeacher();
        return entry(snapshot, teacher, snapshot.councilSheetByTeacherId().get(teacher.getId()), viewerTeacherId, showAll)
                .role(m.getRole())
                .build();
    }

    private static DefenseScoreEntryResponse.DefenseScoreEntryResponseBuilder entry(
            DefenseScoreSnapshot snapshot, Teacher teacher, EvaluationSheet sheet, Long viewerTeacherId, boolean showAll) {
        boolean mine = viewerTeacherId != null && viewerTeacherId.equals(teacher.getId());
        boolean visible = showAll || mine;
        boolean submitted = sheet != null && sheet.getStatus() == EvaluationSheetStatus.SUBMITTED;

        DefenseScoreEntryResponse.DefenseScoreEntryResponseBuilder b = DefenseScoreEntryResponse.builder()
                .teacherName(fullName(teacher.getAccount()))
                .status(sheet == null ? ScoreEntryStatus.NOT_STARTED
                        : submitted ? ScoreEntryStatus.SUBMITTED : ScoreEntryStatus.DRAFT)
                .mine(viewerTeacherId != null ? mine : null);
        if (submitted && visible) {
            b.score(ScoreConstants.round1(sheet.getTotalScore()));
        }
        // Kết quả xét điểm không hợp lệ chỉ hiện khi người xem được thấy toàn bộ (tránh lộ điểm người khác qua độ lệch)
        if (submitted && showAll) {
            DefenseScoreCalculator.ScoreCheck check = snapshot.checkBySheetId().get(sheet.getId());
            if (check != null && check.valid() != null) {
                b.validForFinal(check.valid())
                        .deviation(check.deviation().setScale(2, RoundingMode.HALF_UP));
                if (!check.valid()) {
                    DefenseScoreGroup group = snapshot.groupBySheetId().get(sheet.getId());
                    b.invalidStep(group);
                }
            }
        }
        return b;
    }

    private static String fullName(Account account) {
        if (account == null) {
            return "";
        }
        String first = account.getFirstName() != null ? account.getFirstName() : "";
        String last = account.getLastName() != null ? account.getLastName() : "";
        return (first + " " + last).trim();
    }
}
