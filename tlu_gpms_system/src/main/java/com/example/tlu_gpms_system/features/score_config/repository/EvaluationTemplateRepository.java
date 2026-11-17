package com.example.tlu_gpms_system.features.score_config.repository;

import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EvaluationTemplateRepository extends JpaRepository<EvaluationTemplate, Long> {

    Optional<EvaluationTemplate> findByPublicId(UUID publicId);

    /**
     * Danh sách rubric một loại (A1): Nháp ở đầu, sau đó ngày áp dụng giảm dần.
     * Fetch kèm người sửa gần nhất (Account, chỉ đọc) để không N+1 khi lấy tên.
     */
    @Query("""
        SELECT t FROM EvaluationTemplate t
        LEFT JOIN FETCH t.updatedBy
        WHERE t.type = :type
        ORDER BY CASE WHEN t.effectiveFrom IS NULL THEN 0 ELSE 1 END ASC, t.effectiveFrom DESC, t.id DESC
    """)
    List<EvaluationTemplate> findAllByTypeForList(@Param("type") EvaluationType type);

    // Chi tiết rubric (A2), fetch kèm người tạo / người sửa (Account, chỉ đọc)
    @Query("""
        SELECT t FROM EvaluationTemplate t
        LEFT JOIN FETCH t.createdBy
        LEFT JOIN FETCH t.updatedBy
        WHERE t.publicId = :publicId
    """)
    Optional<EvaluationTemplate> findDetailByPublicId(@Param("publicId") UUID publicId);

    // Mọi rubric đã áp dụng của loại, mới nhất đứng đầu (không khóa, dùng cho xem trước A7)
    List<EvaluationTemplate> findByTypeAndEffectiveFromIsNotNullOrderByEffectiveFromDesc(EvaluationType type);

    // Rubric đã áp dụng mới nhất của loại (ngày áp dụng lớn nhất)
    Optional<EvaluationTemplate> findFirstByTypeAndEffectiveFromIsNotNullOrderByEffectiveFromDesc(EvaluationType type);

    /**
     * Số học kỳ đang trỏ tới từng rubric (qua 1 trong 3 cột advisor / examiner / council_template_id),
     * mỗi dòng gồm [templateId (Long), số học kỳ (Long)]. JOIN sang Semester (feature semester) chỉ để đọc.
     */
    @Query("""
        SELECT t.id, COUNT(DISTINCT s.id) FROM Semester s, EvaluationTemplate t
        WHERE t.id IN :templateIds
          AND (s.advisorTemplate = t OR s.examinerTemplate = t OR s.councilTemplate = t)
        GROUP BY t.id
    """)
    List<Object[]> countSemestersByTemplateIds(@Param("templateIds") Collection<Long> templateIds);

    /**
     * Ngày bắt đầu sớm nhất của các học kỳ đang trỏ tới rubric (qua 1 trong 3 cột), null nếu không có học kỳ nào.
     * JOIN sang Semester chỉ để đọc. Dùng khi Hủy áp dụng để gán lại cả học kỳ bắt đầu trước ngày áp dụng (do B2 gán tay).
     */
    @Query("""
        SELECT MIN(s.startDate) FROM Semester s
        WHERE s.advisorTemplate.id = :templateId
           OR s.examinerTemplate.id = :templateId
           OR s.councilTemplate.id = :templateId
    """)
    LocalDate findEarliestSemesterStartDate(@Param("templateId") Long templateId);

    /**
     * Rubric cùng loại có hiệu lực tại ngày date: effective_from <= date và (effective_to null hoặc >= date).
     * Rubric Nháp (effective_from null) bị loại. Các rubric cùng loại không chồng lấn nên tối đa 1 kết quả.
     */
    @Query("""
        SELECT t FROM EvaluationTemplate t
        WHERE t.type = :type
          AND t.effectiveFrom IS NOT NULL
          AND t.effectiveFrom <= :date
          AND (t.effectiveTo IS NULL OR t.effectiveTo >= :date)
    """)
    Optional<EvaluationTemplate> findEffective(@Param("type") EvaluationType type, @Param("date") LocalDate date);

    /**
     * Khóa MỌI rubric cùng loại, kể cả Nháp (SELECT ... FOR UPDATE). Rubric Nháp (effective_from null) xếp cuối.
     * Khóa cả Nháp vì rubric đang được Áp dụng luôn nằm trong tập này, nên tập khóa không bao giờ rỗng:
     * khi loại chưa có rubric nào áp dụng, 2 request Áp dụng 2 rubric Nháp khác nhau vẫn phải chờ nhau.
     * Chỉ khóa dòng (PESSIMISTIC_WRITE), không tăng version, nên không làm hỏng optimistic lock khi sửa Nháp.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT t FROM EvaluationTemplate t
        WHERE t.type = :type
        ORDER BY CASE WHEN t.effectiveFrom IS NULL THEN 1 ELSE 0 END ASC, t.effectiveFrom DESC, t.id ASC
    """)
    List<EvaluationTemplate> lockAllByType(@Param("type") EvaluationType type);

    /**
     * Khóa mọi rubric cùng loại (xem lockAllByType) rồi trả về các rubric đã áp dụng, mới nhất đứng đầu.
     * Dùng khi Áp dụng / Đổi ngày / Hủy áp dụng để 2 thao tác đồng thời không tạo khoảng chồng lấn.
     */
    default List<EvaluationTemplate> lockAppliedByType(EvaluationType type) {
        return lockAllByType(type).stream()
                .filter(t -> t.getEffectiveFrom() != null)
                .toList();
    }
}
