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

    int countByCouncilId(Long councilId);

    List<DefenseAssignment> findAllByCouncilId(Long councilId);

    List<DefenseAssignment> findAllByCouncilIdIn(Collection<Long> councilIds);

    @Query("SELECT a FROM DefenseAssignment a WHERE a.thesisTopic.publicId = :topicPublicId")
    Optional<DefenseAssignment> findByThesisTopicPublicId(@Param("topicPublicId") UUID topicPublicId);

    @Query("SELECT a FROM DefenseAssignment a JOIN FETCH a.council c WHERE c.semester.id = :semesterId")
    List<DefenseAssignment> findAllBySemesterId(@Param("semesterId") Long semesterId);
}
