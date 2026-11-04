package com.example.tlu_gpms_system.features.registration.repository;

import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AdvisorRegistrationRepository extends JpaRepository<AdvisorRegistration, Long> {

    Optional<AdvisorRegistration> findByPublicId(UUID publicId);

    List<AdvisorRegistration> findAllByPublicIdIn(Collection<UUID> publicIds);

    @Query("""
            SELECT ar FROM AdvisorRegistration ar
            JOIN FETCH ar.student s
            JOIN FETCH s.account sa
            LEFT JOIN FETCH ar.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH l.academicTitle
            WHERE ar.semester.id = :semesterId
            """)
    List<AdvisorRegistration> findAllWithDetailsBySemesterId(@Param("semesterId") Long semesterId);

    @Query("""
            SELECT ar FROM AdvisorRegistration ar
            JOIN FETCH ar.student s
            JOIN FETCH s.account sa
            LEFT JOIN FETCH ar.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH l.academicTitle
            WHERE ar.semester.id = :semesterId AND ar.status = :status
            """)
    List<AdvisorRegistration> findAllWithDetailsBySemesterIdAndStatus(
            @Param("semesterId") Long semesterId,
            @Param("status") RegistrationStatus status
    );

    @Query("""
            SELECT ar FROM AdvisorRegistration ar
            JOIN FETCH ar.student s
            JOIN FETCH s.account sa
            LEFT JOIN FETCH ar.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH l.academicTitle
            WHERE ar.publicId IN :publicIds
            """)
    List<AdvisorRegistration> findAllWithDetailsByPublicIdIn(@Param("publicIds") Collection<UUID> publicIds);

    @Query("""
            SELECT ar FROM AdvisorRegistration ar
            WHERE ar.semester.id = :semesterId AND ar.student.id = :studentId
            """)
    List<AdvisorRegistration> findAllBySemesterIdAndStudentId(
            @Param("semesterId") Long semesterId,
            @Param("studentId") Long studentId
    );

    @Query("""
            SELECT ar.lecturer.id, COUNT(ar)
            FROM AdvisorRegistration ar
            WHERE ar.semester.id = :semesterId
              AND ar.status IN :statuses
              AND ar.lecturer IS NOT NULL
            GROUP BY ar.lecturer.id
            """)
    List<Object[]> countAssignedGroupedByLecturer(
            @Param("semesterId") Long semesterId,
            @Param("statuses") Collection<RegistrationStatus> statuses
    );

    @Query("""
            SELECT COUNT(ar)
            FROM AdvisorRegistration ar
            WHERE ar.semester.id = :semesterId
              AND ar.lecturer.id = :lecturerId
              AND ar.status IN :statuses
            """)
    long countAssignedByLecturer(
            @Param("semesterId") Long semesterId,
            @Param("lecturerId") Long lecturerId,
            @Param("statuses") Collection<RegistrationStatus> statuses
    );
}
