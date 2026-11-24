package com.example.tlu_gpms_system.features.defense.repository;

import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DefenseAssignmentRepository extends JpaRepository<DefenseAssignment, Long> {

    Optional<DefenseAssignment> findByPublicId(UUID publicId);

    @Query("SELECT a FROM DefenseAssignment a WHERE a.publicId = :assignmentPublicId AND a.council.publicId = :councilPublicId")
    Optional<DefenseAssignment> findByPublicIdAndCouncilPublicId(
            @Param("assignmentPublicId") UUID assignmentPublicId,
            @Param("councilPublicId") UUID councilPublicId
    );

    Optional<DefenseAssignment> findByThesisTopicId(Long thesisTopicId);

    boolean existsByThesisTopicId(Long thesisTopicId);

    // Chỉ đọc: đề tài đã phát sinh phiếu chấm EXAMINER chưa
    @Query("SELECT COUNT(es) > 0 FROM EvaluationSheet es " +
           "WHERE es.thesisTopic.id = :topicId " +
           "AND es.type = com.example.tlu_gpms_system.features.score_config.enums.EvaluationType.EXAMINER")
    boolean existsExaminerSheetByTopicId(@Param("topicId") Long topicId);

    // Chỉ đọc: đề tài đã phát sinh phiếu chấm Hội đồng (COUNCIL) chưa -> khóa gỡ ca bảo vệ
    @Query("SELECT COUNT(es) > 0 FROM EvaluationSheet es " +
           "WHERE es.thesisTopic.id = :topicId " +
           "AND es.type = com.example.tlu_gpms_system.features.score_config.enums.EvaluationType.COUNCIL")
    boolean existsCouncilSheetByTopicId(@Param("topicId") Long topicId);

    int countByCouncilId(Long councilId);

    List<DefenseAssignment> findAllByCouncilId(Long councilId);

    List<DefenseAssignment> findAllByCouncilIdIn(Collection<Long> councilIds);

    @Query("SELECT a FROM DefenseAssignment a WHERE a.thesisTopic.publicId = :topicPublicId")
    Optional<DefenseAssignment> findByThesisTopicPublicId(@Param("topicPublicId") UUID topicPublicId);

    // Danh sách sinh viên của Hội đồng kèm đề tài, sinh viên, GVHD (màn phân công GVPB)
    @Query("SELECT a FROM DefenseAssignment a " +
           "JOIN FETCH a.thesisTopic tp " +
           "JOIN FETCH tp.student st " +
           "JOIN FETCH st.account sa " +
           "LEFT JOIN FETCH tp.lecturer l " +
           "LEFT JOIN FETCH l.account la " +
           "LEFT JOIN FETCH tp.coLecturer cl " +
           "LEFT JOIN FETCH cl.account cla " +
           "WHERE a.council.id = :councilId " +
           "ORDER BY st.studentCode ASC")
    List<DefenseAssignment> findAllByCouncilIdWithTopicDetails(@Param("councilId") Long councilId);

    // 1 sinh viên kèm Hội đồng, đề tài, sinh viên, GVHD (thông báo kết quả bảo vệ)
    @Query("SELECT a FROM DefenseAssignment a " +
           "JOIN FETCH a.council c " +
           "JOIN FETCH a.thesisTopic tp " +
           "JOIN FETCH tp.student st " +
           "JOIN FETCH st.account sa " +
           "LEFT JOIN FETCH tp.lecturer l " +
           "LEFT JOIN FETCH l.account la " +
           "LEFT JOIN FETCH tp.coLecturer cl " +
           "LEFT JOIN FETCH cl.account cla " +
           "WHERE a.id = :id")
    Optional<DefenseAssignment> findByIdWithTopicDetails(@Param("id") Long id);

    @Query("SELECT a FROM DefenseAssignment a JOIN FETCH a.council c WHERE c.semester.id = :semesterId")
    List<DefenseAssignment> findAllBySemesterId(@Param("semesterId") Long semesterId);

    // Lịch chung của sinh viên: phân công Hội đồng của sinh viên đang đăng nhập (kèm Hội đồng, học kỳ, ca bảo vệ)
    @Query("SELECT a FROM DefenseAssignment a " +
           "JOIN FETCH a.council c " +
           "JOIN FETCH c.semester s " +
           "JOIN FETCH a.thesisTopic tp " +
           "JOIN FETCH tp.student st " +
           "LEFT JOIN FETCH a.defenseSession ds " +
           "WHERE st.account.id = :accountId")
    List<DefenseAssignment> findAllByStudentAccountIdWithCouncil(@Param("accountId") Long accountId);
}
