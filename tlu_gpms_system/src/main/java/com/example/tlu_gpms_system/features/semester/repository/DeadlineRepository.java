package com.example.tlu_gpms_system.features.semester.repository;

import com.example.tlu_gpms_system.features.semester.entity.Deadline;
import com.example.tlu_gpms_system.features.semester.entity.DeadlineType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DeadlineRepository extends JpaRepository<Deadline, Long> {

    @Query("""
            SELECT d FROM Deadline d
            WHERE d.semester.id = :semesterId
            AND d.type = :type
            ORDER BY d.startDate DESC
            """)
    List<Deadline> findBySemesterIdAndType(
            @Param("semesterId") Long semesterId,
            @Param("type") DeadlineType type
    );
}