package com.example.tlu_gpms_system.features.semester.entity;

import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Entity bảng "deadline" quản lý tập trung hạn chót của các nhiệm vụ trong hệ thống đồ án.
 * Bất kỳ nhiệm vụ nào có hạn chót (đơn đăng ký GVHD, nộp đề cương, nộp báo cáo...)
 * sẽ có khóa ngoại @ManyToOne trỏ trực tiếp tới bản ghi Deadline tương ứng.
 */
@Table(
    name = "deadline",
    indexes = {
        @Index(name = "idx_deadline_semester", columnList = "semester_id")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Deadline {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Thuộc về học kỳ / đợt đồ án nào
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id", nullable = false)
    Semester semester;

    // Tên hạn chót / đợt nhiệm vụ (ví dụ: "Đăng ký GVHD", "Nộp đề cương", "Nộp báo cáo cuối")
    @Column(name = "name", nullable = false)
    String name;

    // Loại hạn chót theo giai đoạn đồ án (ADVISOR_REGISTRATION, OUTLINE_SUBMISSION...)
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    DeadlineType type;

    // Mô tả chi tiết hoặc yêu cầu cụ thể của nhiệm vụ
    @Column(name = "description", columnDefinition = "TEXT")
    String description;

    // Thời điểm bắt đầu mở nhiệm vụ cho phép sinh viên nộp / thực hiện
    @Column(name = "start_date", nullable = false)
    LocalDateTime startDate;

    // Thời điểm kết thúc / Hạn chót (Deadline - sau thời điểm này hệ thống khóa nộp)
    @Column(name = "end_date", nullable = false)
    LocalDateTime endDate;

    // Trạng thái kích hoạt của hạn chót
    @Builder.Default
    @Column(name = "is_active", nullable = false)
    Boolean isActive = true;

    // Quan hệ 1-N: Danh sách các đơn đăng ký GVHD nộp gắn theo hạn chót này
    @Builder.Default
    @OneToMany(mappedBy = "deadline", fetch = FetchType.LAZY)
    List<AdvisorRegistration> advisorRegistrations = new ArrayList<>();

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
        if (this.isActive == null) {
            this.isActive = true;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Kiểm tra thời điểm hiện tại có đang trong thời gian mở nộp của nhiệm vụ hay không.
     */
    public boolean isOpen() {
        return isOpen(LocalDateTime.now());
    }

    public boolean isOpen(LocalDateTime dateTime) {
        if (!Boolean.TRUE.equals(this.isActive)) {
            return false;
        }
        if (dateTime == null) {
            dateTime = LocalDateTime.now();
        }
        boolean afterOrAtStart = startDate == null || !dateTime.isBefore(startDate);
        boolean beforeOrAtEnd = endDate == null || !dateTime.isAfter(endDate);
        return afterOrAtStart && beforeOrAtEnd;
    }

    /**
     * Kiểm tra nhiệm vụ đã quá hạn chót (quá deadline) hay chưa.
     */
    public boolean isExpired() {
        return isExpired(LocalDateTime.now());
    }

    public boolean isExpired(LocalDateTime dateTime) {
        if (dateTime == null) {
            dateTime = LocalDateTime.now();
        }
        return endDate != null && dateTime.isAfter(endDate);
    }
}
