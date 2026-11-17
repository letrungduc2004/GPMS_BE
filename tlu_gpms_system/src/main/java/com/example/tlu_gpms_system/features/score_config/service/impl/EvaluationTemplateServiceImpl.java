package com.example.tlu_gpms_system.features.score_config.service.impl;

import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.EvaluationSheetService;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationCriteriaGroupRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationCriteriaRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateCreationRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateEffectiveFromRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateUpdateRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateApplyPreviewResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationCriteriaGroupResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateSummaryResponse;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import com.example.tlu_gpms_system.features.score_config.mapper.EvaluationTemplateMapping;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaGroupRepository;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaRepository;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationTemplateRepository;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationTemplateService;
import com.example.tlu_gpms_system.features.score_config.service.helper.TemplateStatusRules;
import com.example.tlu_gpms_system.features.score_config.service.helper.TemplateTreeValidator;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class EvaluationTemplateServiceImpl implements EvaluationTemplateService {

    private final EvaluationTemplateRepository evaluationTemplateRepository;
    private final EvaluationCriteriaGroupRepository evaluationCriteriaGroupRepository;
    private final EvaluationCriteriaRepository evaluationCriteriaRepository;
    private final EvaluationTemplateMapping evaluationTemplateMapping;
    // Phiếu chấm thuộc feature grade_capstone: chỉ gọi qua service, không inject repository
    private final EvaluationSheetService evaluationSheetService;
    private final AuthenticationService authenticationService;
    // SemesterServiceImpl đã phụ thuộc EvaluationTemplateService -> lấy SemesterService lúc dùng để tránh vòng lặp bean
    private final ObjectProvider<SemesterService> semesterServiceProvider;

    private static final int TEMPLATE_NAME_MAX_LENGTH = 255;
    private static final String CLONE_NAME_SUFFIX = " (bản sao)";

    // ===================== API cấu hình rubric =====================

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public List<EvaluationTemplateSummaryResponse> getAll(EvaluationType type) {
        if (type == null) {
            throw new AppException(ErrorCode.EVALUATION_TYPE_NULL);
        }
        List<EvaluationTemplate> templates = evaluationTemplateRepository.findAllByTypeForList(type);
        if (templates.isEmpty()) {
            return List.of();
        }

        // Lấy toàn bộ nhóm / tiêu chí / số đếm của các rubric bằng vài câu truy vấn gộp, tránh N+1
        List<Long> templateIds = templates.stream().map(EvaluationTemplate::getId).toList();
        Map<Long, List<EvaluationCriteriaGroup>> groupsByTemplateId = evaluationCriteriaGroupRepository
                .findByTemplateIdInOrderByDisplayOrderAsc(templateIds).stream()
                .collect(Collectors.groupingBy(g -> g.getTemplate().getId(), LinkedHashMap::new, Collectors.toList()));
        Map<Long, List<EvaluationCriteria>> criteriaByGroupId = groupCriteria(
                evaluationCriteriaRepository.findByTemplateIds(templateIds));
        Map<Long, Long> semesterCounts = countSemesters(templateIds);
        Map<Long, Long> sheetCounts = evaluationSheetService.countByTemplateIds(templateIds);

        LocalDate today = LocalDate.now();
        List<EvaluationTemplateSummaryResponse> result = new ArrayList<>();
        for (EvaluationTemplate template : templates) {
            List<EvaluationCriteriaGroup> groups = groupsByTemplateId.getOrDefault(template.getId(), List.of());
            List<EvaluationCriteria> criteria = criteriaOfGroups(groups, criteriaByGroupId);
            TemplateDisplayStatus status = TemplateStatusRules.resolveStatus(
                    template.getEffectiveFrom(), template.getEffectiveTo(), today);

            EvaluationTemplateSummaryResponse response = evaluationTemplateMapping.toSummaryResponse(template);
            response.setDisplayStatus(status);
            response.setDisplayStatusName(status.getDescription());
            response.setTotalWeight(TemplateTreeValidator.sumCriteriaWeights(criteria));
            response.setCriteriaCount(criteria.size());
            response.setIsValid(TemplateTreeValidator.applyBlockedReason(groups, criteriaByGroupId).isEmpty());
            response.setSemesterCount(semesterCounts.getOrDefault(template.getId(), 0L));
            response.setSheetCount(sheetCounts.getOrDefault(template.getId(), 0L));
            response.setCanDelete(TemplateStatusRules.canDelete(status));
            response.setUpdatedByName(fullName(template.getUpdatedBy()));
            result.add(response);
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public EvaluationTemplateResponse getDetail(UUID publicId) {
        EvaluationTemplate template = evaluationTemplateRepository.findDetailByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND));
        Long templateId = template.getId();

        List<EvaluationCriteriaGroup> groups = evaluationCriteriaGroupRepository
                .findByTemplateIdOrderByDisplayOrderAsc(templateId);
        Map<Long, List<EvaluationCriteria>> criteriaByGroupId = groupCriteria(
                evaluationCriteriaRepository.findByTemplateId(templateId));
        List<EvaluationCriteria> criteria = criteriaOfGroups(groups, criteriaByGroupId);

        long semesterCount = countSemesters(List.of(templateId)).getOrDefault(templateId, 0L);
        long sheetCount = evaluationSheetService.countByTemplateIds(List.of(templateId)).getOrDefault(templateId, 0L);
        boolean hasSheets = sheetCount > 0;
        boolean isLatest = evaluationTemplateRepository
                .findFirstByTypeAndEffectiveFromIsNotNullOrderByEffectiveFromDesc(template.getType())
                .map(latest -> latest.getId().equals(templateId))
                .orElse(false);

        TemplateDisplayStatus status = TemplateStatusRules.resolveStatus(
                template.getEffectiveFrom(), template.getEffectiveTo(), LocalDate.now());
        // Lý do chưa áp dụng được chỉ có nghĩa với rubric Nháp
        Optional<String> blockedReason = status == TemplateDisplayStatus.DRAFT
                ? TemplateTreeValidator.applyBlockedReason(groups, criteriaByGroupId)
                : Optional.empty();

        EvaluationTemplateResponse response = evaluationTemplateMapping.toResponse(template);
        response.setDisplayStatus(status);
        response.setDisplayStatusName(status.getDescription());
        response.setTotalWeight(TemplateTreeValidator.sumCriteriaWeights(criteria));
        response.setCriteriaCount(criteria.size());
        response.setSemesterCount(semesterCount);
        response.setSheetCount(sheetCount);
        response.setCanEdit(TemplateStatusRules.canEdit(status, hasSheets));
        response.setCanApply(TemplateStatusRules.canApply(status, blockedReason.isEmpty()));
        response.setApplyBlockedReason(blockedReason.orElse(null));
        response.setCanChangeEffectiveFrom(TemplateStatusRules.canChangeEffectiveFrom(status, isLatest, hasSheets));
        response.setCanCancelApply(TemplateStatusRules.canCancelApply(status, isLatest, hasSheets));
        response.setCanDelete(TemplateStatusRules.canDelete(status));
        response.setCreatedByName(fullName(template.getCreatedBy()));
        response.setUpdatedByName(fullName(template.getUpdatedBy()));
        response.setGroups(toGroupResponses(groups, criteriaByGroupId));
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public UUID create(EvaluationTemplateCreationRequest request) {
        Account currentAccount = authenticationService.getAccountInfo();

        // Rubric mới luôn là Nháp (effective_from = null), version do JPA tự đặt
        EvaluationTemplate template = evaluationTemplateMapping.toEntity(request);
        template.setName(requireText(request.getName(), ErrorCode.EVALUATION_TEMPLATE_NAME_EMPTY));
        template.setCreatedBy(currentAccount);
        template.setUpdatedBy(currentAccount);
        return evaluationTemplateRepository.save(template).getPublicId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public UUID clone(UUID publicId) {
        EvaluationTemplate source = findTemplate(publicId);
        Account currentAccount = authenticationService.getAccountInfo();

        // Bản sao luôn là Nháp cùng loại phiếu, không chép ngày áp dụng
        EvaluationTemplate copy = evaluationTemplateRepository.save(EvaluationTemplate.builder()
                .name(cloneName(source.getName()))
                .type(source.getType())
                .createdBy(currentAccount)
                .updatedBy(currentAccount)
                .build());

        List<EvaluationCriteriaGroup> sourceGroups = evaluationCriteriaGroupRepository
                .findByTemplateIdOrderByDisplayOrderAsc(source.getId());
        Map<Long, List<EvaluationCriteria>> sourceCriteria = groupCriteria(
                evaluationCriteriaRepository.findByTemplateId(source.getId()));

        List<EvaluationCriteria> copiedCriteria = new ArrayList<>();
        for (EvaluationCriteriaGroup sourceGroup : sourceGroups) {
            EvaluationCriteriaGroup copiedGroup = evaluationCriteriaGroupRepository.save(EvaluationCriteriaGroup.builder()
                    .template(copy)
                    .displayOrder(sourceGroup.getDisplayOrder())
                    .name(sourceGroup.getName())
                    .build());
            for (EvaluationCriteria sourceItem : sourceCriteria.getOrDefault(sourceGroup.getId(), List.of())) {
                copiedCriteria.add(EvaluationCriteria.builder()
                        .criteriaGroup(copiedGroup)
                        .displayOrder(sourceItem.getDisplayOrder())
                        .name(sourceItem.getName())
                        .weight(sourceItem.getWeight())
                        .build());
            }
        }
        evaluationCriteriaRepository.saveAll(copiedCriteria);
        return copy.getPublicId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void update(UUID publicId, EvaluationTemplateUpdateRequest request) {
        List<EvaluationCriteriaGroupRequest> groupRequests =
                request.getGroups() == null ? List.of() : request.getGroups();
        TemplateTreeValidator.validateTreeRequest(groupRequests);
        String name = requireText(request.getName(), ErrorCode.EVALUATION_TEMPLATE_NAME_EMPTY);

        EvaluationTemplate template = findTemplate(publicId);
        Long templateId = template.getId();
        TemplateDisplayStatus status = TemplateStatusRules.resolveStatus(
                template.getEffectiveFrom(), template.getEffectiveTo(), LocalDate.now());
        if (!TemplateStatusRules.canEdit(status, evaluationSheetService.existsByTemplate(templateId))) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_EDITABLE);
        }
        // FE đang giữ bản cũ (người khác đã lưu sau khi FE tải trang) -> không ghi đè
        if (!Objects.equals(request.getVersion(), template.getVersion())) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_VERSION_CONFLICT);
        }
        // Rubric Sắp áp dụng tới ngày sẽ tự thành Đang áp dụng -> sau khi sửa vẫn phải đủ điều kiện áp dụng như lúc Áp dụng (A8).
        // Rubric Nháp được lưu dở dang, chỉ kiểm tra khi bấm Áp dụng.
        if (status == TemplateDisplayStatus.SCHEDULED
                && TemplateTreeValidator.requestBlockedReason(groupRequests).isPresent()) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_READY_TO_APPLY);
        }

        Map<UUID, EvaluationCriteriaGroup> existingGroups = evaluationCriteriaGroupRepository
                .findByTemplateIdOrderByDisplayOrderAsc(templateId).stream()
                .collect(Collectors.toMap(EvaluationCriteriaGroup::getPublicId, Function.identity(),
                        (first, second) -> first, LinkedHashMap::new));
        Map<UUID, EvaluationCriteria> existingCriteria = evaluationCriteriaRepository
                .findByTemplateId(templateId).stream()
                .collect(Collectors.toMap(EvaluationCriteria::getPublicId, Function.identity(),
                        (first, second) -> first, LinkedHashMap::new));

        // publicId gửi lên phải là nhóm / tiêu chí của chính rubric này
        Set<UUID> keptCriteriaIds = new HashSet<>();
        for (EvaluationCriteriaGroupRequest groupRequest : groupRequests) {
            if (groupRequest.getPublicId() != null && !existingGroups.containsKey(groupRequest.getPublicId())) {
                throw new AppException(ErrorCode.EVALUATION_TREE_ITEM_INVALID);
            }
            for (EvaluationCriteriaRequest criteriaRequest : criteriaOf(groupRequest)) {
                if (criteriaRequest.getPublicId() == null) {
                    continue;
                }
                if (!existingCriteria.containsKey(criteriaRequest.getPublicId())) {
                    throw new AppException(ErrorCode.EVALUATION_TREE_ITEM_INVALID);
                }
                keptCriteriaIds.add(criteriaRequest.getPublicId());
            }
        }
        Set<UUID> keptGroupIds = groupRequests.stream()
                .map(EvaluationCriteriaGroupRequest::getPublicId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        // B1: xóa tiêu chí không còn trong request (rubric sửa được thì chưa có phiếu chấm nào trỏ tới)
        List<EvaluationCriteria> removedCriteria = existingCriteria.values().stream()
                .filter(criteria -> !keptCriteriaIds.contains(criteria.getPublicId()))
                .toList();
        if (!removedCriteria.isEmpty()) {
            evaluationCriteriaRepository.deleteAllInBatch(removedCriteria);
        }

        // B2: đổi display_order của mọi bản ghi còn lại sang số âm tạm thời rồi flush,
        // để khi đánh lại 1, 2, 3... không vướng unique (template_id, display_order) / (criteria_group_id, display_order)
        int tempOrder = 0;
        for (EvaluationCriteriaGroup group : existingGroups.values()) {
            group.setDisplayOrder(--tempOrder);
        }
        tempOrder = 0;
        for (EvaluationCriteria criteria : existingCriteria.values()) {
            if (keptCriteriaIds.contains(criteria.getPublicId())) {
                criteria.setDisplayOrder(--tempOrder);
            }
        }
        flushOrConflict();

        // B3: dựng lại cây theo đúng thứ tự trong request
        List<EvaluationCriteria> criteriaToSave = new ArrayList<>();
        for (int i = 0; i < groupRequests.size(); i++) {
            EvaluationCriteriaGroupRequest groupRequest = groupRequests.get(i);
            EvaluationCriteriaGroup group = groupRequest.getPublicId() == null
                    ? EvaluationCriteriaGroup.builder().template(template).build()
                    : existingGroups.get(groupRequest.getPublicId());
            group.setDisplayOrder(i + 1);
            group.setName(requireText(groupRequest.getName(), ErrorCode.EVALUATION_GROUP_NAME_EMPTY));
            group = evaluationCriteriaGroupRepository.save(group);

            List<EvaluationCriteriaRequest> criteriaRequests = criteriaOf(groupRequest);
            for (int j = 0; j < criteriaRequests.size(); j++) {
                EvaluationCriteriaRequest criteriaRequest = criteriaRequests.get(j);
                EvaluationCriteria criteria = criteriaRequest.getPublicId() == null
                        ? EvaluationCriteria.builder().build()
                        : existingCriteria.get(criteriaRequest.getPublicId());
                // Tiêu chí được phép chuyển sang nhóm khác trong cùng rubric
                criteria.setCriteriaGroup(group);
                criteria.setDisplayOrder(j + 1);
                criteria.setName(requireText(criteriaRequest.getName(), ErrorCode.EVALUATION_CRITERIA_NAME_EMPTY));
                criteria.setWeight(criteriaRequest.getWeight());
                criteriaToSave.add(criteria);
            }
        }
        evaluationCriteriaRepository.saveAll(criteriaToSave);

        // Cập nhật rubric: gán updatedAt để bản ghi chắc chắn thay đổi -> version tăng kể cả khi chỉ sửa cây
        template.setName(name);
        template.setUpdatedBy(authenticationService.getAccountInfo());
        template.setUpdatedAt(LocalDateTime.now());
        flushOrConflict();

        // B4: xóa nhóm không còn trong request (sau khi tiêu chí giữ lại đã chuyển sang nhóm khác)
        List<EvaluationCriteriaGroup> removedGroups = existingGroups.values().stream()
                .filter(group -> !keptGroupIds.contains(group.getPublicId()))
                .toList();
        if (!removedGroups.isEmpty()) {
            evaluationCriteriaGroupRepository.deleteAllInBatch(removedGroups);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void delete(UUID publicId) {
        EvaluationTemplate template = findTemplate(publicId);
        Long templateId = template.getId();
        TemplateDisplayStatus status = TemplateStatusRules.resolveStatus(
                template.getEffectiveFrom(), template.getEffectiveTo(), LocalDate.now());
        if (!TemplateStatusRules.canDelete(status)) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_DRAFT);
        }
        // Nháp bình thường không có học kỳ / phiếu trỏ tới, vẫn kiểm tra lại cho chắc
        boolean usedBySemester = countSemesters(List.of(templateId)).getOrDefault(templateId, 0L) > 0;
        if (usedBySemester || evaluationSheetService.existsByTemplate(templateId)) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_IN_USE);
        }

        // Xóa theo thứ tự con -> cha: tiêu chí, nhóm, rubric
        evaluationCriteriaRepository.deleteByTemplateId(templateId);
        evaluationCriteriaGroupRepository.deleteByTemplateId(templateId);
        evaluationTemplateRepository.delete(template);
    }

    // ===================== Vòng đời rubric (A7 - A10) =====================

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public EvaluationTemplateApplyPreviewResponse previewApply(UUID publicId, LocalDate effectiveFrom) {
        EvaluationTemplate template = findTemplate(publicId);
        List<EvaluationTemplate> applied = evaluationTemplateRepository
                .findByTypeAndEffectiveFromIsNotNullOrderByEffectiveFromDesc(template.getType());

        // Nháp -> xem trước Áp dụng; Sắp áp dụng -> xem trước Đổi ngày (cùng điều kiện với A9)
        TemplateDisplayStatus status = statusOf(template);
        EvaluationTemplate previous = status == TemplateDisplayStatus.DRAFT
                ? latestOf(applied)
                : previousOfScheduledLatest(template, applied);
        validateEffectiveFrom(effectiveFrom, previous);

        long assigned = 0;
        long kept = 0;
        for (Semester semester : semesterServiceProvider.getObject().findSemesterEntitiesStartingFrom(effectiveFrom)) {
            if (evaluationSheetService.existsBySemesterAndType(semester.getId(), template.getType())) {
                kept++;
            } else {
                assigned++;
            }
        }

        return EvaluationTemplateApplyPreviewResponse.builder()
                .effectiveFrom(effectiveFrom)
                .closingTemplatePublicId(previous == null ? null : previous.getPublicId())
                .closingTemplateName(previous == null ? null : previous.getName())
                .closingTemplateEffectiveFrom(previous == null ? null : previous.getEffectiveFrom())
                .closingTemplateEffectiveTo(previous == null ? null : effectiveFrom.minusDays(1))
                .assignedSemesterCount(assigned)
                .keptSemesterCount(kept)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void apply(UUID publicId, EvaluationTemplateEffectiveFromRequest request) {
        EvaluationTemplate template = findTemplate(publicId);
        if (statusOf(template) != TemplateDisplayStatus.DRAFT) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_DRAFT);
        }
        Map<Long, List<EvaluationCriteria>> criteriaByGroupId = groupCriteria(
                evaluationCriteriaRepository.findByTemplateId(template.getId()));
        List<EvaluationCriteriaGroup> groups = evaluationCriteriaGroupRepository
                .findByTemplateIdOrderByDisplayOrderAsc(template.getId());
        if (TemplateTreeValidator.applyBlockedReason(groups, criteriaByGroupId).isPresent()) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_READY_TO_APPLY);
        }

        // Khóa mọi rubric cùng loại (kể cả Nháp, nên tập khóa không rỗng) để 2 thao tác đồng thời không tạo
        // khoảng hiệu lực chồng lấn. Cùng rubric bị áp dụng 2 lần thì @Version chặn ở flushOrConflict.
        EvaluationTemplate previous = latestOf(evaluationTemplateRepository.lockAppliedByType(template.getType()));
        LocalDate effectiveFrom = request.getEffectiveFrom();
        validateEffectiveFrom(effectiveFrom, previous);

        if (previous != null) {
            previous.setEffectiveTo(effectiveFrom.minusDays(1));
        }
        template.setEffectiveFrom(effectiveFrom);
        template.setEffectiveTo(null);
        template.setUpdatedBy(authenticationService.getAccountInfo());
        flushOrConflict();

        semesterServiceProvider.getObject().reassignEvaluationTemplates(template.getType(), effectiveFrom);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void changeEffectiveFrom(UUID publicId, EvaluationTemplateEffectiveFromRequest request) {
        EvaluationTemplate template = findTemplate(publicId);
        List<EvaluationTemplate> applied = evaluationTemplateRepository.lockAppliedByType(template.getType());
        EvaluationTemplate previous = previousOfScheduledLatest(template, applied);
        LocalDate newFrom = request.getEffectiveFrom();
        validateEffectiveFrom(newFrom, previous);

        LocalDate oldFrom = template.getEffectiveFrom();
        if (previous != null) {
            previous.setEffectiveTo(newFrom.minusDays(1));
        }
        template.setEffectiveFrom(newFrom);
        template.setUpdatedBy(authenticationService.getAccountInfo());
        flushOrConflict();

        // Gán lại từ ngày sớm hơn trong 2 ngày: dời muộn -> các kỳ ở giữa quay về rubric cũ; dời sớm -> chuyển sang rubric này
        LocalDate reassignFrom = newFrom.isBefore(oldFrom) ? newFrom : oldFrom;
        semesterServiceProvider.getObject().reassignEvaluationTemplates(template.getType(), reassignFrom);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void cancelApply(UUID publicId) {
        EvaluationTemplate template = findTemplate(publicId);
        List<EvaluationTemplate> applied = evaluationTemplateRepository.lockAppliedByType(template.getType());
        EvaluationTemplate previous = previousOfScheduledLatest(template, applied);

        if (previous != null) {
            previous.setEffectiveTo(null);
        }
        template.setEffectiveFrom(null);
        template.setEffectiveTo(null);
        template.setUpdatedBy(authenticationService.getAccountInfo());
        flushOrConflict();

        // Chỉ các học kỳ đang trỏ tới rubric bị hủy quay về rubric liền trước (null nếu không có), học kỳ khác giữ nguyên
        semesterServiceProvider.getObject().replaceEvaluationTemplate(template.getType(), template.getId(), previous);
    }

    // ===================== Dùng nội bộ cho feature khác =====================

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
        return evaluationSheetService.existsBySemesterAndType(semesterId, type);
    }

    @Override
    @Transactional(readOnly = true)
    public EvaluationTemplate getTemplateEntity(UUID publicId) {
        return findTemplate(publicId);
    }

    @Override
    public TemplateDisplayStatus resolveDisplayStatus(EvaluationTemplate template) {
        return template == null ? null : statusOf(template);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvaluationCriteria> getCriteriaOfTemplate(Long templateId) {
        if (templateId == null) {
            return List.of();
        }
        return evaluationCriteriaRepository.findByTemplateId(templateId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Integer> countCriteriaByTemplateIds(Collection<Long> templateIds) {
        if (templateIds == null || templateIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Integer> result = new HashMap<>();
        for (EvaluationCriteria criteria : evaluationCriteriaRepository.findByTemplateIds(templateIds)) {
            result.merge(criteria.getCriteriaGroup().getTemplate().getId(), 1, Integer::sum);
        }
        return result;
    }

    // ===================== Hàm phụ =====================

    private TemplateDisplayStatus statusOf(EvaluationTemplate template) {
        return TemplateStatusRules.resolveStatus(template.getEffectiveFrom(), template.getEffectiveTo(), LocalDate.now());
    }

    private EvaluationTemplate latestOf(List<EvaluationTemplate> applied) {
        return applied.isEmpty() ? null : applied.get(0);
    }

    /**
     * Kiểm tra điều kiện Đổi ngày / Hủy áp dụng (Sắp áp dụng, mới nhất, chưa có phiếu) và trả rubric liền trước
     * (null nếu không có). applied: các rubric đã áp dụng cùng loại, mới nhất đứng đầu.
     */
    private EvaluationTemplate previousOfScheduledLatest(EvaluationTemplate template, List<EvaluationTemplate> applied) {
        if (statusOf(template) != TemplateDisplayStatus.SCHEDULED) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_SCHEDULED);
        }
        if (applied.isEmpty() || !applied.get(0).getId().equals(template.getId())) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_LATEST);
        }
        if (evaluationSheetService.existsByTemplate(template.getId())) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_HAS_SHEETS);
        }
        return applied.size() > 1 ? applied.get(1) : null;
    }

    // Ngày áp dụng: không ở quá khứ và phải sau ngày áp dụng của rubric liền trước
    private void validateEffectiveFrom(LocalDate effectiveFrom, EvaluationTemplate previous) {
        if (effectiveFrom == null) {
            throw new AppException(ErrorCode.EVALUATION_EFFECTIVE_FROM_NULL);
        }
        if (effectiveFrom.isBefore(LocalDate.now())
                || (previous != null && !effectiveFrom.isAfter(previous.getEffectiveFrom()))) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_EFFECTIVE_FROM_INVALID);
        }
    }

    private EvaluationTemplate findTemplate(UUID publicId) {
        return evaluationTemplateRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND));
    }

    // Chuẩn hóa chuỗi (xóa ký tự ẩn, gộp khoảng trắng); rỗng sau chuẩn hóa thì ném lỗi tương ứng
    private String requireText(String value, ErrorCode emptyError) {
        String normalized = TextNormalizer.normalize(value);
        if (normalized.isEmpty()) {
            throw new AppException(emptyError);
        }
        return normalized;
    }

    private List<EvaluationCriteriaRequest> criteriaOf(EvaluationCriteriaGroupRequest groupRequest) {
        return groupRequest.getCriteria() == null ? List.of() : groupRequest.getCriteria();
    }

    // Tên bản sao "<tên gốc> (bản sao)", cắt bớt tên gốc để không vượt 255 ký tự của cột name
    private String cloneName(String sourceName) {
        String base = sourceName == null ? "" : sourceName;
        int maxBaseLength = TEMPLATE_NAME_MAX_LENGTH - CLONE_NAME_SUFFIX.length();
        if (base.length() > maxBaseLength) {
            base = base.substring(0, maxBaseLength).trim();
        }
        return base + CLONE_NAME_SUFFIX;
    }

    // Flush ngay để lỗi optimistic lock (người khác lưu cùng lúc) trả 409 thay vì 500 lúc commit
    private void flushOrConflict() {
        try {
            evaluationTemplateRepository.flush();
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_VERSION_CONFLICT);
        }
    }

    // Gom tiêu chí theo id nhóm, giữ thứ tự truy vấn (nhóm rồi tiêu chí)
    private Map<Long, List<EvaluationCriteria>> groupCriteria(List<EvaluationCriteria> criteria) {
        return criteria.stream().collect(Collectors.groupingBy(
                c -> c.getCriteriaGroup().getId(), LinkedHashMap::new, Collectors.toList()));
    }

    private List<EvaluationCriteria> criteriaOfGroups(List<EvaluationCriteriaGroup> groups,
                                                      Map<Long, List<EvaluationCriteria>> criteriaByGroupId) {
        List<EvaluationCriteria> result = new ArrayList<>();
        for (EvaluationCriteriaGroup group : groups) {
            result.addAll(criteriaByGroupId.getOrDefault(group.getId(), List.of()));
        }
        return result;
    }

    private Map<Long, Long> countSemesters(Collection<Long> templateIds) {
        Map<Long, Long> result = new HashMap<>();
        for (Object[] row : evaluationTemplateRepository.countSemestersByTemplateIds(templateIds)) {
            result.put((Long) row[0], (Long) row[1]);
        }
        return result;
    }

    private List<EvaluationCriteriaGroupResponse> toGroupResponses(List<EvaluationCriteriaGroup> groups,
                                                                   Map<Long, List<EvaluationCriteria>> criteriaByGroupId) {
        List<EvaluationCriteriaGroupResponse> result = new ArrayList<>();
        for (EvaluationCriteriaGroup group : groups) {
            List<EvaluationCriteria> criteria = criteriaByGroupId.getOrDefault(group.getId(), List.of());
            BigDecimal totalWeight = TemplateTreeValidator.sumCriteriaWeights(criteria);

            EvaluationCriteriaGroupResponse response = evaluationTemplateMapping.toGroupResponse(group);
            response.setTotalWeight(totalWeight);
            response.setMaxScore(TemplateTreeValidator.maxScore(totalWeight));
            response.setCriteria(evaluationTemplateMapping.toListCriteriaResponse(criteria));
            result.add(response);
        }
        return result;
    }

    // Họ tên đầy đủ "Họ Tên"; null khi chưa có người tạo / sửa
    private String fullName(Account account) {
        if (account == null) {
            return null;
        }
        String name = Stream.of(account.getFirstName(), account.getLastName())
                .filter(part -> part != null && !part.isBlank())
                .map(String::trim)
                .collect(Collectors.joining(" "));
        return name.isEmpty() ? null : name;
    }
}
