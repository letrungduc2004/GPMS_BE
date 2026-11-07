package com.example.tlu_gpms_system.features.score_config.entity;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Biểu mẫu Rubric chấm điểm theo học kỳ (EvaluationTemplate).
 *
 * - Mỗi học kỳ có biểu mẫu cho 3 loại phiếu: ADVISOR, EXAMINER, COUNCIL, dùng chung cho mọi ngành.
 * - Mỗi cặp (semester, type) chỉ có tối đa 1 biểu mẫu is_active = true.
 *   MySQL không có unique index có điều kiện nên ràng buộc này do service kiểm tra trong transaction.
 * - Biểu mẫu mới tạo mặc định chưa active. Chỉ được kích hoạt khi tổng trọng số tiêu chí = 100%
 *   và mỗi nhóm có ít nhất 1 tiêu chí.
 * - Khi đã có phiếu SUBMITTED dùng biểu mẫu: cấm đổi biểu mẫu active và cấm sửa nhóm / tiêu chí.
 */
@Table(
    name = "evaluation_template",
    indexes = {
        @Index(name = "idx_eval_template_semester_type", columnList = "semester_id, type"),
        @Index(name = "idx_eval_template_active", columnList = "semester_id, type, is_active")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Học kỳ áp dụng biểu mẫu
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id", nullable = false)
    Semester semester;

    // Tên biểu mẫu (VD: "Rubric đánh giá ĐATN - Cán bộ hướng dẫn")
    @Column(name = "name", nullable = false)
    String name;

    // Loại phiếu: ADVISOR, EXAMINER, COUNCIL
    // Lưu VARCHAR thay vì ENUM của MySQL: thêm giá trị enum mới không phải ALTER lại cột
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "type", nullable = false, length = 30)
    EvaluationType type;

    // Biểu mẫu đang được dùng để chấm trong kỳ (mặc định chưa active)
    @Builder.Default
    @Column(name = "is_active", nullable = false)
    Boolean isActive = false;

    // Thang điểm tối đa của biểu mẫu
    @Builder.Default
    @Column(name = "total_max_score", nullable = false, precision = 3, scale = 1)
    BigDecimal totalMaxScore = BigDecimal.TEN.setScale(1);

    // Trưởng ngành tạo biểu mẫu
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    Account createdBy;

    // Trưởng ngành sửa gần nhất
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    Account updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.isActive == null) {
            this.isActive = false;
        }
        if (this.totalMaxScore == null) {
            this.totalMaxScore = BigDecimal.TEN.setScale(1);
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
