package com.example.tlu_gpms_system.features.notification.repository;

import com.example.tlu_gpms_system.features.notification.dto.response.DeadlineReminderTarget;
import com.example.tlu_gpms_system.features.notification.entity.DeadlineReminderLog;
import com.example.tlu_gpms_system.features.notification.enums.DeadlineReminderType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Repository
public interface DeadlineReminderLogRepository extends JpaRepository<DeadlineReminderLog, Long> {

    // =========================================================================
    // LỊCH SỬ NHẮC (chống gửi trùng)
    // =========================================================================

    // Tài khoản đã được nhắc loại này của mốc (không xét giờ kết thúc): dùng cho nhắc sinh viên, mỗi mốc 1 lần
    @Query("""
            SELECT l.account.id FROM DeadlineReminderLog l
            WHERE l.semesterDeadline.id = :deadlineId
              AND l.reminderType = :type
            """)
    Set<Long> findRemindedAccountIds(@Param("deadlineId") Long deadlineId,
                                     @Param("type") DeadlineReminderType type);

    // Tài khoản đã được nhắc loại này của mốc với đúng giờ kết thúc: dùng cho nhắc giảng viên, mỗi endDate 1 lần
    @Query("""
            SELECT l.account.id FROM DeadlineReminderLog l
            WHERE l.semesterDeadline.id = :deadlineId
              AND l.reminderType = :type
              AND l.deadlineEndDate = :endDate
            """)
    Set<Long> findRemindedAccountIdsForEndDate(@Param("deadlineId") Long deadlineId,
                                               @Param("type") DeadlineReminderType type,
                                               @Param("endDate") LocalDateTime endDate);

    // =========================================================================
    // ĐỐI TƯỢNG CẦN NHẮC (JOIN sang feature khác, CHỈ ĐỌC)
    // =========================================================================

    // Sinh viên chưa nộp đề cương hoặc đang phải nộp lại bản chỉnh sửa (REQUEST_CHANGES)
    // Cùng phạm vi với job quét hạn nộp đề cương: đề tài IN_PROGRESS ở STAGE_1 / STAGE_2
    @Query("""
            SELECT new com.example.tlu_gpms_system.features.notification.dto.response.DeadlineReminderTarget(
                sa, s.studentCode, sa.firstName, sa.lastName, t.name)
            FROM ThesisTopic t
            JOIN t.student s
            JOIN s.account sa
            LEFT JOIN ThesisOutline o ON o.thesisTopic = t
            WHERE t.semester.id = :semesterId
              AND t.status = com.example.tlu_gpms_system.features.outline.enums.TopicStatus.IN_PROGRESS
              AND t.currentStage IN (
                  com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_1_ADVISOR_ASSIGNED,
                  com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_2_TOPIC_CONFIRMED)
              AND (o.id IS NULL OR o.status IS NULL
                   OR o.status = com.example.tlu_gpms_system.features.outline.enums.OutlineStatus.REQUEST_CHANGES)
            """)
    List<DeadlineReminderTarget> findStudentsMissingOutline(@Param("semesterId") Long semesterId);

    // Sinh viên chưa nộp báo cáo final hoặc đang phải nộp lại bản chỉnh sửa (REQUEST_CHANGES)
    // Cùng phạm vi với job quét hạn nộp báo cáo final: đề tài IN_PROGRESS ở STAGE_3
    @Query("""
            SELECT new com.example.tlu_gpms_system.features.notification.dto.response.DeadlineReminderTarget(
                sa, s.studentCode, sa.firstName, sa.lastName, t.name)
            FROM ThesisTopic t
            JOIN t.student s
            JOIN s.account sa
            LEFT JOIN ThesisFinalReport r ON r.thesisTopic = t
            WHERE t.semester.id = :semesterId
              AND t.status = com.example.tlu_gpms_system.features.outline.enums.TopicStatus.IN_PROGRESS
              AND t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_3_OUTLINE_APPROVED
              AND (r.id IS NULL OR r.status IS NULL
                   OR r.status = com.example.tlu_gpms_system.features.report.entity.FinalReportStatus.REQUEST_CHANGES)
            """)
    List<DeadlineReminderTarget> findStudentsMissingFinalReport(@Param("semesterId") Long semesterId);

    // Đề cương sinh viên đã nộp (PENDING) mà giáo viên nhận xét chưa duyệt; người nhận là giáo viên nhận xét
    @Query("""
            SELECT new com.example.tlu_gpms_system.features.notification.dto.response.DeadlineReminderTarget(
                ra, s.studentCode, sa.firstName, sa.lastName, t.name)
            FROM ThesisOutline o
            JOIN o.reviewer rv
            JOIN rv.account ra
            JOIN o.thesisTopic t
            JOIN t.student s
            JOIN s.account sa
            WHERE t.semester.id = :semesterId
              AND t.status = com.example.tlu_gpms_system.features.outline.enums.TopicStatus.IN_PROGRESS
              AND o.status = com.example.tlu_gpms_system.features.outline.enums.OutlineStatus.PENDING
            ORDER BY s.studentCode
            """)
    List<DeadlineReminderTarget> findPendingOutlinesByCommentingLecturer(@Param("semesterId") Long semesterId);

    // Báo cáo final sinh viên đã nộp (PENDING) mà GVHD chính chưa thẩm định; người nhận là GVHD chính
    @Query("""
            SELECT new com.example.tlu_gpms_system.features.notification.dto.response.DeadlineReminderTarget(
                la, s.studentCode, sa.firstName, sa.lastName, t.name)
            FROM ThesisFinalReport r
            JOIN r.thesisTopic t
            JOIN t.lecturer l
            JOIN l.account la
            JOIN t.student s
            JOIN s.account sa
            WHERE t.semester.id = :semesterId
              AND t.status = com.example.tlu_gpms_system.features.outline.enums.TopicStatus.IN_PROGRESS
              AND t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_3_OUTLINE_APPROVED
              AND r.status = com.example.tlu_gpms_system.features.report.entity.FinalReportStatus.PENDING
            ORDER BY s.studentCode
            """)
    List<DeadlineReminderTarget> findPendingFinalReportsBySupervisor(@Param("semesterId") Long semesterId);
}
