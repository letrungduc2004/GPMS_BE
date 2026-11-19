package com.example.tlu_gpms_system.features.score_config.repository;

import com.example.tlu_gpms_system.features.score_config.entity.evaluate.ThesisScore;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ThesisScoreRepository extends JpaRepository<ThesisScore, Long> {

    Optional<ThesisScore> findByThesisTopicId(Long thesisTopicId);

    List<ThesisScore> findAllByThesisTopicIdIn(Collection<Long> thesisTopicIds);
}
