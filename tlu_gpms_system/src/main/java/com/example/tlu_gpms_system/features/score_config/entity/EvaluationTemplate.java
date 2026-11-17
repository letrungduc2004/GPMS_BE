package com.example.tlu_gpms_system.features.score_config.entity;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Biểu mẫu Rubric chấm điểm (EvaluationTemplate), dùng chung cho mọi ngành và nhiều học kỳ.
 *
 * - Không gắn với học kỳ. Học kỳ trỏ tới rubric qua 3 khóa ngoại (advisor / examiner / council_template_id).
 * - Rubric có khoảng hiệu lực [effective_from, effective_to]:
 *   + effective_from = null: rubric Nháp (chưa áp dụng), được sửa / xóa tự do.
 *   + effective_to = null: rubric vẫn đang áp dụng (chưa có rubric mới thay thế).
 *   + effective_to do hệ thống tự đặt = effective_from của rubric mới cùng loại - 1 ngày, người dùng không nhập.
 * - Ràng buộc (service kiểm tra, khóa bản ghi cùng type bằng SELECT ... FOR UPDATE):
 *   + effective_from không được ở quá khứ, phải sau effective_from của rubric mới nhất cùng loại.
 *   + effective_to >= effective_from.
 *   + Các rubric cùng loại không chồng lấn ngày, liền mạch, tối đa 1 rubric có effective_to = null.
 * - Khi điểm / tiêu chí thay đổi mà rubric đã đến ngày áp dụng thì tạo rubric mới, không sửa rubric cũ.
 * - Chỉ được áp dụng khi tổng trọng số tiêu chí = 100% và mỗi nhóm có ít nhất 1 tiêu chí.
 */
@Table(
    name = "evaluation_template",
    indexes = {
        @Index(name = "idx_eval_template_type_from", columnList = "type, effective_from"),
        @Index(name = "idx_eval_template_type_to", columnList = "type, effective_to")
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

    // Tên biểu mẫu (VD: "Rubric đánh giá ĐATN - Cán bộ hướng dẫn")
    @Column(name = "name", nullable = false)
    String name;

    // Loại phiếu: ADVISOR, EXAMINER, COUNCIL
    // Lưu VARCHAR thay vì ENUM của MySQL: thêm giá trị enum mới không phải ALTER lại cột
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "type", nullable = false, length = 30)
    EvaluationType type;

    // Ngày bắt đầu áp dụng; null = rubric Nháp (chưa áp dụng)
    @Column(name = "effective_from")
    LocalDate effectiveFrom;

    // Ngày hết áp dụng (hệ thống tự đặt); null = rubric vẫn đang áp dụng
    @Column(name = "effective_to")
    LocalDate effectiveTo;

    // Trưởng ngành tạo biểu mẫu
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
