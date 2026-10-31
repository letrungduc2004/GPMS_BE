package com.example.tlu_gpms_system.features.account.repository;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.faculty.entity.Faculty;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TeacherRepository extends JpaRepository<Teacher, Long> {

    @Query("SELECT t FROM Teacher t JOIN FETCH t.account a LEFT JOIN FETCH a.roles LEFT JOIN FETCH t.major m WHERE a.email = :email")
    Optional<Teacher> findByEmail(@Param("email") String email);

    Optional<Teacher> findByTeacherCode(String teacherCode);

    boolean existsByTeacherCode(String teacherCode);

    // Lấy 1 lần hồ sơ giáo viên theo danh sách account (tránh N+1)
    @Query("SELECT t FROM Teacher t JOIN FETCH t.account LEFT JOIN FETCH t.major WHERE t.account.id IN :accountIds")
    List<Teacher> findAllByAccountIdIn(@Param("accountIds") Collection<Long> accountIds);

    //--------------------------------------Dương------------------------------------
    @Query("SELECT COUNT(t) FROM Teacher t WHERE t.major = :major")
    long countByMajor(@Param("major") Major major);

    @Query("SELECT COUNT(t) FROM Teacher t WHERE t.major.faculty = :faculty")
    long countByMajorFaculty(@Param("faculty") Faculty faculty);

    @Query("SELECT COUNT(t) FROM Teacher t JOIN t.account a WHERE t.major.faculty = :faculty AND a.status = true")
    long countActiveTeachersByFaculty(@Param("faculty") Faculty faculty);

    @Query("SELECT COUNT(t) FROM Teacher t JOIN t.account a WHERE t.major = :major AND a.status = true")
    long countActiveTeachersByMajor(@Param("major") Major major);

    @Query("SELECT t FROM Teacher t JOIN FETCH t.account a LEFT JOIN FETCH t.major m " +
           "WHERE a.status = true AND t.organization = '" + TeacherOrganization.TLU_NAME + "' " +
           "ORDER BY a.firstName, a.lastName")
    List<Teacher> findActiveInternalTeachers();
}
