package com.example.tlu_gpms_system.features.score_config.mapper;

import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateCreationRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationCriteriaGroupResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationCriteriaResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateSummaryResponse;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.service.helper.TemplateTreeValidator;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

/**
 * Map rubric (template / nhóm / tiêu chí) sang DTO.
 * Các field tính toán (trạng thái, cờ thao tác, tổng trọng số, số học kỳ / phiếu, tên người tạo / sửa, cây nhóm)
 * được ignore ở đây và do Service gán, vì cần dữ liệu ngoài entity (ngày hiện tại, phiếu chấm, rubric mới nhất...).
 */
@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
        imports = TemplateTreeValidator.class)
public interface EvaluationTemplateMapping {

    // Tạo rubric Nháp: chỉ lấy type + name, ngày áp dụng để trống (Nháp), version do JPA quản lý
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "publicId", ignore = true)
    @Mapping(target = "effectiveFrom", ignore = true)
    @Mapping(target = "effectiveTo", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    EvaluationTemplate toEntity(EvaluationTemplateCreationRequest request);

    @Mapping(target = "displayStatus", ignore = true)
    @Mapping(target = "displayStatusName", ignore = true)
    @Mapping(target = "totalWeight", ignore = true)
    @Mapping(target = "criteriaCount", ignore = true)
    @Mapping(target = "semesterCount", ignore = true)
    @Mapping(target = "sheetCount", ignore = true)
    @Mapping(target = "canEdit", ignore = true)
    @Mapping(target = "canApply", ignore = true)
    @Mapping(target = "applyBlockedReason", ignore = true)
    @Mapping(target = "canChangeEffectiveFrom", ignore = true)
    @Mapping(target = "canCancelApply", ignore = true)
    @Mapping(target = "canDelete", ignore = true)
    @Mapping(target = "createdByName", ignore = true)
    @Mapping(target = "updatedByName", ignore = true)
    @Mapping(target = "groups", ignore = true)
    EvaluationTemplateResponse toResponse(EvaluationTemplate template);

    @Mapping(target = "displayStatus", ignore = true)
    @Mapping(target = "displayStatusName", ignore = true)
    @Mapping(target = "totalWeight", ignore = true)
    @Mapping(target = "criteriaCount", ignore = true)
    @Mapping(target = "isValid", ignore = true)
    @Mapping(target = "semesterCount", ignore = true)
    @Mapping(target = "sheetCount", ignore = true)
    @Mapping(target = "canDelete", ignore = true)
    @Mapping(target = "updatedByName", ignore = true)
    EvaluationTemplateSummaryResponse toSummaryResponse(EvaluationTemplate template);

    // Tổng trọng số, điểm tối đa và danh sách tiêu chí của nhóm do Service gán
    @Mapping(target = "totalWeight", ignore = true)
    @Mapping(target = "maxScore", ignore = true)
    @Mapping(target = "criteria", ignore = true)
    EvaluationCriteriaGroupResponse toGroupResponse(EvaluationCriteriaGroup group);

    // Điểm tối đa = weight * 10 / 100, không lưu DB
    @Mapping(target = "maxScore", expression = "java(TemplateTreeValidator.maxScore(criteria.getWeight()))")
    EvaluationCriteriaResponse toCriteriaResponse(EvaluationCriteria criteria);

    List<EvaluationCriteriaResponse> toListCriteriaResponse(List<EvaluationCriteria> criteria);
}
