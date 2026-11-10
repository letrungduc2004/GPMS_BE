package com.example.tlu_gpms_system.features.outline.repository;

import com.example.tlu_gpms_system.features.outline.entity.ThesisOutline;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ThesisOutlineRepository extends JpaRepository<ThesisOutline, Long> {

    Optional<ThesisOutline> findByPublicId(UUID publicId);

    Optional<ThesisOutline> findByThesisTopicId(Long topicId);

    @Query("SELECT o FROM ThesisOutline o WHERE o.thesisTopic.id IN :topicIds")
    List<ThesisOutline> findAllByThesisTopicIdIn(@Param("topicIds") Collection<Long> topicIds);
}

