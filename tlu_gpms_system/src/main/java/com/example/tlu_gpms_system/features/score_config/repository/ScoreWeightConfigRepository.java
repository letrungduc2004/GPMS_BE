package com.example.tlu_gpms_system.features.score_config.repository;

import com.example.tlu_gpms_system.features.score_config.entity.ScoreWeightConfig;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Thứ tự học kỳ so theo semester.start_date. Khoảng áp dụng là [from_semester, to_semester],
 * to_semester null = chưa xác định kỳ kết thúc. Các query JOIN sang Semester (feature semester) chỉ để đọc.
 */
@Repository
public interface ScoreWeightConfigRepository extends JpaRepository<ScoreWeightConfig, Long> {

    Optional<ScoreWeightConfig> findByPublicId(UUID publicId);

    /**
     * Danh sách cấu hình: Nháp ở đầu, sau đó "Từ kỳ" bắt đầu muộn nhất đứng trước.
     * Fetch kèm "Từ kỳ", "Đến kỳ" và người tạo / sửa để không N+1.
     */
    @Query("""
        SELECT c FROM ScoreWeightConfig c
        LEFT JOIN FETCH c.fromSemester f
        LEFT JOIN FETCH c.toSemester
        LEFT JOIN FETCH c.createdBy
        LEFT JOIN FETCH c.updatedBy
        ORDER BY CASE WHEN f.id IS NULL THEN 0 ELSE 1 END ASC, f.startDate DESC, c.id DESC
    """)
    List<ScoreWeightConfig> findAllForList();

    // Chi tiết cấu hình, fetch kèm "Từ kỳ", "Đến kỳ", người tạo / người sửa
    @Query("""
        SELECT c FROM ScoreWeightConfig c
        LEFT JOIN FETCH c.fromSemester
        LEFT JOIN FETCH c.toSemester
        LEFT JOIN FETCH c.createdBy
        LEFT JOIN FETCH c.updatedBy
        WHERE c.publicId = :publicId
    """)
    Optional<ScoreWeightConfig> findDetailByPublicId(@Param("publicId") UUID publicId);

    /**
     * Cấu hình đã áp dụng có khoảng kỳ giao với khoảng [fromStart, toStart] (R3), trừ cấu hình excludeId.
     * - fromStart: start_date của "Từ kỳ" mới.
     * - toStart: start_date của "Đến kỳ" mới; null = khoảng mới chưa có kỳ kết thúc.
     * Gọi sau lockAll trong cùng transaction để 2 thao tác đồng thời không cùng lọt qua.
     */
    @Query("""
        SELECT c FROM ScoreWeightConfig c
        JOIN FETCH c.fromSemester f
        LEFT JOIN FETCH c.toSemester ts
        WHERE c.id <> :excludeId
          AND (:toStart IS NULL OR f.startDate <= :toStart)
          AND (ts.id IS NULL OR ts.startDate >= :fromStart)
        ORDER BY f.startDate ASC
    """)
    List<ScoreWeightConfig> findOverlapping(@Param("excludeId") Long excludeId,
                                            @Param("fromStart") LocalDate fromStart,
                                            @Param("toStart") LocalDate toStart);

    /**
     * Cấu hình có khoảng kỳ chứa học kỳ bắt đầu ngày semesterStart. Nháp bị loại.
     * Các khoảng không giao nhau (R3) nên tối đa 1 kết quả; rỗng = kỳ chưa có cấu hình trọng số.
     */
    @Query("""
        SELECT c FROM ScoreWeightConfig c
        JOIN c.fromSemester f
        LEFT JOIN c.toSemester ts
        WHERE f.startDate <= :semesterStart
          AND (ts.id IS NULL OR ts.startDate >= :semesterStart)
    """)
    Optional<ScoreWeightConfig> findCoveringSemesterStart(@Param("semesterStart") LocalDate semesterStart);

    /**
     * Khóa ghi MỌI cấu hình, kể cả Nháp (SELECT ... FOR UPDATE), sắp theo id để thứ tự khóa luôn cố định.
     * Khóa cả Nháp để tập khóa không bao giờ rỗng khi đang thao tác trên một cấu hình.
     * Không JOIN sang Semester để không khóa dòng học kỳ.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ScoreWeightConfig c ORDER BY c.id ASC")
    List<ScoreWeightConfig> lockAll();

    /**
     * Khóa đọc MỌI cấu hình (SELECT ... FOR SHARE), dùng khi lưu bản chụp trọng số lúc nộp phiếu:
     * - đọc có khóa luôn thấy bản đã commit mới nhất (không đọc snapshot cũ của transaction chấm điểm);
     * - nếu Trưởng ngành đang áp dụng / sửa cấu hình (đang giữ khóa ghi) thì chờ xong rồi mới ghi.
     * Không JOIN sang Semester để không khóa dòng học kỳ.
     */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT c FROM ScoreWeightConfig c ORDER BY c.id ASC")
    List<ScoreWeightConfig> lockAllForShare();
}
