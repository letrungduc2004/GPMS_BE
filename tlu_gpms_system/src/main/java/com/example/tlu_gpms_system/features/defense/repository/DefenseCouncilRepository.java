package com.example.tlu_gpms_system.features.defense.repository;

import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DefenseCouncilRepository extends JpaRepository<DefenseCouncil, Long> {

    Optional<DefenseCouncil> findByPublicId(UUID publicId);

    List<DefenseCouncil> findAllBySemesterIdAndMajorIdOrderByCodeAsc(Long semesterId, Long majorId);

    int countBySemesterIdAndMajorId(Long semesterId, Long majorId);

    boolean existsBySemesterIdAndCode(Long semesterId, String code);

    long countBySemesterIdAndMajorIdAndStatus(Long semesterId, Long majorId, CouncilStatus status);

    @Query("SELECT c FROM DefenseCouncil c JOIN FETCH c.major m JOIN FETCH c.semester s WHERE c.publicId = :publicId")
    Optional<DefenseCouncil> findWithDetailsByPublicId(@Param("publicId") UUID publicId);
}
