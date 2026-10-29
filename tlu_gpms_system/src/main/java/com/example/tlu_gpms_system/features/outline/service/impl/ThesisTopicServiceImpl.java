package com.example.tlu_gpms_system.features.outline.service.impl;

import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ThesisTopicServiceImpl implements ThesisTopicService {

    private final ThesisTopicRepository thesisTopicRepository;

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<ThesisTopic>> getTopicsByStudentIds(Collection<Long> studentIds) {
        if (studentIds.isEmpty()) {
            return Map.of();
        }
        return thesisTopicRepository.findAllByStudentIdIn(studentIds).stream()
                .collect(Collectors.groupingBy(topic -> topic.getStudent().getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveAll(Collection<ThesisTopic> topics) {
        if (!topics.isEmpty()) {
            thesisTopicRepository.saveAll(topics);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasAdvisorRegistration(Long studentId, Long semesterId) {
        return thesisTopicRepository.existsAdvisorRegistration(studentId, semesterId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ThesisTopic topic) {
        thesisTopicRepository.delete(topic);
    }
}
