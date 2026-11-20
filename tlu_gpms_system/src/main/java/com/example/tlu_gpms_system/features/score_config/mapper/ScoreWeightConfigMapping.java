package com.example.tlu_gpms_system.features.score_config.mapper;

import com.example.tlu_gpms_system.features.score_config.dto.request.ScoreWeightConfigCreationRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.ScoreWeightConfigResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.TemplateSemesterResponse;
import com.example.tlu_gpms_system.features.score_config.entity.ScoreWeightConfig;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

/**
 * Map cấu hình trọng số sang DTO. Trạng thái, cờ thao tác, tên người tạo / sửa do Service gán.
 */
@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ScoreWeightConfigMapping {

    // Tạo cấu hình Nháp: khoảng kỳ để trống, version do JPA quản lý, tên do Service chuẩn hóa
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "publicId", ignore = true)
    @Mapping(target = "fromSemester", ignore = true)
    @Mapping(target = "toSemester", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    ScoreWeightConfig toEntity(ScoreWeightConfigCreationRequest request);

    @Mapping(target = "displayStatus", ignore = true)
    @Mapping(target = "displayStatusName", ignore = true)
    @Mapping(target = "hasSubmittedSheets", ignore = true)
    @Mapping(target = "canEdit", ignore = true)
    @Mapping(target = "canApply", ignore = true)
    @Mapping(target = "canChangeFromSemester", ignore = true)
    @Mapping(target = "canChangeToSemester", ignore = true)
    @Mapping(target = "canCancelApply", ignore = true)
    @Mapping(target = "canDelete", ignore = true)
    @Mapping(target = "createdByName", ignore = true)
    @Mapping(target = "updatedByName", ignore = true)
    ScoreWeightConfigResponse toResponse(ScoreWeightConfig config);

    TemplateSemesterResponse toSemesterResponse(Semester semester);

    List<TemplateSemesterResponse> toListSemesterResponse(List<Semester> semesters);
}
