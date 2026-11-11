package com.example.tlu_gpms_system.features.score_config.service.impl;

import com.example.tlu_gpms_system.features.score_config.entity.rubric.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.entity.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationSheetRepository;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationTemplateRepository;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationTemplateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class EvaluationTemplateServiceImpl implements EvaluationTemplateService {

    private final EvaluationTemplateRepository evaluationTemplateRepository;
    private final EvaluationSheetRepository evaluationSheetRepository;

    @Override
    @Transactional(readOnly = true)
    public Optional<EvaluationTemplate> findEffectiveTemplate(EvaluationType type, LocalDate date) {
        if (type == null || date == null) {
            return Optional.empty();
        }
        return evaluationTemplateRepository.findEffective(type, date);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasSheets(Long semesterId, EvaluationType type) {
        if (semesterId == null || type == null) {
            return false;
        }
        return evaluationSheetRepository.existsBySemesterIdAndType(semesterId, type);
    }
}
