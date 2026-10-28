package com.example.tlu_gpms_system.features.registration.entity;

import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.semester.entity.Deadline;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity đơn đăng ký Giảng viên Hướng dẫn (GVHD) của sinh viên.
 * Phục vụ cho:
 * 1. Màn hình Sinh viên gửi đơn đăng ký GVHD và xem Lịch sử đơn đăng ký.
 * 2. Màn hình Giảng viên quản lý, duyệt hoặc từ chối các đơn đăng ký GVHD của sinh viên.
 */
@Table(
    name = "advisor_registration",
    indexes = {
        @Index(name = "idx_advisor_reg_student", columnList = "student_id"),
        @Index(name = "idx_advisor_reg_lecturer", columnList = "lecturer_id"),
        @Index(name = "idx_advisor_reg_semester", columnList = "semester_id"),
        @Index(name = "idx_advisor_reg_status", columnList = "status")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdvisorRegistration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Sinh viên nộp đơn đăng ký
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    Student student;

    // Giảng viên được sinh viên gửi đơn đăng ký hướng dẫn (NULL khi mới import ở trạng thái NOT_REGISTERED)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lecturer_id")
    Teacher lecturer;

    // Học kỳ đăng ký
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id", nullable = false)
    Semester semester;

    // Đợt hạn chót nộp đơn đăng ký GVHD (khóa ngoại trỏ trực tiếp tới bảng deadline)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deadline_id")
    Deadline deadline;

    // Tên đề tài đăng ký dự kiến / sơ bộ (NULL khi ở NOT_REGISTERED)
    @Column(name = "topic_name", length = 500)
    String topicName;

    // Mô tả sơ lược ý tưởng đề tài / mục tiêu dự kiến
    @Column(name = "description", columnDefinition = "TEXT")
    String description;

    // Thời gian sinh viên nộp đơn đăng ký (NULL khi ở NOT_REGISTERED)
    @Column(name = "submitted_at")
    LocalDateTime submittedAt;

    // Trạng thái đơn đăng ký: NOT_REGISTERED, PENDING, TEACHER_APPROVED, REJECTED, HOD_APPROVED, ASSIGNED_BY_HOD
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    RegistrationStatus status = RegistrationStatus.NOT_REGISTERED;

    // Thời gian giảng viên xử lý đơn (duyệt hoặc từ chối)
    @Column(name = "processed_at")
    LocalDateTime processedAt;

    // Lý do từ chối (bắt buộc khi giảng viên chọn từ chối đơn)
    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    String rejectionReason;

    // Đề tài chính thức được liên kết sau khi đơn được duyệt (nếu có)
    @OneToOne(mappedBy = "advisorRegistration", fetch = FetchType.LAZY)
    ThesisTopic thesisTopic;

    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.publicId == null) {
            this.publicId = UuidCreator.getTimeOrderedEpoch();
        }
        if (this.status == null) {
            this.status = RegistrationStatus.NOT_REGISTERED;
        }
        if (this.status != RegistrationStatus.NOT_REGISTERED && this.submittedAt == null) {
            this.submittedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
