package com.example.tlu_gpms_system.features.score_config.entity;

import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Tiêu chí chấm chi tiết trong nhóm, kèm 5 mức mô tả chuẩn TLU.
 *
 * - Giảng viên chấm mỗi tiêu chí trên thang 0 - 10 (xem EvaluationDetail.score).
 * - Điểm tối đa hiển thị = weight * template.totalMaxScore / 100 (VD: 15% -> 1.5 điểm), không lưu vào DB.
 * - Ranh giới 5 mức (0-39%, 40-54%, 55-69%, 70-84%, 85-100%) là hằng số chung trong code.
 */
@Table(
    name = "evaluation_criteria",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_eval_criteria_group_order", columnNames = {"criteria_group_id", "display_order"})
    },
    indexes = {
        @Index(name = "idx_eval_criteria_group", columnList = "criteria_group_id")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationCriteria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Thuộc nhóm tiêu chí nào (đặt tên criteriaGroup vì "group" là từ khóa của SQL / JPQL)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "criteria_group_id", nullable = false)
    EvaluationCriteriaGroup criteriaGroup;

    // Thứ tự tiêu chí trong nhóm (VD: 2.1 -> 1, 2.2 -> 2)
    @Column(name = "display_order", nullable = false)
    Integer displayOrder;

    // Tên tiêu chí (VD: "Thực hiện các nội dung theo đúng đề cương")
    @Column(name = "name", nullable = false, length = 500)
    String name;

    // Trọng số phần trăm (VD: 15.00 tương ứng 15%), phải > 0
    @Column(name = "weight", nullable = false, precision = 5, scale = 2)
    BigDecimal weight;

    // Mô tả mức Yếu (0% - 39%)
    @Column(name = "poor_description", columnDefinition = "TEXT")
    String poorDescription;

    // Mô tả mức Trung bình (40% - 54%)
    @Column(name = "fair_description", columnDefinition = "TEXT")
    String fairDescription;

    // Mô tả mức Khá (55% - 69%)
    @Column(name = "good_description", columnDefinition = "TEXT")
    String goodDescription;

    // Mô tả mức Giỏi (70% - 84%)
    @Column(name = "very_good_description", columnDefinition = "TEXT")
    String veryGoodDescription;

    // Mô tả mức Xuất sắc (85% - 100%)
    @Column(name = "excellent_description", columnDefinition = "TEXT")
    String excellentDescription;

    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
