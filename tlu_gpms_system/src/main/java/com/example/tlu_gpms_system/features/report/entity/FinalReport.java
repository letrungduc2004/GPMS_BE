package com.example.tlu_gpms_system.features.report.entity;

import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity bảng "final_reports" quản lý việc sinh viên nộp báo cáo cuối kỳ,
 * GVHD tải về và nộp lại file nhận xét / chấm điểm.
 */
@Table(
        name = "final_reports",
        indexes = {
                @Index(name = "idx_final_report_topic", columnList = "topic_id"),
                @Index(name = "idx_final_report_student", columnList = "student_id"),
                @Index(name = "idx_final_report_status", columnList = "status")
        }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FinalReport {

    // Khóa chính tự tăng (final_report_id)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "final_report_id")
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Đề tài tốt nghiệp gắn liền với báo cáo cuối kỳ
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "topic_id", nullable = false)
    ThesisTopic topic;

    // Sinh viên nộp báo cáo cuối kỳ
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    Student student;

    // Đường dẫn / URL file báo cáo cuối kỳ do sinh viên nộp
    @Column(name = "submission_file_url", length = 500)
    String submissionFileUrl;

    // Thời điểm sinh viên nộp báo cáo
    @Column(name = "submitted_at")
    LocalDateTime submittedAt;

    // Thời điểm GVHD tải file báo cáo về xem xét
    @Column(name = "downloaded_by_supervisor_at")
    LocalDateTime downloadedBySupervisorAt;

    // Đường dẫn / URL file nhận xét / chấm điểm do GVHD tải lên
    @Column(name = "feedback_file_url", length = 500)
    String feedbackFileUrl;

    // Thời điểm GVHD hoàn thành nộp nhận xét / đánh giá
    @Column(name = "feedback_submitted_at")
    LocalDateTime feedbackSubmittedAt;

    // Trạng thái của báo cáo cuối kỳ: SUBMITTED, UNDER_REVIEW, REQUEST_CHANGES, APPROVED, REJECTED
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", length = 50)
    @Builder.Default
    FinalReportStatus status = FinalReportStatus.PENDING;

    @PrePersist
    protected void onCreate() {
        if (this.publicId == null) {
            this.publicId = UuidCreator.getTimeOrderedEpoch();
        }
        if (this.submittedAt == null) {
            this.submittedAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = FinalReportStatus.PENDING;
        }
    }
}
