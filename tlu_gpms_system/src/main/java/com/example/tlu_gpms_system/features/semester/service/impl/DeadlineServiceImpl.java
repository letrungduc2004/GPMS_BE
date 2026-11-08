
package com.example.tlu_gpms_system.features.semester.service.impl;

import com.example.tlu_gpms_system.features.semester.entity.Deadline;
import com.example.tlu_gpms_system.features.semester.entity.DeadlineType;
import com.example.tlu_gpms_system.features.semester.repository.DeadlineRepository;
import com.example.tlu_gpms_system.features.semester.service.DeadlineService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DeadlineServiceImpl implements DeadlineService {

    private final DeadlineRepository deadlineRepository;

    @Override
    @Transactional(readOnly = true)
    public List<Deadline> getBySemesterIdAndType(Long semesterId, DeadlineType type) {
        return deadlineRepository.findBySemesterIdAndType(semesterId, type);
    }
}
