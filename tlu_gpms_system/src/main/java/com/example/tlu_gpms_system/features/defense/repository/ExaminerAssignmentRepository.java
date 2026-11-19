package com.example.tlu_gpms_system.features.defense.repository;

import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ExaminerAssignmentRepository extends JpaRepository<ExaminerAssignment, Long> {

    // Thành viên Hội đồng đã được phân công làm GVPB cho sinh viên nào chưa
    boolean existsByCouncilMemberId(Long councilMemberId);

    // Sinh viên trong Hội đồng đã được phân công GVPB chưa
    boolean existsByDefenseAssignmentId(Long defenseAssignmentId);

    // 1 suất phản biện kèm GVPB, phân công Hội đồng, Hội đồng và đề tài
    @Query("""
        SELECT ea FROM ExaminerAssignment ea
        JOIN FETCH ea.councilMember m
        JOIN FETCH m.teacher t
        JOIN FETCH ea.defenseAssignment da
        JOIN FETCH da.council c
        JOIN FETCH da.thesisTopic tp
        WHERE ea.publicId = :publicId
    """)
    Optional<ExaminerAssignment> findByPublicIdWithDetails(@Param("publicId") UUID publicId);

    // 2 suất phản biện của 1 sinh viên (kèm thông tin GVPB), sắp theo suất 1, 2
    @Query("""
        SELECT ea FROM ExaminerAssignment ea
        JOIN FETCH ea.councilMember m
        JOIN FETCH m.teacher t
        JOIN FETCH t.account a
        LEFT JOIN FETCH t.academicTitle at
        WHERE ea.defenseAssignment.id = :defenseAssignmentId
        ORDER BY ea.examinerOrder ASC
    """)
    List<ExaminerAssignment> findAllByDefenseAssignmentIdWithTeacher(@Param("defenseAssignmentId") Long defenseAssignmentId);

    @Query("""
        SELECT ea FROM ExaminerAssignment ea
        JOIN FETCH ea.councilMember m
        JOIN FETCH m.teacher t
        JOIN FETCH t.account a
        LEFT JOIN FETCH t.academicTitle at
        WHERE ea.defenseAssignment.id IN :defenseAssignmentIds
        ORDER BY ea.examinerOrder ASC
    """)
    List<ExaminerAssignment> findAllByDefenseAssignmentIdInWithTeacher(@Param("defenseAssignmentIds") Collection<Long> defenseAssignmentIds);

    // Toàn bộ suất phản biện của 1 giảng viên (màn "Phản biện đồ án" của GVPB)
    @Query("""
        SELECT ea FROM ExaminerAssignment ea
        JOIN FETCH ea.councilMember m
        JOIN FETCH ea.defenseAssignment da
        JOIN FETCH da.council c
        JOIN FETCH c.semester s
        JOIN FETCH da.thesisTopic tp
        JOIN FETCH tp.student st
        JOIN FETCH st.account sa
        WHERE m.teacher.id = :teacherId
        ORDER BY c.code ASC, ea.id ASC
    """)
    List<ExaminerAssignment> findAllByTeacherIdWithDetails(@Param("teacherId") Long teacherId);
}
