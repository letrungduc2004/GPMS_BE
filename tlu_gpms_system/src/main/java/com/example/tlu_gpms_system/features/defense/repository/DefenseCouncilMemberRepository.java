package com.example.tlu_gpms_system.features.defense.repository;

import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DefenseCouncilMemberRepository extends JpaRepository<DefenseCouncilMember, Long> {

    Optional<DefenseCouncilMember> findByPublicId(UUID publicId);

    @Query("SELECT m FROM DefenseCouncilMember m " +
           "JOIN FETCH m.teacher t " +
           "JOIN FETCH t.account a " +
           "LEFT JOIN FETCH t.academicTitle at " +
           "LEFT JOIN FETCH t.major mj " +
           "WHERE m.council.id = :councilId")
    List<DefenseCouncilMember> findAllByCouncilIdWithTeacherDetails(@Param("councilId") Long councilId);

    @Query("SELECT m FROM DefenseCouncilMember m " +
           "JOIN FETCH m.teacher t " +
           "JOIN FETCH t.account a " +
           "LEFT JOIN FETCH t.academicTitle at " +
           "LEFT JOIN FETCH t.major mj " +
           "WHERE m.council.id IN :councilIds")
    List<DefenseCouncilMember> findAllByCouncilIdInWithTeacherDetails(@Param("councilIds") Collection<Long> councilIds);

    List<DefenseCouncilMember> findAllByCouncilId(Long councilId);

    @Modifying
    @Query("DELETE FROM DefenseCouncilMember m WHERE m.council.id = :councilId")
    void deleteAllByCouncilId(@Param("councilId") Long councilId);

    long countByCouncilIdAndRole(Long councilId, CouncilMemberRole role);

    long countByCouncilId(Long councilId);

    @Query("SELECT m FROM DefenseCouncilMember m JOIN FETCH m.council c WHERE c.semester.id = :semesterId")
    List<DefenseCouncilMember> findAllByCouncilSemesterId(@Param("semesterId") Long semesterId);

    boolean existsByCouncilSemesterIdAndTeacherId(Long semesterId, Long teacherId);
}
