package com.example.tlu_gpms_system.features.report.entity;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity bảng "progress_reports" quản lý việc GVHD cập nhật, theo dõi định kỳ tiến độ thực hiện đồ án của sinh viên.
 */
@Table(
    name = "progress_reports",
    indexes = {
        @Index(name = "idx_progress_report_topic", columnList = "topic_id"),
        @Index(name = "idx_progress_report_supervisor", columnList = "supervisor_id")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ProgressReport {

    // Khóa chính tự tăng (progress_id)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "progress_id")
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Đề tài đồ án đang theo dõi tiến độ
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "topic_id", nullable = false)
    ThesisTopic topic;

    // Giảng viên hướng dẫn ghi nhận tiến độ
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supervisor_id", nullable = false)
    Teacher supervisor;

    // Nội dung đánh giá / nhận xét tiến độ thực hiện của sinh viên
    @Column(name = "supervisor_report", columnDefinition = "TEXT")
    String supervisorReport;

    // Đường dẫn / URL file đính kèm minh chứng tiến độ
    @Column(name = "attachment_url", length = 500)
    String attachmentUrl;

    // Thời điểm tạo báo cáo tiến độ
    @Column(name = "created_at")
    LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.publicId == null) {
            this.publicId = UuidCreator.getTimeOrderedEpoch();
        }
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
