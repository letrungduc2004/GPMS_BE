package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.ExaminerAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreSnapshotService;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreCalculator;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreCalculator.ScoreCheck;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreSnapshot;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.score_config.entity.enums.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.score_config.entity.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.entity.evaluate.EvaluationSheet;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationSheetService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

// Chỉ được gọi nội bộ từ Service khác của feature defense, nên không đặt @PreAuthorize.
@Service
@RequiredArgsConstructor
public class DefenseScoreSnapshotServiceImpl implements DefenseScoreSnapshotService {

    private final DefenseCouncilMemberRepository memberRepository;
    private final ExaminerAssignmentRepository examinerAssignmentRepository;
    private final EvaluationSheetService evaluationSheetService;

    @Override
    @Transactional(readOnly = true)
    public DefenseScoreSnapshot load(DefenseAssignment assignment) {
        ThesisTopic topic = assignment.getThesisTopic();
        List<Long> topicIds = List.of(topic.getId());

        // Thành viên Hội đồng: Chủ tịch -> Thư ký -> Ủy viên
        List<DefenseCouncilMember> members = new ArrayList<>(
                memberRepository.findAllByCouncilIdWithTeacherDetails(assignment.getCouncil().getId()));
        members.sort(Comparator.comparing((DefenseCouncilMember m) -> m.getRole().ordinal())
                .thenComparing(DefenseCouncilMember::getId));
        List<ExaminerAssignment> examiners =
                examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(assignment.getId());

        Map<Long, EvaluationSheet> councilSheets = byEvaluator(
                evaluationSheetService.findSheetsByTopicIds(topicIds, EvaluationType.COUNCIL));
        Map<Long, EvaluationSheet> examinerSheets = byEvaluator(
                evaluationSheetService.findSheetsByTopicIds(topicIds, EvaluationType.EXAMINER));
        Teacher advisorTeacher = topic.getLecturer();
        EvaluationSheet advisorSheet = advisorTeacher == null ? null
                : byEvaluator(evaluationSheetService.findSheetsByTopicIds(topicIds, EvaluationType.ADVISOR))
                        .get(advisorTeacher.getId());

        // Chỉ giữ phiếu của thành viên / GVPB hiện tại (người bị thay không còn được tính)
        Map<Long, EvaluationSheet> memberSheets = new HashMap<>();
        List<EvaluationSheet> submittedCouncil = new ArrayList<>();
        for (DefenseCouncilMember m : members) {
            EvaluationSheet sheet = councilSheets.get(m.getTeacher().getId());
            if (sheet != null) {
                memberSheets.put(m.getTeacher().getId(), sheet);
                if (isSubmitted(sheet)) {
                    submittedCouncil.add(sheet);
                }
            }
        }
        Map<Long, EvaluationSheet> slotSheets = new HashMap<>();
        List<EvaluationSheet> examinerInput = new ArrayList<>();
        for (ExaminerAssignment ea : examiners) {
            Long teacherId = ea.getCouncilMember().getTeacher().getId();
            EvaluationSheet sheet = examinerSheets.get(teacherId);
            if (sheet != null) {
                slotSheets.put(teacherId, sheet);
            }
            examinerInput.add(isSubmitted(sheet) ? sheet : null);
        }
        EvaluationSheet advisorInput = isSubmitted(advisorSheet) ? advisorSheet : null;

        DefenseScoreCalculator.Outcome outcome = DefenseScoreCalculator.calculate(
                advisorInput != null ? advisorInput.getTotalScore() : null,
                examinerInput.stream().map(s -> s != null ? s.getTotalScore() : null).toList(),
                submittedCouncil.stream().map(EvaluationSheet::getTotalScore).toList());

        // Ghép kết quả xét về từng phiếu (thứ tự kết quả giữ đúng thứ tự đầu vào)
        Map<Long, ScoreCheck> checkBySheetId = new HashMap<>();
        Map<Long, DefenseScoreGroup> groupBySheetId = new HashMap<>();
        if (outcome.complete()) {
            for (int i = 0; i < submittedCouncil.size(); i++) {
                put(checkBySheetId, groupBySheetId, submittedCouncil.get(i), outcome.council().get(i), DefenseScoreGroup.COUNCIL);
            }
            for (int i = 0; i < examinerInput.size(); i++) {
                put(checkBySheetId, groupBySheetId, examinerInput.get(i), outcome.examiners().get(i), DefenseScoreGroup.EXAMINER);
            }
            put(checkBySheetId, groupBySheetId, advisorInput, outcome.advisor(), DefenseScoreGroup.ADVISOR);
        }

        return new DefenseScoreSnapshot(assignment, advisorTeacher, advisorSheet, examiners, slotSheets,
                members, memberSheets, submittedCouncil.size(), outcome, checkBySheetId, groupBySheetId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DefenseScoreSnapshot recalculate(DefenseAssignment assignment) {
        DefenseScoreSnapshot snapshot = load(assignment);
        ThesisTopic topic = assignment.getThesisTopic();
        DefenseScoreCalculator.Outcome outcome = snapshot.outcome();

        if (outcome.complete()) {
            for (Map.Entry<Long, ScoreCheck> e : snapshot.checkBySheetId().entrySet()) {
                evaluationSheetService.updateSheetValidity(e.getKey(), e.getValue().valid(), e.getValue().deviation());
            }
        } else {
            evaluationSheetService.clearSheetValidity(topic.getId());
        }
        evaluationSheetService.updateDefenseResult(topic, outcome.councilScore(), outcome.finalScore());
        return snapshot;
    }

    private void put(Map<Long, ScoreCheck> checks, Map<Long, DefenseScoreGroup> groups,
                     EvaluationSheet sheet, ScoreCheck check, DefenseScoreGroup group) {
        if (sheet != null && check != null) {
            checks.put(sheet.getId(), check);
            groups.put(sheet.getId(), group);
        }
    }

    private boolean isSubmitted(EvaluationSheet sheet) {
        return sheet != null && sheet.getStatus() == EvaluationSheetStatus.SUBMITTED && sheet.getTotalScore() != null;
    }

    private Map<Long, EvaluationSheet> byEvaluator(List<EvaluationSheet> sheets) {
        Map<Long, EvaluationSheet> map = new HashMap<>();
        for (EvaluationSheet s : sheets) {
            map.put(s.getEvaluator().getId(), s);
        }
        return map;
    }
}
