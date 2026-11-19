package com.example.tlu_gpms_system.features.score_config.entity.evaluate;

import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Điểm tổng hợp của đề tài (1-1 với thesis_topic), cập nhật mỗi khi có phiếu chấm được nộp.
 *
 * - advisorScore  = round1(tổng phiếu GVHD đã nộp)
 * - examinerScore = round1(trung bình 2 phiếu phản biện), chỉ có khi đủ 2 phiếu (Bước 12, không bị Bước 14 ghi đè)
 * - councilScore  = round1(trung bình các điểm Hội đồng hợp lệ), chỉ có khi đủ 1 phiếu GVHD + 2 PB + 5 HĐ đã nộp
 * - finalScore    = round1(trung bình TẤT CẢ điểm cá nhân hợp lệ của GVHD, 2 GVPB, thành viên HĐ),
 *                   chỉ tính khi councilScore >= PASS_SCORE; null = "chưa có điểm / không đạt"
 * Làm tròn kiểu HALF_UP (xem ScoreConstants, inter_3.md Bước 14 – Pha 1b).
 */
@Table(name = "thesis_score")
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ThesisScore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Đề tài được tổng hợp điểm
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "thesis_topic_id", nullable = false, unique = true)
    ThesisTopic thesisTopic;

    // Điểm Hướng dẫn (đã làm tròn 1 chữ số)
    @Column(name = "advisor_score", precision = 3, scale = 1)
    BigDecimal advisorScore;

    // Điểm Phản biện (đã làm tròn 1 chữ số)
    @Column(name = "examiner_score", precision = 3, scale = 1)
    BigDecimal examinerScore;

    // true nếu đạt phản biện (Điểm Phản biện >= PASS_SCORE và 2 GVPB đồng ý); null khi chưa có kết quả
    @Column(name = "examiner_passed")
    Boolean examinerPassed;

    // Điểm Hội đồng (đã làm tròn 1 chữ số)
    @Column(name = "council_score", precision = 3, scale = 1)
    BigDecimal councilScore;

    // Điểm Tổng kết ĐATN (đã làm tròn 1 chữ số); null = chưa có điểm
    @Column(name = "final_score", precision = 3, scale = 1)
    BigDecimal finalScore;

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
