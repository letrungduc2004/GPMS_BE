package com.example.tlu_gpms_system.features.outline.entity;

import com.example.tlu_gpms_system.common.entity.File;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.semester.entity.Deadline;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Entity bảng "thesis_outline" lưu trữ thông tin đề cương đồ án tốt nghiệp của sinh viên.
 * Quản lý vòng đời đề cương: Giảng viên nhận xét (do TBM phân công, BR-05: khác GVHD),
 * đợt hạn nộp (Deadline), file đề cương phiên bản mới nhất, ý kiến nhận xét và trạng thái phê duyệt.
 */
@Table(
    name = "thesis_outline",
    indexes = {
        @Index(name = "idx_outline_topic", columnList = "thesis_topic_id"),
        @Index(name = "idx_outline_reviewer", columnList = "reviewer_id"),
        @Index(name = "idx_outline_deadline", columnList = "deadline_id"),
        @Index(name = "idx_outline_status", columnList = "status")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ThesisOutline {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Đề tài tốt nghiệp chính thức gắn liền với đề cương
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "thesis_topic_id", nullable = false, unique = true)
    ThesisTopic thesisTopic;

    // Giảng viên nhận xét đề cương (do Trưởng bộ môn phân công, khác GVHD theo BR-05)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    Teacher reviewer;

    // Đợt hạn chót nộp đề cương trong học kỳ
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deadline_id")
    Deadline deadline;

    // File tài liệu đề cương phiên bản hiện hành mới nhất
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "file_id")
    File file;

    // Tiêu đề đề cương (nếu có, hoặc mặc định kế thừa tên đề tài)
    @Column(name = "title", length = 500)
    String title;

    // Phiên bản nộp hiện tại (tăng dần khi sinh viên nộp lại: 1, 2, 3...)
    @Builder.Default
    @Column(name = "current_version", nullable = false)
    Integer currentVersion = 1;

    // Trạng thái phê duyệt đề cương: DRAFT, SUBMITTED, UNDER_REVIEW, REQUEST_CHANGES, APPROVED, REJECTED
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    OutlineStatus status = OutlineStatus.DRAFT;

    // Ý kiến nhận xét / phản hồi của giáo viên nhận xét
    @Column(name = "review_feedback", columnDefinition = "TEXT")
    String reviewFeedback;

    // Thời điểm sinh viên nộp bản hiện tại
    @Column(name = "submitted_at")
    LocalDateTime submittedAt;

    // Thời điểm hoàn thành đánh giá / nhận xét
    @Column(name = "reviewed_at")
    LocalDateTime reviewedAt;

    // Danh sách lịch sử các lần nộp đề cương
    @Builder.Default
    @OneToMany(mappedBy = "thesisOutline", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    List<ThesisOutlineHistory> histories = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        if (this.publicId == null) {
            this.publicId = UuidCreator.getTimeOrderedEpoch();
        }
        if (this.status == null) {
            this.status = OutlineStatus.DRAFT;
        }
        if (this.currentVersion == null) {
            this.currentVersion = 1;
        }
    }
}

