package com.example.tlu_gpms_system.features.advisor.repository;

import com.example.tlu_gpms_system.features.advisor.entity.AdvisorTitleQuota;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AdvisorTitleQuotaRepository extends JpaRepository<AdvisorTitleQuota, Long> {

    List<AdvisorTitleQuota> findBySemesterId(Long semesterId);

    List<AdvisorTitleQuota> findBySemesterIsNull();

    Optional<AdvisorTitleQuota> findBySemesterIdAndAcademicTitle(Long semesterId, String academicTitle);

    Optional<AdvisorTitleQuota> findBySemesterIsNullAndAcademicTitle(String academicTitle);
}

