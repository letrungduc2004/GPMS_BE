package com.example.tlu_gpms_system.features.outline.entity;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

/**
 * Entity bảng "topic_title_history" lưu trữ lịch sử đổi tên đề tài tốt nghiệp (ThesisTopic).
 * Ghi nhận các thông tin: tên cũ, tên mới (tiếng Việt & tiếng Anh), lý do thay đổi,
 * người đề xuất, người phê duyệt, quyết định và trạng thái phê duyệt.
 */
@Table(
    name = "topic_title_history",
    indexes = {
        @Index(name = "idx_topic_history_topic", columnList = "thesis_topic_id"),
        @Index(name = "idx_topic_history_status", columnList = "status")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TopicTitleHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Đề tài tốt nghiệp được yêu cầu thay đổi tên
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "thesis_topic_id", nullable = false)
    ThesisTopic thesisTopic;

    // Tên đề tài cũ bằng tiếng Việt
    @Column(name = "old_name", nullable = false, length = 500)
    String oldName;

    // Tên đề tài mới bằng tiếng Việt
    @Column(name = "new_name", nullable = false, length = 500)
    String newName;

    // Tên đề tài cũ bằng tiếng Anh (nếu có)
    @Column(name = "old_english_name", length = 500)
    String oldEnglishName;

    // Tên đề tài mới bằng tiếng Anh (nếu có)
    @Column(name = "new_english_name", length = 500)
    String newEnglishName;

    // Lý do thay đổi tên đề tài
    @Column(name = "reason", columnDefinition = "TEXT")
    String reason;

    // Người gửi yêu cầu đổi tên (Sinh viên hoặc Giảng viên hướng dẫn)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by")
    Account requestedBy;

    // Người phê duyệt yêu cầu đổi tên (GVHD hoặc Trưởng bộ môn)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by")
    Account approvedBy;

    // Ghi chú quyết định / lý do từ chối (nếu có)
    @Column(name = "decision_note", columnDefinition = "TEXT")
    String decisionNote;

    // Trạng thái yêu cầu: PENDING, APPROVED, REJECTED
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    TopicTitleChangeStatus status = TopicTitleChangeStatus.PENDING;

    @PrePersist
    protected void onCreate() {
        if (this.publicId == null) {
            this.publicId = UuidCreator.getTimeOrderedEpoch();
        }
        if (this.status == null) {
            this.status = TopicTitleChangeStatus.PENDING;
        }
    }
}

