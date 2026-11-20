package com.example.tlu_gpms_system.features.score_config.entity;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Cấu hình trọng số 3 đầu điểm (Hướng dẫn / Phản biện / Hội đồng) của ĐATN, dùng để hiển thị kèm điểm.
 * Điểm Tổng kết KHÔNG tính theo trọng số: tính theo QĐ1305 ở phần bảo vệ (DefenseScoreCalculator).
 *
 * - Trọng số tính theo %, mỗi đầu điểm > 0, tổng 3 đầu điểm = 100.
 * - Áp dụng theo khoảng học kỳ [from_semester, to_semester] giống rubric (thứ tự kỳ so theo semester.start_date):
 *   + from_semester = null: cấu hình Nháp (chưa áp dụng), được sửa / xóa tự do.
 *   + to_semester = null: áp dụng cho đến khi Trưởng ngành đặt "Đến kỳ".
 * - Không lưu khóa ngoại ở bảng semester: học kỳ tìm cấu hình bằng truy vấn khoảng kỳ chứa start_date của kỳ.
 * - Ràng buộc (service kiểm tra, khóa mọi dòng bằng SELECT ... FOR UPDATE):
 *   + R1 - R4 giống rubric (Từ kỳ chưa kết thúc, Đến kỳ không trước Từ kỳ, các khoảng không giao nhau, cho phép kỳ trống).
 *   + Khóa khi đã chấm: khoảng kỳ có phiếu chấm SUBMITTED (bất kỳ loại phiếu) thì không được sửa trọng số,
 *     đổi "Từ kỳ" hay hủy áp dụng; kỳ có phiếu SUBMITTED không được rời khoảng (R5).
 * - Kỳ không thuộc cấu hình nào thì thesis_score không có bản chụp trọng số (advisor_weight... = null).
 */
@Table(
    name = "score_weight_config",
    indexes = {
        @Index(name = "idx_score_weight_config_from_semester", columnList = "from_semester_id")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ScoreWeightConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Tên cấu hình (VD: "Trọng số ĐATN từ HK1 2026-2027")
    @Column(name = "name", nullable = false)
    String name;

    // Trọng số điểm Hướng dẫn (%)
    @Column(name = "advisor_weight", nullable = false, precision = 5, scale = 2)
    BigDecimal advisorWeight;

    // Trọng số điểm Phản biện (%), áp cho điểm trung bình 2 phiếu phản biện
    @Column(name = "examiner_weight", nullable = false, precision = 5, scale = 2)
    BigDecimal examinerWeight;

    // Trọng số điểm Hội đồng (%), áp cho điểm trung bình 5 phiếu hội đồng
    @Column(name = "council_weight", nullable = false, precision = 5, scale = 2)
    BigDecimal councilWeight;

    // "Từ kỳ": học kỳ bắt đầu áp dụng; null = cấu hình Nháp (chưa áp dụng)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "from_semester_id")
    Semester fromSemester;

    // "Đến kỳ": học kỳ cuối cùng áp dụng; null = chưa xác định kỳ kết thúc
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "to_semester_id")
    Semester toSemester;

    // Trưởng ngành tạo cấu hình
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    Account createdBy;

    // Trưởng ngành sửa gần nhất
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    Account updatedBy;

    // Phiên bản bản ghi (optimistic lock): 2 người cùng sửa thì người lưu sau nhận lỗi 409, không ghi đè.
    // Hibernate tự đặt 0 khi tạo mới và tăng 1 mỗi lần cập nhật, không gán tay.
    @Version
    @Column(name = "version", nullable = false)
    Long version;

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
