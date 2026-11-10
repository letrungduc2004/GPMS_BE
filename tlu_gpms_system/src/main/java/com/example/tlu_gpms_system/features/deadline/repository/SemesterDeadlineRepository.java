package com.example.tlu_gpms_system.features.deadline.repository;

import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository quản lý các mốc thời hạn thực tế theo học kỳ (SemesterDeadline).
 */
@Repository
public interface SemesterDeadlineRepository extends JpaRepository<SemesterDeadline, Long> {

    // Tìm mốc theo publicId UUID
    Optional<SemesterDeadline> findByPublicId(UUID publicId);

    // Lấy danh sách các mốc theo danh sách publicIds (phục vụ batch update)
    List<SemesterDeadline> findAllByPublicIdIn(List<UUID> publicIds);

    // Kiểm tra học kỳ đã được khởi tạo mốc thời hạn chưa
    boolean existsBySemesterId(Long semesterId);

    // Tìm mốc theo học kỳ, template và phạm vi toàn trường (major is null)
    Optional<SemesterDeadline> findBySemesterIdAndTemplateIdAndMajorIsNull(Long semesterId, Long templateId);

    // Tìm mốc theo học kỳ, template và chuyên ngành cụ thể
    Optional<SemesterDeadline> findBySemesterIdAndTemplateIdAndMajorId(Long semesterId, Long templateId, Long majorId);

    // Tìm mốc theo học kỳ, mã template và phạm vi toàn trường (major is null)
    @Query("""
        SELECT sd FROM SemesterDeadline sd
        JOIN FETCH sd.template t
        WHERE sd.semester.id = :semesterId
          AND t.code = :templateCode
          AND sd.major IS NULL
    """)
    Optional<SemesterDeadline> findBySemesterIdAndTemplateCodeAndMajorIsNull(
            @Param("semesterId") Long semesterId,
            @Param("templateCode") String templateCode
    );

    // Tìm mốc theo học kỳ, mã template và chuyên ngành cụ thể
    @Query("""
        SELECT sd FROM SemesterDeadline sd
        JOIN FETCH sd.template t
        WHERE sd.semester.id = :semesterId
          AND t.code = :templateCode
          AND sd.major.id = :majorId
    """)
    Optional<SemesterDeadline> findBySemesterIdAndTemplateCodeAndMajorId(
            @Param("semesterId") Long semesterId,
            @Param("templateCode") String templateCode,
            @Param("majorId") Long majorId
    );

    /**
     * TRUY VẤN TỐI ƯU CỐT LÕI:
     * 1. JOIN FETCH m.template và LEFT JOIN FETCH m.major để nạp đầy đủ thông tin chỉ trong 1 câu SQL JOIN,
     *    loại bỏ hoàn toàn vấn đề N+1 query.
     * 2. Xử lý điều kiện lọc phạm vi:
     *    - Nếu template.scope = 'GLOBAL': Lấy bản ghi chung (m.major IS NULL), phục vụ Giai đoạn 1 & 2.
     *    - Nếu template.scope = 'MAJOR_SPECIFIC': Chỉ lấy bản ghi khớp với :majorId truyền vào, phục vụ Giai đoạn 3.
     *      (Nếu :majorId truyền vào là null thì lấy tất cả bản ghi của mọi ngành để hiển thị tổng quan).
     * 3. Sắp xếp kết quả theo giai đoạn (stage) và thứ tự hiển thị (orderIndex).
     */
    @Query("""
        SELECT m FROM SemesterDeadline m
        JOIN FETCH m.template t
        LEFT JOIN FETCH m.major maj
        WHERE m.semester.id = :semesterId
        ORDER BY t.stage ASC, t.orderIndex ASC
    """)
    List<SemesterDeadline> findAllBySemesterId(@Param("semesterId") Long semesterId);

    @Query("""
        SELECT m FROM SemesterDeadline m
        JOIN FETCH m.template t
        LEFT JOIN FETCH m.major maj
        WHERE m.semester.id = :semesterId
          AND (
            (t.scope = com.example.tlu_gpms_system.features.deadline.entity.DeadlineScope.GLOBAL AND m.major IS NULL)
            OR
            (t.scope = com.example.tlu_gpms_system.features.deadline.entity.DeadlineScope.MAJOR_SPECIFIC
             AND (:majorId IS NULL OR maj.id = :majorId))
          )
        ORDER BY t.stage ASC, t.orderIndex ASC
    """)
    List<SemesterDeadline> findDeadlinesBySemesterAndMajor(
            @Param("semesterId") Long semesterId,
            @Param("majorId") Long majorId
    );
}

