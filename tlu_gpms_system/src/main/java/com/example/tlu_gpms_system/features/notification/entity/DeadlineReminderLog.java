package com.example.tlu_gpms_system.features.notification.entity;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.notification.enums.DeadlineReminderType;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Lịch sử nhắc hạn đã gửi: mỗi dòng là 1 lần nhắc 1 người nhận của 1 mốc.
 * Job nhắc hạn đọc bảng này để không gửi trùng.
 */
@Table(name = "deadline_reminder_log",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_deadline_reminder_log",
                columnNames = {"semester_deadline_id", "account_id", "reminder_type", "deadline_end_date"}),
        indexes = @Index(name = "idx_deadline_reminder_log_deadline_type",
                columnList = "semester_deadline_id, reminder_type"))
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DeadlineReminderLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Mốc được nhắc (mốc nộp đề cương hoặc mốc nộp báo cáo final)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_deadline_id", nullable = false)
    SemesterDeadline semesterDeadline;

    // Người nhận nhắc (sinh viên hoặc giảng viên)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    Account account;

    @Enumerated(EnumType.STRING)
    @Column(name = "reminder_type", nullable = false, length = 40)
    DeadlineReminderType reminderType;

    // Giờ kết thúc của mốc tại lúc gửi (gia hạn dời giờ kết thúc thì giảng viên được nhắc lại)
    @Column(name = "deadline_end_date", nullable = false)
    LocalDateTime deadlineEndDate;

    @Column(name = "sent_at", nullable = false)
    LocalDateTime sentAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
