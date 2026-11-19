package com.example.tlu_gpms_system.features.defense.service.helper;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.score_config.entity.evaluate.EvaluationSheet;

import java.util.List;
import java.util.Map;

/**
 * Toàn bộ dữ liệu điểm bảo vệ của 1 sinh viên tại một thời điểm + kết quả xét Pha 1b.
 * Value object nội bộ (không qua Jackson), tạo bởi DefenseScoreSnapshotService, dùng cho:
 * chấm phiếu Hội đồng, "Hoàn tất bảo vệ" và bảng điểm realtime.
 *
 * @param members              5 thành viên Hội đồng, sắp theo Chủ tịch -> Thư ký -> Ủy viên
 * @param examiners            2 suất phản biện, sắp theo thứ tự GVPB 1, 2
 * @param councilSheetByTeacherId  phiếu COUNCIL (mọi trạng thái) của thành viên hiện tại, khóa theo teacherId
 * @param examinerSheetByTeacherId phiếu EXAMINER (mọi trạng thái) của 2 GVPB, khóa theo teacherId
 * @param checkBySheetId       kết quả xét từng phiếu đã đưa vào tính (chỉ phiếu SUBMITTED)
 * @param groupBySheetId       nhóm (Bước 1/2/3) của từng phiếu đã đưa vào tính
 */
public record DefenseScoreSnapshot(DefenseAssignment assignment,
                                   Teacher advisorTeacher,
                                   EvaluationSheet advisorSheet,
                                   List<ExaminerAssignment> examiners,
                                   Map<Long, EvaluationSheet> examinerSheetByTeacherId,
                                   List<DefenseCouncilMember> members,
                                   Map<Long, EvaluationSheet> councilSheetByTeacherId,
                                   int submittedCouncilCount,
                                   DefenseScoreCalculator.Outcome outcome,
                                   Map<Long, DefenseScoreCalculator.ScoreCheck> checkBySheetId,
                                   Map<Long, DefenseScoreGroup> groupBySheetId) {

    // Đủ 5/5 thành viên Hội đồng đã nộp phiếu
    public boolean allCouncilSubmitted() {
        return members.size() == DefenseScoreCalculator.COUNCIL_COUNT
                && submittedCouncilCount == DefenseScoreCalculator.COUNCIL_COUNT;
    }
}
