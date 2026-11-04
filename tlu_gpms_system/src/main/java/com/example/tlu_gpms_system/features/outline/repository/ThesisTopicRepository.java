package com.example.tlu_gpms_system.features.outline.repository;

import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ThesisTopicRepository extends JpaRepository<ThesisTopic, Long> {

    // Toàn bộ đề tài (mọi học kỳ) của các sinh viên, fetch kèm học kỳ để đối chiếu khi import (tránh N+1)
    @Query("SELECT t FROM ThesisTopic t JOIN FETCH t.semester WHERE t.student.id IN :studentIds")
    List<ThesisTopic> findAllByStudentIdIn(@Param("studentIds") Collection<Long> studentIds);

    // Sinh viên đã gửi đơn đăng ký GVHD (mọi trạng thái, kể cả bị từ chối) trong học kỳ chưa.
    // Đọc chéo sang entity của feature registration, chỉ để đọc
    @Query("""
            SELECT COUNT(r) > 0 FROM AdvisorRegistration r
            WHERE r.student.id = :studentId AND r.semester.id = :semesterId
            """)
    boolean existsAdvisorRegistration(@Param("studentId") Long studentId, @Param("semesterId") Long semesterId);

    @Query("""
            SELECT t FROM ThesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            JOIN FETCH s.major sm
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH l.academicTitle
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH cl.account cla
            LEFT JOIN FETCH cl.academicTitle
            LEFT JOIN FETCH t.advisorRegistration ar
            WHERE t.semester.id = :semesterId
            """)
    List<ThesisTopic> findAllWithDetailsBySemesterId(@Param("semesterId") Long semesterId);

    Optional<ThesisTopic> findBySemesterIdAndStudentId(Long semesterId, Long studentId);

    List<ThesisTopic> findAllBySemesterIdAndStudentIdIn(Long semesterId, Collection<Long> studentIds);
}
