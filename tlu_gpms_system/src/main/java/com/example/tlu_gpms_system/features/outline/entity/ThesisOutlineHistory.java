package com.example.tlu_gpms_system.features.outline.entity;

import com.example.tlu_gpms_system.common.entity.File;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity bảng "thesis_outline_history" lưu trữ lịch sử các lần nộp và nhận xét đề cương đồ án.
 * Nghiệp vụ: Sinh viên có thể nộp đề cương nhiều lần nếu còn hạn (version 1, 2, 3...),
 * lưu lại file của từng lần nộp và ý kiến nhận xét của GV ở từng lần nộp.
 */
@Table(
    name = "thesis_outline_history",
    indexes = {
        @Index(name = "idx_outline_history_outline", columnList = "thesis_outline_id"),
        @Index(name = "idx_outline_history_version", columnList = "thesis_outline_id, version")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ThesisOutlineHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Liên kết tới bản ghi đề cương chính
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "thesis_outline_id", nullable = false)
    ThesisOutline thesisOutline;

    // Số thứ tự phiên bản nộp (1, 2, 3...)
    @Column(name = "version", nullable = false)
    Integer version;

    // File tài liệu nộp tại phiên bản này
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "file_id", nullable = false)
    File file;

    // Ghi chú của sinh viên khi nộp lần này
    @Column(name = "submission_note", columnDefinition = "TEXT")
    String submissionNote;

    // Thời điểm sinh viên nộp lần này
    @Column(name = "submitted_at", nullable = false)
    LocalDateTime submittedAt;

    // Trạng thái của lần nộp này: SUBMITTED, UNDER_REVIEW, REQUEST_CHANGES, APPROVED, REJECTED
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    OutlineStatus status = OutlineStatus.SUBMITTED;

    // Giảng viên nhận xét ở lần nộp này
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    Teacher reviewer;

    // Ý kiến nhận xét / phản hồi của giảng viên ở lần nộp này
    @Column(name = "review_feedback", columnDefinition = "TEXT")
    String reviewFeedback;

    // Thời điểm giảng viên hoàn thành nhận xét ở lần nộp này
    @Column(name = "reviewed_at")
    LocalDateTime reviewedAt;

    @PrePersist
    protected void onCreate() {
        if (this.publicId == null) {
            this.publicId = UuidCreator.getTimeOrderedEpoch();
        }
        if (this.status == null) {
            this.status = OutlineStatus.SUBMITTED;
        }
    }
}

