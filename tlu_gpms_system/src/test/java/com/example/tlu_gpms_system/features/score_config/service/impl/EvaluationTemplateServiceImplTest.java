package com.example.tlu_gpms_system.features.score_config.service.impl;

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
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationCriteriaGroupResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateApplyPreviewResponse;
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
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class EvaluationTemplateServiceImplTest {

    @Mock
    private EvaluationTemplateRepository evaluationTemplateRepository;

    @Mock
    private EvaluationCriteriaGroupRepository evaluationCriteriaGroupRepository;

    @Mock
    private EvaluationCriteriaRepository evaluationCriteriaRepository;

    @Mock
    private EvaluationTemplateMapping evaluationTemplateMapping;

    @Mock
    private EvaluationSheetService evaluationSheetService;

    @Mock
    private AuthenticationService authenticationService;

    @Mock
    private ObjectProvider<SemesterService> semesterServiceProvider;

    @Mock
    private SemesterService semesterService;

    @InjectMocks
    private EvaluationTemplateServiceImpl evaluationTemplateService;

    // Trạng thái rubric tính theo LocalDate.now() trong service -> dữ liệu test dùng ngày tương đối so với hôm nay
    private static final LocalDate TODAY = LocalDate.now();
    private static final UUID TEMPLATE_ID = UUID.randomUUID();

    // ===== Hàm dựng dữ liệu test =====

    private static Account account() {
        return Account.builder().id(5L).firstName("Nguyễn Văn").lastName("A").build();
    }

    private static EvaluationTemplate template(long id, LocalDate from, LocalDate to) {
        return EvaluationTemplate.builder()
                .id(id).name("Rubric HD").type(EvaluationType.ADVISOR)
                .effectiveFrom(from).effectiveTo(to).version(1L).build();
    }

    private static EvaluationCriteriaGroup group(long id, EvaluationTemplate template, int order, String name) {
        return EvaluationCriteriaGroup.builder().id(id).template(template).displayOrder(order).name(name).build();
    }

    private static EvaluationCriteria criteria(long id, EvaluationCriteriaGroup group, int order, String name, String weight) {
        return EvaluationCriteria.builder().id(id).criteriaGroup(group).displayOrder(order)
                .name(name).weight(new BigDecimal(weight)).build();
    }

    private static EvaluationTemplateUpdateRequest updateRequest(String name, Long version,
                                                                 EvaluationCriteriaGroupRequest... groups) {
        return EvaluationTemplateUpdateRequest.builder()
                .name(name).version(version).groups(new ArrayList<>(List.of(groups))).build();
    }

    private static EvaluationCriteriaGroupRequest groupRequest(UUID publicId, String name,
                                                               EvaluationCriteriaRequest... criteria) {
        return EvaluationCriteriaGroupRequest.builder()
                .publicId(publicId).name(name).criteria(new ArrayList<>(List.of(criteria))).build();
    }

    private static EvaluationCriteriaRequest criteriaRequest(UUID publicId, String name, String weight) {
        return EvaluationCriteriaRequest.builder().publicId(publicId).name(name).weight(new BigDecimal(weight)).build();
    }

    private static EvaluationTemplateEffectiveFromRequest fromRequest(LocalDate from) {
        return EvaluationTemplateEffectiveFromRequest.builder().effectiveFrom(from).build();
    }

    private static List<Object[]> semesterCountRow(long templateId, long count) {
        List<Object[]> rows = new ArrayList<>();
        rows.add(new Object[]{templateId, count});
        return rows;
    }

    // ===== findEffectiveTemplate =====

    @Test
    @UnitTestCase(id = "UTC361", method = "findEffectiveTemplate", type = Type.NORMAL,
            precondition = "evaluationTemplateRepository.findEffective(ADVISOR, 2027-02-01) trả rubric \"Rubric HD 2027\"",
            input = "type = ADVISOR; date = 2027-02-01",
            returns = "Optional chứa rubric \"Rubric HD 2027\"")
    void UTC361_findEffectiveTemplate_found_returnTemplate() {
        EvaluationTemplate rubric = EvaluationTemplate.builder()
                .id(1L).type(EvaluationType.ADVISOR).name("Rubric HD 2027").build();
        when(evaluationTemplateRepository.findEffective(EvaluationType.ADVISOR, LocalDate.of(2027, 2, 1)))
                .thenReturn(Optional.of(rubric));

        Optional<EvaluationTemplate> result =
                evaluationTemplateService.findEffectiveTemplate(EvaluationType.ADVISOR, LocalDate.of(2027, 2, 1));

        assertThat(result).containsSame(rubric);
    }

    @Test
    @UnitTestCase(id = "UTC362", method = "findEffectiveTemplate", type = Type.NORMAL,
            precondition = "Chưa có rubric EXAMINER nào hiệu lực tại 2027-02-01 (findEffective trả rỗng)",
            input = "type = EXAMINER; date = 2027-02-01",
            returns = "Optional rỗng")
    void UTC362_findEffectiveTemplate_notFound_returnEmpty() {
        when(evaluationTemplateRepository.findEffective(EvaluationType.EXAMINER, LocalDate.of(2027, 2, 1)))
                .thenReturn(Optional.empty());

        assertThat(evaluationTemplateService.findEffectiveTemplate(EvaluationType.EXAMINER, LocalDate.of(2027, 2, 1)))
                .isEmpty();
    }

    @Test
    @UnitTestCase(id = "UTC363", method = "findEffectiveTemplate", type = Type.ABNORMAL,
            input = "type = COUNCIL; date = null",
            returns = "Optional rỗng; không truy vấn repository")
    void UTC363_findEffectiveTemplate_nullDate_returnEmpty() {
        assertThat(evaluationTemplateService.findEffectiveTemplate(EvaluationType.COUNCIL, null)).isEmpty();

        verifyNoInteractions(evaluationTemplateRepository);
    }

    // ===== hasSheets =====

    @Test
    @UnitTestCase(id = "UTC364", method = "hasSheets", type = Type.NORMAL,
            precondition = "evaluationSheetService.existsBySemesterAndType(10, COUNCIL) trả true",
            input = "semesterId = 10; type = COUNCIL",
            returns = "true")
    void UTC364_hasSheets_sheetExists_returnTrue() {
        when(evaluationSheetService.existsBySemesterAndType(10L, EvaluationType.COUNCIL)).thenReturn(true);

        assertThat(evaluationTemplateService.hasSheets(10L, EvaluationType.COUNCIL)).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC365", method = "hasSheets", type = Type.ABNORMAL,
            input = "semesterId = null; type = ADVISOR",
            returns = "false; không gọi EvaluationSheetService")
    void UTC365_hasSheets_nullSemesterId_returnFalse() {
        assertThat(evaluationTemplateService.hasSheets(null, EvaluationType.ADVISOR)).isFalse();

        verifyNoInteractions(evaluationSheetService);
    }

    // ===== getAll (A1) =====

    @Test
    @UnitTestCase(id = "UTC479", method = "getAll", type = Type.ABNORMAL,
            input = "type = null",
            exception = "AppException: EVALUATION_TYPE_NULL (\"Vui lòng chọn loại phiếu chấm\")")
    void UTC479_getAll_nullType_throwAppException() {
        assertThatThrownBy(() -> evaluationTemplateService.getAll(null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TYPE_NULL);
        verifyNoInteractions(evaluationTemplateRepository);
    }

    @Test
    @UnitTestCase(id = "UTC480", method = "getAll", type = Type.BOUNDARY,
            precondition = "findAllByTypeForList(ADVISOR) trả danh sách rỗng",
            input = "type = ADVISOR",
            returns = "Danh sách rỗng; không truy vấn nhóm tiêu chí / phiếu chấm")
    void UTC480_getAll_noTemplate_returnEmptyList() {
        when(evaluationTemplateRepository.findAllByTypeForList(EvaluationType.ADVISOR)).thenReturn(List.of());

        assertThat(evaluationTemplateService.getAll(EvaluationType.ADVISOR)).isEmpty();
        verifyNoInteractions(evaluationCriteriaGroupRepository, evaluationSheetService);
    }

    @Test
    @UnitTestCase(id = "UTC481", method = "getAll", type = Type.NORMAL,
            precondition = "1 rubric Nháp (id 1, người sửa \"Nguyễn Văn A\"), 1 nhóm gồm 2 tiêu chí 60% + 40%, được 2 học kỳ dùng, chưa có phiếu",
            input = "type = ADVISOR",
            returns = "1 dòng: displayStatus DRAFT (\"Nháp\"), totalWeight 100, criteriaCount 2, isValid true, semesterCount 2, sheetCount 0, canDelete true, updatedByName \"Nguyễn Văn A\"")
    void UTC481_getAll_oneDraftTemplate_returnSummary() {
        EvaluationTemplate draft = template(1L, null, null);
        draft.setUpdatedBy(account());
        EvaluationCriteriaGroup g1 = group(11L, draft, 1, "Nội dung");
        when(evaluationTemplateRepository.findAllByTypeForList(EvaluationType.ADVISOR)).thenReturn(List.of(draft));
        when(evaluationCriteriaGroupRepository.findByTemplateIdInOrderByDisplayOrderAsc(List.of(1L))).thenReturn(List.of(g1));
        when(evaluationCriteriaRepository.findByTemplateIds(List.of(1L))).thenReturn(List.of(
                criteria(101L, g1, 1, "Bố cục", "60"), criteria(102L, g1, 2, "Kết quả", "40")));
        when(evaluationTemplateRepository.countSemestersByTemplateIds(List.of(1L))).thenReturn(semesterCountRow(1L, 2L));
        when(evaluationSheetService.countByTemplateIds(List.of(1L))).thenReturn(Map.of());
        when(evaluationTemplateMapping.toSummaryResponse(draft)).thenReturn(new EvaluationTemplateSummaryResponse());

        List<EvaluationTemplateSummaryResponse> result = evaluationTemplateService.getAll(EvaluationType.ADVISOR);

        assertThat(result).hasSize(1);
        EvaluationTemplateSummaryResponse row = result.get(0);
        assertThat(row.getDisplayStatus()).isEqualTo(TemplateDisplayStatus.DRAFT);
        assertThat(row.getDisplayStatusName()).isEqualTo("Nháp");
        assertThat(row.getTotalWeight()).isEqualByComparingTo("100");
        assertThat(row.getCriteriaCount()).isEqualTo(2);
        assertThat(row.getIsValid()).isTrue();
        assertThat(row.getSemesterCount()).isEqualTo(2L);
        assertThat(row.getSheetCount()).isEqualTo(0L);
        assertThat(row.getCanDelete()).isTrue();
        assertThat(row.getUpdatedByName()).isEqualTo("Nguyễn Văn A");
    }

    // ===== getDetail (A2) =====

    @Test
    @UnitTestCase(id = "UTC482", method = "getDetail", type = Type.ABNORMAL,
            precondition = "findDetailByPublicId trả rỗng",
            input = "publicId = <uuid không tồn tại>",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_FOUND (\"Không tìm thấy rubric chấm điểm\")")
    void UTC482_getDetail_notFound_throwAppException() {
        when(evaluationTemplateRepository.findDetailByPublicId(TEMPLATE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> evaluationTemplateService.getDetail(TEMPLATE_ID))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC483", method = "getDetail", type = Type.NORMAL,
            precondition = "Rubric Sắp áp dụng (áp dụng từ hôm nay + 10), là rubric mới nhất cùng loại, chưa có phiếu; 1 nhóm có 1 tiêu chí 100%",
            input = "publicId = <uuid rubric>",
            returns = "displayStatus SCHEDULED; canEdit true, canApply false, applyBlockedReason null, canChangeEffectiveFrom true, canCancelApply true, canDelete false; nhóm có maxScore 10")
    void UTC483_getDetail_scheduledLatest_returnFlags() {
        EvaluationTemplate scheduled = template(1L, TODAY.plusDays(10), null);
        EvaluationCriteriaGroup g1 = group(11L, scheduled, 1, "Nội dung");
        EvaluationCriteria c1 = criteria(101L, g1, 1, "Kết quả", "100");
        when(evaluationTemplateRepository.findDetailByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(scheduled));
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L)).thenReturn(List.of(g1));
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of(c1));
        when(evaluationTemplateRepository.countSemestersByTemplateIds(List.of(1L))).thenReturn(List.of());
        when(evaluationSheetService.countByTemplateIds(List.of(1L))).thenReturn(Map.of());
        when(evaluationTemplateRepository.findFirstByTypeAndEffectiveFromIsNotNullOrderByEffectiveFromDesc(EvaluationType.ADVISOR))
                .thenReturn(Optional.of(scheduled));
        when(evaluationTemplateMapping.toResponse(scheduled)).thenReturn(new EvaluationTemplateResponse());
        when(evaluationTemplateMapping.toGroupResponse(g1)).thenReturn(new EvaluationCriteriaGroupResponse());
        when(evaluationTemplateMapping.toListCriteriaResponse(List.of(c1))).thenReturn(List.of());

        EvaluationTemplateResponse result = evaluationTemplateService.getDetail(TEMPLATE_ID);

        assertThat(result.getDisplayStatus()).isEqualTo(TemplateDisplayStatus.SCHEDULED);
        assertThat(result.getCanEdit()).isTrue();
        assertThat(result.getCanApply()).isFalse();
        assertThat(result.getApplyBlockedReason()).isNull();
        assertThat(result.getCanChangeEffectiveFrom()).isTrue();
        assertThat(result.getCanCancelApply()).isTrue();
        assertThat(result.getCanDelete()).isFalse();
        assertThat(result.getGroups()).hasSize(1);
        assertThat(result.getGroups().get(0).getMaxScore()).isEqualByComparingTo("10");
    }

    @Test
    @UnitTestCase(id = "UTC484", method = "getDetail", type = Type.BOUNDARY,
            precondition = "Rubric Nháp chưa có nhóm tiêu chí nào; chưa có rubric nào đã áp dụng cùng loại",
            input = "publicId = <uuid rubric>",
            returns = "displayStatus DRAFT; canEdit true, canApply false, canDelete true, groups rỗng",
            log = "applyBlockedReason = \"Rubric chưa có nhóm tiêu chí nào\"")
    void UTC484_getDetail_draftNoGroup_returnBlockedReason() {
        EvaluationTemplate draft = template(1L, null, null);
        when(evaluationTemplateRepository.findDetailByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(draft));
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L)).thenReturn(List.of());
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of());
        when(evaluationTemplateRepository.countSemestersByTemplateIds(List.of(1L))).thenReturn(List.of());
        when(evaluationSheetService.countByTemplateIds(List.of(1L))).thenReturn(Map.of());
        when(evaluationTemplateRepository.findFirstByTypeAndEffectiveFromIsNotNullOrderByEffectiveFromDesc(EvaluationType.ADVISOR))
                .thenReturn(Optional.empty());
        when(evaluationTemplateMapping.toResponse(draft)).thenReturn(new EvaluationTemplateResponse());

        EvaluationTemplateResponse result = evaluationTemplateService.getDetail(TEMPLATE_ID);

        assertThat(result.getDisplayStatus()).isEqualTo(TemplateDisplayStatus.DRAFT);
        assertThat(result.getCanEdit()).isTrue();
        assertThat(result.getCanApply()).isFalse();
        assertThat(result.getApplyBlockedReason()).isEqualTo("Rubric chưa có nhóm tiêu chí nào");
        assertThat(result.getCanDelete()).isTrue();
        assertThat(result.getGroups()).isEmpty();
    }

    // ===== create (A3) =====

    @Test
    @UnitTestCase(id = "UTC485", method = "create", type = Type.NORMAL,
            precondition = "getAccountInfo trả tài khoản TBM id 5; repository.save trả lại entity được lưu",
            input = "request = {type: ADVISOR, name: \"  Rubric   HD  2027 \"}",
            returns = "publicId của rubric mới; entity lưu có name \"Rubric HD 2027\" (đã chuẩn hóa), createdBy = updatedBy = tài khoản hiện tại, effectiveFrom null (Nháp)")
    void UTC485_create_validRequest_saveDraft() {
        EvaluationTemplateCreationRequest request = EvaluationTemplateCreationRequest.builder()
                .type(EvaluationType.ADVISOR).name("  Rubric   HD  2027 ").build();
        Account current = account();
        EvaluationTemplate entity = EvaluationTemplate.builder().type(EvaluationType.ADVISOR).name(request.getName()).build();
        when(authenticationService.getAccountInfo()).thenReturn(current);
        when(evaluationTemplateMapping.toEntity(request)).thenReturn(entity);
        when(evaluationTemplateRepository.save(any(EvaluationTemplate.class))).thenAnswer(inv -> inv.getArgument(0));

        UUID result = evaluationTemplateService.create(request);

        ArgumentCaptor<EvaluationTemplate> captor = ArgumentCaptor.forClass(EvaluationTemplate.class);
        verify(evaluationTemplateRepository).save(captor.capture());
        EvaluationTemplate saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Rubric HD 2027");
        assertThat(saved.getCreatedBy()).isSameAs(current);
        assertThat(saved.getUpdatedBy()).isSameAs(current);
        assertThat(saved.getEffectiveFrom()).isNull();
        assertThat(result).isEqualTo(saved.getPublicId());
    }

    @Test
    @UnitTestCase(id = "UTC486", method = "create", type = Type.ABNORMAL,
            precondition = "getAccountInfo trả tài khoản TBM",
            input = "request = {type: ADVISOR, name: \"   \"}",
            exception = "AppException: EVALUATION_TEMPLATE_NAME_EMPTY (\"Tên rubric không được để trống\")")
    void UTC486_create_blankName_throwAppException() {
        EvaluationTemplateCreationRequest request = EvaluationTemplateCreationRequest.builder()
                .type(EvaluationType.ADVISOR).name("   ").build();
        when(authenticationService.getAccountInfo()).thenReturn(account());
        when(evaluationTemplateMapping.toEntity(request)).thenReturn(new EvaluationTemplate());

        assertThatThrownBy(() -> evaluationTemplateService.create(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NAME_EMPTY);
        verify(evaluationTemplateRepository, never()).save(any());
    }

    // ===== clone (A4) =====

    @Test
    @UnitTestCase(id = "UTC487", method = "clone", type = Type.ABNORMAL,
            precondition = "findByPublicId trả rỗng",
            input = "publicId = <uuid không tồn tại>",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_FOUND (\"Không tìm thấy rubric chấm điểm\")")
    void UTC487_clone_notFound_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> evaluationTemplateService.clone(TEMPLATE_ID))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND);
        verifyNoInteractions(authenticationService);
        verify(evaluationTemplateRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC488", method = "clone", type = Type.NORMAL,
            precondition = "Rubric gốc \"Rubric HD\" đang áp dụng, có nhóm \"Trình bày\" gồm 2 tiêu chí 40% và 60%",
            input = "publicId = <uuid rubric gốc>",
            returns = "publicId bản sao; bản sao tên \"Rubric HD (bản sao)\", cùng loại ADVISOR, không có ngày áp dụng; chép 1 nhóm \"Trình bày\" và 2 tiêu chí giữ nguyên tên, thứ tự, trọng số")
    void UTC488_clone_withTree_copyGroupsAndCriteria() {
        EvaluationTemplate source = template(1L, TODAY.minusDays(30), null);
        EvaluationCriteriaGroup g1 = group(11L, source, 1, "Trình bày");
        Account current = account();
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(source));
        when(authenticationService.getAccountInfo()).thenReturn(current);
        when(evaluationTemplateRepository.save(any(EvaluationTemplate.class))).thenAnswer(inv -> inv.getArgument(0));
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L)).thenReturn(List.of(g1));
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of(
                criteria(101L, g1, 1, "Bố cục", "40"), criteria(102L, g1, 2, "Hình thức", "60")));
        when(evaluationCriteriaGroupRepository.save(any(EvaluationCriteriaGroup.class))).thenAnswer(inv -> inv.getArgument(0));

        UUID result = evaluationTemplateService.clone(TEMPLATE_ID);

        ArgumentCaptor<EvaluationTemplate> templateCaptor = ArgumentCaptor.forClass(EvaluationTemplate.class);
        verify(evaluationTemplateRepository).save(templateCaptor.capture());
        EvaluationTemplate copy = templateCaptor.getValue();
        assertThat(copy.getName()).isEqualTo("Rubric HD (bản sao)");
        assertThat(copy.getType()).isEqualTo(EvaluationType.ADVISOR);
        assertThat(copy.getEffectiveFrom()).isNull();
        assertThat(copy.getEffectiveTo()).isNull();
        assertThat(copy.getCreatedBy()).isSameAs(current);
        assertThat(result).isEqualTo(copy.getPublicId()).isNotEqualTo(source.getPublicId());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<EvaluationCriteria>> criteriaCaptor = ArgumentCaptor.forClass(List.class);
        verify(evaluationCriteriaRepository).saveAll(criteriaCaptor.capture());
        List<EvaluationCriteria> copied = criteriaCaptor.getValue();
        assertThat(copied).extracting(EvaluationCriteria::getName).containsExactly("Bố cục", "Hình thức");
        assertThat(copied).extracting(EvaluationCriteria::getDisplayOrder).containsExactly(1, 2);
        assertThat(copied.get(0).getWeight()).isEqualByComparingTo("40");
        assertThat(copied.get(1).getWeight()).isEqualByComparingTo("60");
        EvaluationCriteriaGroup copiedGroup = copied.get(0).getCriteriaGroup();
        assertThat(copiedGroup).isNotSameAs(g1);
        assertThat(copiedGroup.getName()).isEqualTo("Trình bày");
        assertThat(copiedGroup.getTemplate()).isSameAs(copy);
    }

    @Test
    @UnitTestCase(id = "UTC489", method = "clone", type = Type.BOUNDARY,
            precondition = "Rubric gốc có tên dài đúng 255 ký tự, chưa có nhóm tiêu chí",
            input = "publicId = <uuid rubric gốc>",
            returns = "Tên bản sao dài đúng 255 ký tự, kết thúc bằng \" (bản sao)\" (tên gốc bị cắt bớt)")
    void UTC489_clone_maxLengthName_truncateName() {
        EvaluationTemplate source = template(1L, null, null);
        source.setName("A".repeat(255));
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(source));
        when(authenticationService.getAccountInfo()).thenReturn(account());
        when(evaluationTemplateRepository.save(any(EvaluationTemplate.class))).thenAnswer(inv -> inv.getArgument(0));
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L)).thenReturn(List.of());
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of());

        evaluationTemplateService.clone(TEMPLATE_ID);

        ArgumentCaptor<EvaluationTemplate> captor = ArgumentCaptor.forClass(EvaluationTemplate.class);
        verify(evaluationTemplateRepository).save(captor.capture());
        String name = captor.getValue().getName();
        assertThat(name).hasSize(255).endsWith(" (bản sao)");
    }

    // ===== update (A5) =====

    @Test
    @UnitTestCase(id = "UTC490", method = "update", type = Type.ABNORMAL,
            precondition = "Rubric Đang áp dụng (áp dụng từ hôm nay - 10)",
            input = "publicId = <uuid rubric>; request = {name: \"Rubric HD\", version: 1, groups: []}",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_EDITABLE (\"Chỉ được sửa nội dung rubric Nháp hoặc rubric Sắp áp dụng chưa có phiếu chấm. Muốn thay đổi, hãy nhân bản để tạo rubric mới\")")
    void UTC490_update_activeTemplate_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID))
                .thenReturn(Optional.of(template(1L, TODAY.minusDays(10), null)));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);

        assertThatThrownBy(() -> evaluationTemplateService.update(TEMPLATE_ID, updateRequest("Rubric HD", 1L)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_EDITABLE);
        verifyNoInteractions(evaluationCriteriaGroupRepository, evaluationCriteriaRepository);
    }

    @Test
    @UnitTestCase(id = "UTC491", method = "update", type = Type.ABNORMAL,
            precondition = "Rubric Sắp áp dụng (từ hôm nay + 10) nhưng đã có phiếu chấm dùng",
            input = "publicId = <uuid rubric>; request = {name: \"Rubric HD\", version: 1, groups: []}",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_EDITABLE (\"Chỉ được sửa nội dung rubric Nháp hoặc rubric Sắp áp dụng chưa có phiếu chấm. Muốn thay đổi, hãy nhân bản để tạo rubric mới\")")
    void UTC491_update_scheduledWithSheets_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID))
                .thenReturn(Optional.of(template(1L, TODAY.plusDays(10), null)));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(true);

        assertThatThrownBy(() -> evaluationTemplateService.update(TEMPLATE_ID, updateRequest("Rubric HD", 1L)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_EDITABLE);
        verifyNoInteractions(evaluationCriteriaGroupRepository, evaluationCriteriaRepository);
    }

    @Test
    @UnitTestCase(id = "UTC492", method = "update", type = Type.ABNORMAL,
            precondition = "Rubric Nháp đang có version 2 (người khác đã lưu sau khi FE tải trang)",
            input = "publicId = <uuid rubric>; request = {name: \"Rubric HD\", version: 1, groups: []}",
            exception = "AppException: EVALUATION_TEMPLATE_VERSION_CONFLICT (\"Rubric đã được người khác cập nhật, vui lòng tải lại trang trước khi lưu\")")
    void UTC492_update_versionMismatch_throwAppException() {
        EvaluationTemplate draft = template(1L, null, null);
        draft.setVersion(2L);
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(draft));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);

        assertThatThrownBy(() -> evaluationTemplateService.update(TEMPLATE_ID, updateRequest("Rubric HD", 1L)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_VERSION_CONFLICT);
        verifyNoInteractions(evaluationCriteriaGroupRepository, evaluationCriteriaRepository);
    }

    @Test
    @UnitTestCase(id = "UTC493", method = "update", type = Type.ABNORMAL,
            precondition = "Rubric Nháp version 1 có 1 nhóm G1; request gửi nhóm có publicId không thuộc rubric",
            input = "publicId = <uuid rubric>; request = {name: \"Rubric HD\", version: 1, groups: [{publicId: <uuid lạ>, name: \"Nhóm lạ\"}]}",
            exception = "AppException: EVALUATION_TREE_ITEM_INVALID (\"Nhóm tiêu chí hoặc tiêu chí không thuộc rubric này, hoặc bị gửi trùng\")")
    void UTC493_update_foreignGroupId_throwAppException() {
        EvaluationTemplate draft = template(1L, null, null);
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(draft));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L))
                .thenReturn(List.of(group(11L, draft, 1, "Nội dung")));
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of());

        EvaluationTemplateUpdateRequest request = updateRequest("Rubric HD", 1L,
                groupRequest(UUID.randomUUID(), "Nhóm lạ"));

        assertThatThrownBy(() -> evaluationTemplateService.update(TEMPLATE_ID, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TREE_ITEM_INVALID);
        verify(evaluationCriteriaRepository, never()).deleteAllInBatch(any());
        verify(evaluationTemplateRepository, never()).flush();
    }

    @Test
    @UnitTestCase(id = "UTC494", method = "update", type = Type.ABNORMAL,
            input = "publicId = <uuid rubric>; request = {name: \"Rubric HD\", version: 1, groups: [{publicId: X}, {publicId: X}]} (2 nhóm trùng publicId)",
            exception = "AppException: EVALUATION_TREE_ITEM_INVALID (\"Nhóm tiêu chí hoặc tiêu chí không thuộc rubric này, hoặc bị gửi trùng\")",
            returns = "Không truy vấn repository")
    void UTC494_update_duplicateGroupIds_throwAppException() {
        UUID duplicated = UUID.randomUUID();
        EvaluationTemplateUpdateRequest request = updateRequest("Rubric HD", 1L,
                groupRequest(duplicated, "Nhóm 1"), groupRequest(duplicated, "Nhóm 2"));

        assertThatThrownBy(() -> evaluationTemplateService.update(TEMPLATE_ID, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TREE_ITEM_INVALID);
        verifyNoInteractions(evaluationTemplateRepository);
    }

    @Test
    @UnitTestCase(id = "UTC495", method = "update", type = Type.ABNORMAL,
            input = "publicId = <uuid rubric>; request = {name: \"  \", version: 1, groups: []}",
            exception = "AppException: EVALUATION_TEMPLATE_NAME_EMPTY (\"Tên rubric không được để trống\")",
            returns = "Không truy vấn repository")
    void UTC495_update_blankName_throwAppException() {
        assertThatThrownBy(() -> evaluationTemplateService.update(TEMPLATE_ID, updateRequest("  ", 1L)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NAME_EMPTY);
        verifyNoInteractions(evaluationTemplateRepository);
    }

    @Test
    @UnitTestCase(id = "UTC496", method = "update", type = Type.NORMAL,
            precondition = "Rubric Nháp version 1 có nhóm G1 gồm tiêu chí C1 (40%) và C2 (60%)",
            input = "publicId = <uuid rubric>; request = {name: \"Rubric HD mới\", version: 1, groups: [{publicId: G1, name: \"Nội dung\", criteria: [{publicId: C1, name: \"Bố cục\", weight: 50}, {publicId: null, name: \"Mới\", weight: 50}]}]}",
            returns = "void; xóa C2 (deleteAllInBatch), lưu C1 (thứ tự 1, 50%) và tiêu chí mới (thứ tự 2, 50%) vào G1; rubric đổi tên \"Rubric HD mới\", updatedBy = tài khoản hiện tại; flush 2 lần; không xóa nhóm")
    void UTC496_update_validTree_rebuildTree() {
        EvaluationTemplate draft = template(1L, null, null);
        EvaluationCriteriaGroup g1 = group(11L, draft, 1, "Cũ");
        EvaluationCriteria c1 = criteria(101L, g1, 1, "Bố cục cũ", "40");
        EvaluationCriteria c2 = criteria(102L, g1, 2, "Kết quả", "60");
        Account current = account();
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(draft));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L)).thenReturn(List.of(g1));
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of(c1, c2));
        when(evaluationCriteriaGroupRepository.save(any(EvaluationCriteriaGroup.class))).thenAnswer(inv -> inv.getArgument(0));
        when(authenticationService.getAccountInfo()).thenReturn(current);

        EvaluationTemplateUpdateRequest request = updateRequest("Rubric HD mới", 1L,
                groupRequest(g1.getPublicId(), "Nội dung",
                        criteriaRequest(c1.getPublicId(), "Bố cục", "50"),
                        criteriaRequest(null, "Mới", "50")));

        evaluationTemplateService.update(TEMPLATE_ID, request);

        verify(evaluationCriteriaRepository).deleteAllInBatch(List.of(c2));
        verify(evaluationTemplateRepository, times(2)).flush();
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<EvaluationCriteria>> captor = ArgumentCaptor.forClass(List.class);
        verify(evaluationCriteriaRepository).saveAll(captor.capture());
        List<EvaluationCriteria> saved = captor.getValue();
        assertThat(saved).hasSize(2);
        assertThat(saved.get(0)).isSameAs(c1);
        assertThat(saved.get(0).getDisplayOrder()).isEqualTo(1);
        assertThat(saved.get(0).getName()).isEqualTo("Bố cục");
        assertThat(saved.get(0).getWeight()).isEqualByComparingTo("50");
        assertThat(saved.get(1).getName()).isEqualTo("Mới");
        assertThat(saved.get(1).getDisplayOrder()).isEqualTo(2);
        assertThat(saved.get(1).getCriteriaGroup()).isSameAs(g1);
        assertThat(g1.getDisplayOrder()).isEqualTo(1);
        assertThat(g1.getName()).isEqualTo("Nội dung");
        assertThat(draft.getName()).isEqualTo("Rubric HD mới");
        assertThat(draft.getUpdatedBy()).isSameAs(current);
        assertThat(draft.getUpdatedAt()).isNotNull();
        verify(evaluationCriteriaGroupRepository, never()).deleteAllInBatch(any());
    }

    @Test
    @UnitTestCase(id = "UTC497", method = "update", type = Type.NORMAL,
            precondition = "Rubric Nháp version 1 có nhóm G1 (tiêu chí C1) và nhóm G2 (tiêu chí C2)",
            input = "publicId = <uuid rubric>; request = {name: \"Rubric HD\", version: 1, groups: [{publicId: G1, name: \"Nội dung\", criteria: [C1 50%, C2 50%]}]} (bỏ G2, chuyển C2 sang G1)",
            returns = "void; không xóa tiêu chí nào; C2 chuyển sang G1 với thứ tự 2; xóa nhóm G2 (deleteAllInBatch)")
    void UTC497_update_removeGroup_moveCriteriaAndDeleteGroup() {
        EvaluationTemplate draft = template(1L, null, null);
        EvaluationCriteriaGroup g1 = group(11L, draft, 1, "Nội dung");
        EvaluationCriteriaGroup g2 = group(12L, draft, 2, "Trình bày");
        EvaluationCriteria c1 = criteria(101L, g1, 1, "Bố cục", "40");
        EvaluationCriteria c2 = criteria(102L, g2, 1, "Hình thức", "60");
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(draft));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L)).thenReturn(List.of(g1, g2));
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of(c1, c2));
        when(evaluationCriteriaGroupRepository.save(any(EvaluationCriteriaGroup.class))).thenAnswer(inv -> inv.getArgument(0));
        when(authenticationService.getAccountInfo()).thenReturn(account());

        EvaluationTemplateUpdateRequest request = updateRequest("Rubric HD", 1L,
                groupRequest(g1.getPublicId(), "Nội dung",
                        criteriaRequest(c1.getPublicId(), "Bố cục", "50"),
                        criteriaRequest(c2.getPublicId(), "Hình thức", "50")));

        evaluationTemplateService.update(TEMPLATE_ID, request);

        verify(evaluationCriteriaRepository, never()).deleteAllInBatch(any());
        assertThat(c2.getCriteriaGroup()).isSameAs(g1);
        assertThat(c2.getDisplayOrder()).isEqualTo(2);
        verify(evaluationCriteriaGroupRepository).deleteAllInBatch(List.of(g2));
    }

    @Test
    @UnitTestCase(id = "UTC498", method = "update", type = Type.ABNORMAL,
            precondition = "Rubric Nháp version 1, chưa có nhóm; evaluationTemplateRepository.flush ném ObjectOptimisticLockingFailureException (người khác lưu cùng lúc)",
            input = "publicId = <uuid rubric>; request = {name: \"Rubric HD\", version: 1, groups: []}",
            exception = "AppException: EVALUATION_TEMPLATE_VERSION_CONFLICT (\"Rubric đã được người khác cập nhật, vui lòng tải lại trang trước khi lưu\")")
    void UTC498_update_optimisticLockOnFlush_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(template(1L, null, null)));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L)).thenReturn(List.of());
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of());
        doThrow(new ObjectOptimisticLockingFailureException(EvaluationTemplate.class, 1L))
                .when(evaluationTemplateRepository).flush();

        assertThatThrownBy(() -> evaluationTemplateService.update(TEMPLATE_ID, updateRequest("Rubric HD", 1L)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_VERSION_CONFLICT);
        verify(evaluationCriteriaRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC541", method = "update", type = Type.ABNORMAL,
            precondition = "Rubric Sắp áp dụng (từ hôm nay + 10), version 1, chưa có phiếu chấm; đang có Nhóm A (60%) và Nhóm B (40%)",
            input = "publicId = <uuid rubric>; request = {name: \"Rubric HD\", version: 1, groups: [{publicId: A, name: \"Nhóm A\", criteria: [C1 60%]}]} (xóa Nhóm B, tổng còn 60%)",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_READY_TO_APPLY (\"Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí\")",
            returns = "Không đọc / xóa / lưu nhóm và tiêu chí")
    void UTC541_update_scheduledTotalNot100_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID))
                .thenReturn(Optional.of(template(1L, TODAY.plusDays(10), null)));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);

        EvaluationTemplateUpdateRequest request = updateRequest("Rubric HD", 1L,
                groupRequest(UUID.randomUUID(), "Nhóm A", criteriaRequest(UUID.randomUUID(), "Nội dung", "60")));

        assertThatThrownBy(() -> evaluationTemplateService.update(TEMPLATE_ID, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_READY_TO_APPLY);
        verifyNoInteractions(evaluationCriteriaGroupRepository, evaluationCriteriaRepository);
        verify(evaluationTemplateRepository, never()).flush();
    }

    @Test
    @UnitTestCase(id = "UTC542", method = "update", type = Type.ABNORMAL,
            precondition = "Rubric Sắp áp dụng (từ hôm nay + 10), version 1, chưa có phiếu chấm",
            input = "publicId = <uuid rubric>; request = {name: \"Rubric HD\", version: 1, groups: [{name: \"Nội dung\", criteria: [100%]}, {name: \"Trình bày\", criteria: []}]}",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_READY_TO_APPLY (\"Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí\")",
            returns = "Không đọc / xóa / lưu nhóm và tiêu chí")
    void UTC542_update_scheduledGroupWithoutCriteria_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID))
                .thenReturn(Optional.of(template(1L, TODAY.plusDays(10), null)));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);

        EvaluationTemplateUpdateRequest request = updateRequest("Rubric HD", 1L,
                groupRequest(null, "Nội dung", criteriaRequest(null, "Bố cục", "100")),
                groupRequest(null, "Trình bày"));

        assertThatThrownBy(() -> evaluationTemplateService.update(TEMPLATE_ID, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_READY_TO_APPLY);
        verifyNoInteractions(evaluationCriteriaGroupRepository, evaluationCriteriaRepository);
    }

    @Test
    @UnitTestCase(id = "UTC543", method = "update", type = Type.NORMAL,
            precondition = "Rubric Sắp áp dụng (từ hôm nay + 10), version 1, chưa có phiếu chấm; đang có Nhóm A (C1 60%) và Nhóm B (C2 40%)",
            input = "publicId = <uuid rubric>; request = {name: \"Rubric HD\", version: 1, groups: [{publicId: A, criteria: [C1 70%]}, {publicId: B, criteria: [C2 30%]}]} (tổng 100%)",
            returns = "void; lưu C1 = 70%, C2 = 30% (saveAll), không xóa nhóm / tiêu chí")
    void UTC543_update_scheduledTotal100_saveTree() {
        EvaluationTemplate scheduled = template(1L, TODAY.plusDays(10), null);
        EvaluationCriteriaGroup g1 = group(11L, scheduled, 1, "Nhóm A");
        EvaluationCriteriaGroup g2 = group(12L, scheduled, 2, "Nhóm B");
        EvaluationCriteria c1 = criteria(101L, g1, 1, "Nội dung", "60");
        EvaluationCriteria c2 = criteria(102L, g2, 1, "Trình bày", "40");
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(scheduled));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L)).thenReturn(List.of(g1, g2));
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of(c1, c2));
        when(evaluationCriteriaGroupRepository.save(any(EvaluationCriteriaGroup.class))).thenAnswer(inv -> inv.getArgument(0));
        when(authenticationService.getAccountInfo()).thenReturn(account());

        EvaluationTemplateUpdateRequest request = updateRequest("Rubric HD", 1L,
                groupRequest(g1.getPublicId(), "Nhóm A", criteriaRequest(c1.getPublicId(), "Nội dung", "70")),
                groupRequest(g2.getPublicId(), "Nhóm B", criteriaRequest(c2.getPublicId(), "Trình bày", "30")));

        evaluationTemplateService.update(TEMPLATE_ID, request);

        verify(evaluationCriteriaRepository).saveAll(List.of(c1, c2));
        assertThat(c1.getWeight()).isEqualByComparingTo("70");
        assertThat(c2.getWeight()).isEqualByComparingTo("30");
        verify(evaluationCriteriaRepository, never()).deleteAllInBatch(any());
        verify(evaluationCriteriaGroupRepository, never()).deleteAllInBatch(any());
    }

    @Test
    @UnitTestCase(id = "UTC544", method = "update", type = Type.NORMAL,
            precondition = "Rubric Nháp version 1, chưa có nhóm",
            input = "publicId = <uuid rubric>; request = {name: \"Rubric HD\", version: 1, groups: [{name: \"Nhóm A\", criteria: [60%]}]} (tổng 60%)",
            returns = "void; Nháp được lưu dở dang: lưu 1 tiêu chí 60% (saveAll), không báo lỗi")
    void UTC544_update_draftTotalNot100_saveTree() {
        EvaluationTemplate draft = template(1L, null, null);
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(draft));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L)).thenReturn(List.of());
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of());
        when(evaluationCriteriaGroupRepository.save(any(EvaluationCriteriaGroup.class))).thenAnswer(inv -> inv.getArgument(0));
        when(authenticationService.getAccountInfo()).thenReturn(account());

        EvaluationTemplateUpdateRequest request = updateRequest("Rubric HD", 1L,
                groupRequest(null, "Nhóm A", criteriaRequest(null, "Nội dung", "60")));

        evaluationTemplateService.update(TEMPLATE_ID, request);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<EvaluationCriteria>> captor = ArgumentCaptor.forClass(List.class);
        verify(evaluationCriteriaRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        assertThat(captor.getValue().get(0).getWeight()).isEqualByComparingTo("60");
    }

    // ===== delete (A6) =====

    @Test
    @UnitTestCase(id = "UTC499", method = "delete", type = Type.ABNORMAL,
            precondition = "Rubric Sắp áp dụng (từ hôm nay + 10)",
            input = "publicId = <uuid rubric>",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_DRAFT (\"Chỉ được xóa hoặc áp dụng rubric Nháp\")")
    void UTC499_delete_scheduled_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID))
                .thenReturn(Optional.of(template(1L, TODAY.plusDays(10), null)));

        assertThatThrownBy(() -> evaluationTemplateService.delete(TEMPLATE_ID))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_DRAFT);
        verify(evaluationTemplateRepository, never()).delete(any());
    }

    @Test
    @UnitTestCase(id = "UTC500", method = "delete", type = Type.ABNORMAL,
            precondition = "Rubric Nháp nhưng đang được 1 học kỳ trỏ tới (countSemestersByTemplateIds trả [1, 1])",
            input = "publicId = <uuid rubric>",
            exception = "AppException: EVALUATION_TEMPLATE_IN_USE (\"Rubric đang được học kỳ hoặc phiếu chấm sử dụng, không thể xóa\")")
    void UTC500_delete_usedBySemester_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(template(1L, null, null)));
        when(evaluationTemplateRepository.countSemestersByTemplateIds(List.of(1L))).thenReturn(semesterCountRow(1L, 1L));

        assertThatThrownBy(() -> evaluationTemplateService.delete(TEMPLATE_ID))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_IN_USE);
        verify(evaluationTemplateRepository, never()).delete(any());
    }

    @Test
    @UnitTestCase(id = "UTC501", method = "delete", type = Type.ABNORMAL,
            precondition = "Rubric Nháp không có học kỳ dùng nhưng evaluationSheetService.existsByTemplate trả true",
            input = "publicId = <uuid rubric>",
            exception = "AppException: EVALUATION_TEMPLATE_IN_USE (\"Rubric đang được học kỳ hoặc phiếu chấm sử dụng, không thể xóa\")")
    void UTC501_delete_hasSheets_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(template(1L, null, null)));
        when(evaluationTemplateRepository.countSemestersByTemplateIds(List.of(1L))).thenReturn(List.of());
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(true);

        assertThatThrownBy(() -> evaluationTemplateService.delete(TEMPLATE_ID))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_IN_USE);
        verify(evaluationCriteriaRepository, never()).deleteByTemplateId(any());
    }

    @Test
    @UnitTestCase(id = "UTC502", method = "delete", type = Type.NORMAL,
            precondition = "Rubric Nháp id 1, không có học kỳ hay phiếu chấm dùng",
            input = "publicId = <uuid rubric>",
            returns = "void; xóa theo thứ tự tiêu chí -> nhóm -> rubric")
    void UTC502_delete_draftNotUsed_deleteChildrenFirst() {
        EvaluationTemplate draft = template(1L, null, null);
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(draft));
        when(evaluationTemplateRepository.countSemestersByTemplateIds(List.of(1L))).thenReturn(List.of());
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);

        evaluationTemplateService.delete(TEMPLATE_ID);

        InOrder inOrder = inOrder(evaluationCriteriaRepository, evaluationCriteriaGroupRepository, evaluationTemplateRepository);
        inOrder.verify(evaluationCriteriaRepository).deleteByTemplateId(1L);
        inOrder.verify(evaluationCriteriaGroupRepository).deleteByTemplateId(1L);
        inOrder.verify(evaluationTemplateRepository).delete(draft);
    }

    // ===== previewApply (A7) =====

    @Test
    @UnitTestCase(id = "UTC503", method = "previewApply", type = Type.NORMAL,
            precondition = "Rubric Nháp; rubric mới nhất cùng loại \"Rubric cũ\" áp dụng từ hôm nay - 30; có 2 học kỳ bắt đầu từ ngày chọn, 1 kỳ đã có phiếu chấm",
            input = "publicId = <uuid rubric>; effectiveFrom = hôm nay + 5",
            returns = "closingTemplateName \"Rubric cũ\", closingTemplateEffectiveTo = hôm nay + 4, assignedSemesterCount 1, keptSemesterCount 1")
    void UTC503_previewApply_withPrevious_returnCounts() {
        EvaluationTemplate draft = template(1L, null, null);
        EvaluationTemplate previous = template(2L, TODAY.minusDays(30), null);
        previous.setName("Rubric cũ");
        LocalDate from = TODAY.plusDays(5);
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(draft));
        when(evaluationTemplateRepository.findByTypeAndEffectiveFromIsNotNullOrderByEffectiveFromDesc(EvaluationType.ADVISOR))
                .thenReturn(List.of(previous));
        when(semesterServiceProvider.getObject()).thenReturn(semesterService);
        when(semesterService.findSemesterEntitiesStartingFrom(from)).thenReturn(List.of(
                Semester.builder().id(21L).build(), Semester.builder().id(22L).build()));
        when(evaluationSheetService.existsBySemesterAndType(21L, EvaluationType.ADVISOR)).thenReturn(true);
        when(evaluationSheetService.existsBySemesterAndType(22L, EvaluationType.ADVISOR)).thenReturn(false);

        EvaluationTemplateApplyPreviewResponse result = evaluationTemplateService.previewApply(TEMPLATE_ID, from);

        assertThat(result.getEffectiveFrom()).isEqualTo(from);
        assertThat(result.getClosingTemplatePublicId()).isEqualTo(previous.getPublicId());
        assertThat(result.getClosingTemplateName()).isEqualTo("Rubric cũ");
        assertThat(result.getClosingTemplateEffectiveFrom()).isEqualTo(TODAY.minusDays(30));
        assertThat(result.getClosingTemplateEffectiveTo()).isEqualTo(from.minusDays(1));
        assertThat(result.getAssignedSemesterCount()).isEqualTo(1L);
        assertThat(result.getKeptSemesterCount()).isEqualTo(1L);
    }

    @Test
    @UnitTestCase(id = "UTC504", method = "previewApply", type = Type.BOUNDARY,
            precondition = "Rubric Nháp; chưa có rubric nào đã áp dụng cùng loại; không có học kỳ nào bắt đầu từ hôm nay",
            input = "publicId = <uuid rubric>; effectiveFrom = hôm nay",
            returns = "Hợp lệ; các trường closingTemplate* = null; assignedSemesterCount 0, keptSemesterCount 0")
    void UTC504_previewApply_fromTodayNoPrevious_returnEmptyClosing() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(template(1L, null, null)));
        when(evaluationTemplateRepository.findByTypeAndEffectiveFromIsNotNullOrderByEffectiveFromDesc(EvaluationType.ADVISOR))
                .thenReturn(List.of());
        when(semesterServiceProvider.getObject()).thenReturn(semesterService);
        when(semesterService.findSemesterEntitiesStartingFrom(TODAY)).thenReturn(List.of());

        EvaluationTemplateApplyPreviewResponse result = evaluationTemplateService.previewApply(TEMPLATE_ID, TODAY);

        assertThat(result.getClosingTemplatePublicId()).isNull();
        assertThat(result.getClosingTemplateName()).isNull();
        assertThat(result.getClosingTemplateEffectiveTo()).isNull();
        assertThat(result.getAssignedSemesterCount()).isZero();
        assertThat(result.getKeptSemesterCount()).isZero();
    }

    @Test
    @UnitTestCase(id = "UTC505", method = "previewApply", type = Type.BOUNDARY,
            precondition = "Rubric Nháp; chưa có rubric nào đã áp dụng cùng loại",
            input = "publicId = <uuid rubric>; effectiveFrom = hôm qua",
            exception = "AppException: EVALUATION_TEMPLATE_EFFECTIVE_FROM_INVALID (\"Ngày áp dụng không được ở quá khứ và phải sau ngày áp dụng của rubric mới nhất cùng loại\")")
    void UTC505_previewApply_fromYesterday_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(template(1L, null, null)));
        when(evaluationTemplateRepository.findByTypeAndEffectiveFromIsNotNullOrderByEffectiveFromDesc(EvaluationType.ADVISOR))
                .thenReturn(List.of());

        assertThatThrownBy(() -> evaluationTemplateService.previewApply(TEMPLATE_ID, TODAY.minusDays(1)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_EFFECTIVE_FROM_INVALID);
        verifyNoInteractions(semesterServiceProvider);
    }

    @Test
    @UnitTestCase(id = "UTC506", method = "previewApply", type = Type.ABNORMAL,
            precondition = "Rubric Sắp áp dụng (từ hôm nay + 10) nhưng không phải mới nhất (có rubric khác áp dụng từ hôm nay + 20)",
            input = "publicId = <uuid rubric>; effectiveFrom = hôm nay + 15",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_LATEST (\"Chỉ được đổi ngày hoặc hủy áp dụng rubric mới nhất của loại phiếu này\")")
    void UTC506_previewApply_scheduledNotLatest_throwAppException() {
        EvaluationTemplate scheduled = template(1L, TODAY.plusDays(10), TODAY.plusDays(19));
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(scheduled));
        when(evaluationTemplateRepository.findByTypeAndEffectiveFromIsNotNullOrderByEffectiveFromDesc(EvaluationType.ADVISOR))
                .thenReturn(List.of(template(2L, TODAY.plusDays(20), null), scheduled));

        assertThatThrownBy(() -> evaluationTemplateService.previewApply(TEMPLATE_ID, TODAY.plusDays(15)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_LATEST);
    }

    @Test
    @UnitTestCase(id = "UTC507", method = "previewApply", type = Type.ABNORMAL,
            precondition = "Rubric Nháp; chưa có rubric nào đã áp dụng cùng loại",
            input = "publicId = <uuid rubric>; effectiveFrom = null",
            exception = "AppException: EVALUATION_EFFECTIVE_FROM_NULL (\"Vui lòng chọn ngày áp dụng\")")
    void UTC507_previewApply_nullFrom_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(template(1L, null, null)));
        when(evaluationTemplateRepository.findByTypeAndEffectiveFromIsNotNullOrderByEffectiveFromDesc(EvaluationType.ADVISOR))
                .thenReturn(List.of());

        assertThatThrownBy(() -> evaluationTemplateService.previewApply(TEMPLATE_ID, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_EFFECTIVE_FROM_NULL);
    }

    // ===== apply (A8) =====

    @Test
    @UnitTestCase(id = "UTC508", method = "apply", type = Type.ABNORMAL,
            precondition = "Rubric Đang áp dụng (từ hôm nay - 10)",
            input = "publicId = <uuid rubric>; request = {effectiveFrom: hôm nay + 5}",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_DRAFT (\"Chỉ được xóa hoặc áp dụng rubric Nháp\")")
    void UTC508_apply_activeTemplate_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID))
                .thenReturn(Optional.of(template(1L, TODAY.minusDays(10), null)));

        assertThatThrownBy(() -> evaluationTemplateService.apply(TEMPLATE_ID, fromRequest(TODAY.plusDays(5))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_DRAFT);
        verify(evaluationTemplateRepository, never()).lockAppliedByType(any());
    }

    @Test
    @UnitTestCase(id = "UTC509", method = "apply", type = Type.ABNORMAL,
            precondition = "Rubric Nháp chưa có nhóm tiêu chí nào",
            input = "publicId = <uuid rubric>; request = {effectiveFrom: hôm nay + 5}",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_READY_TO_APPLY (\"Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí\")")
    void UTC509_apply_emptyTree_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(template(1L, null, null)));
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of());
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L)).thenReturn(List.of());

        assertThatThrownBy(() -> evaluationTemplateService.apply(TEMPLATE_ID, fromRequest(TODAY.plusDays(5))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_READY_TO_APPLY);
        verify(evaluationTemplateRepository, never()).lockAppliedByType(any());
    }

    @Test
    @UnitTestCase(id = "UTC510", method = "apply", type = Type.BOUNDARY,
            precondition = "Rubric Nháp hợp lệ (1 nhóm, 1 tiêu chí 100%); rubric mới nhất cùng loại áp dụng từ hôm nay + 10",
            input = "publicId = <uuid rubric>; request = {effectiveFrom: hôm nay + 10} (trùng ngày rubric trước)",
            exception = "AppException: EVALUATION_TEMPLATE_EFFECTIVE_FROM_INVALID (\"Ngày áp dụng không được ở quá khứ và phải sau ngày áp dụng của rubric mới nhất cùng loại\")")
    void UTC510_apply_sameDateAsPrevious_throwAppException() {
        EvaluationTemplate draft = template(1L, null, null);
        EvaluationCriteriaGroup g1 = group(11L, draft, 1, "Nội dung");
        EvaluationTemplate previous = template(2L, TODAY.plusDays(10), null);
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(draft));
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of(criteria(101L, g1, 1, "Kết quả", "100")));
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L)).thenReturn(List.of(g1));
        when(evaluationTemplateRepository.lockAppliedByType(EvaluationType.ADVISOR)).thenReturn(List.of(previous));

        assertThatThrownBy(() -> evaluationTemplateService.apply(TEMPLATE_ID, fromRequest(TODAY.plusDays(10))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_EFFECTIVE_FROM_INVALID);
        assertThat(previous.getEffectiveTo()).isNull();
        verify(evaluationTemplateRepository, never()).flush();
    }

    @Test
    @UnitTestCase(id = "UTC511", method = "apply", type = Type.NORMAL,
            precondition = "Rubric Nháp hợp lệ (1 nhóm, 1 tiêu chí 100%); rubric mới nhất cùng loại áp dụng từ hôm nay - 30",
            input = "publicId = <uuid rubric>; request = {effectiveFrom: hôm nay + 5}",
            returns = "void; rubric trước kết thúc hôm nay + 4; rubric này effectiveFrom = hôm nay + 5, effectiveTo null, updatedBy = tài khoản hiện tại; flush rồi gọi reassignEvaluationTemplates(ADVISOR, hôm nay + 5)")
    void UTC511_apply_withPrevious_closePreviousAndReassign() {
        EvaluationTemplate draft = template(1L, null, null);
        EvaluationCriteriaGroup g1 = group(11L, draft, 1, "Nội dung");
        EvaluationTemplate previous = template(2L, TODAY.minusDays(30), null);
        LocalDate from = TODAY.plusDays(5);
        Account current = account();
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(draft));
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of(criteria(101L, g1, 1, "Kết quả", "100")));
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L)).thenReturn(List.of(g1));
        when(evaluationTemplateRepository.lockAppliedByType(EvaluationType.ADVISOR)).thenReturn(List.of(previous));
        when(authenticationService.getAccountInfo()).thenReturn(current);
        when(semesterServiceProvider.getObject()).thenReturn(semesterService);

        evaluationTemplateService.apply(TEMPLATE_ID, fromRequest(from));

        assertThat(previous.getEffectiveTo()).isEqualTo(from.minusDays(1));
        assertThat(draft.getEffectiveFrom()).isEqualTo(from);
        assertThat(draft.getEffectiveTo()).isNull();
        assertThat(draft.getUpdatedBy()).isSameAs(current);
        InOrder inOrder = inOrder(evaluationTemplateRepository, semesterService);
        inOrder.verify(evaluationTemplateRepository).flush();
        inOrder.verify(semesterService).reassignEvaluationTemplates(EvaluationType.ADVISOR, from);
    }

    @Test
    @UnitTestCase(id = "UTC512", method = "apply", type = Type.BOUNDARY,
            precondition = "Rubric Nháp hợp lệ; chưa có rubric nào đã áp dụng cùng loại",
            input = "publicId = <uuid rubric>; request = {effectiveFrom: hôm nay}",
            returns = "void; rubric có effectiveFrom = hôm nay (Đang áp dụng); gọi reassignEvaluationTemplates(ADVISOR, hôm nay)")
    void UTC512_apply_fromTodayNoPrevious_applyTemplate() {
        EvaluationTemplate draft = template(1L, null, null);
        EvaluationCriteriaGroup g1 = group(11L, draft, 1, "Nội dung");
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(draft));
        when(evaluationCriteriaRepository.findByTemplateId(1L)).thenReturn(List.of(criteria(101L, g1, 1, "Kết quả", "100")));
        when(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(1L)).thenReturn(List.of(g1));
        when(evaluationTemplateRepository.lockAppliedByType(EvaluationType.ADVISOR)).thenReturn(List.of());
        when(authenticationService.getAccountInfo()).thenReturn(account());
        when(semesterServiceProvider.getObject()).thenReturn(semesterService);

        evaluationTemplateService.apply(TEMPLATE_ID, fromRequest(TODAY));

        assertThat(draft.getEffectiveFrom()).isEqualTo(TODAY);
        verify(semesterService).reassignEvaluationTemplates(EvaluationType.ADVISOR, TODAY);
    }

    // ===== changeEffectiveFrom (A9) =====

    @Test
    @UnitTestCase(id = "UTC513", method = "changeEffectiveFrom", type = Type.ABNORMAL,
            precondition = "Rubric Đang áp dụng (từ hôm nay - 10), là rubric mới nhất",
            input = "publicId = <uuid rubric>; request = {effectiveFrom: hôm nay + 5}",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_SCHEDULED (\"Chỉ được đổi ngày hoặc hủy áp dụng rubric chưa đến ngày áp dụng\")")
    void UTC513_changeEffectiveFrom_active_throwAppException() {
        EvaluationTemplate active = template(1L, TODAY.minusDays(10), null);
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(active));
        when(evaluationTemplateRepository.lockAppliedByType(EvaluationType.ADVISOR)).thenReturn(List.of(active));

        assertThatThrownBy(() -> evaluationTemplateService.changeEffectiveFrom(TEMPLATE_ID, fromRequest(TODAY.plusDays(5))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_SCHEDULED);
        verify(evaluationTemplateRepository, never()).flush();
    }

    @Test
    @UnitTestCase(id = "UTC514", method = "changeEffectiveFrom", type = Type.ABNORMAL,
            precondition = "Rubric Sắp áp dụng (từ hôm nay + 10) nhưng có rubric khác áp dụng muộn hơn (hôm nay + 20)",
            input = "publicId = <uuid rubric>; request = {effectiveFrom: hôm nay + 12}",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_LATEST (\"Chỉ được đổi ngày hoặc hủy áp dụng rubric mới nhất của loại phiếu này\")")
    void UTC514_changeEffectiveFrom_notLatest_throwAppException() {
        EvaluationTemplate scheduled = template(1L, TODAY.plusDays(10), TODAY.plusDays(19));
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(scheduled));
        when(evaluationTemplateRepository.lockAppliedByType(EvaluationType.ADVISOR))
                .thenReturn(List.of(template(2L, TODAY.plusDays(20), null), scheduled));

        assertThatThrownBy(() -> evaluationTemplateService.changeEffectiveFrom(TEMPLATE_ID, fromRequest(TODAY.plusDays(12))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_LATEST);
    }

    @Test
    @UnitTestCase(id = "UTC515", method = "changeEffectiveFrom", type = Type.ABNORMAL,
            precondition = "Rubric Sắp áp dụng, mới nhất, nhưng evaluationSheetService.existsByTemplate trả true",
            input = "publicId = <uuid rubric>; request = {effectiveFrom: hôm nay + 12}",
            exception = "AppException: EVALUATION_TEMPLATE_HAS_SHEETS (\"Rubric đã có phiếu chấm sử dụng, không thể thay đổi\")")
    void UTC515_changeEffectiveFrom_hasSheets_throwAppException() {
        EvaluationTemplate scheduled = template(1L, TODAY.plusDays(10), null);
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(scheduled));
        when(evaluationTemplateRepository.lockAppliedByType(EvaluationType.ADVISOR)).thenReturn(List.of(scheduled));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(true);

        assertThatThrownBy(() -> evaluationTemplateService.changeEffectiveFrom(TEMPLATE_ID, fromRequest(TODAY.plusDays(12))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_HAS_SHEETS);
    }

    @Test
    @UnitTestCase(id = "UTC516", method = "changeEffectiveFrom", type = Type.NORMAL,
            precondition = "Rubric Sắp áp dụng từ hôm nay + 10, mới nhất, chưa có phiếu; rubric liền trước áp dụng từ hôm nay - 30",
            input = "publicId = <uuid rubric>; request = {effectiveFrom: hôm nay + 20} (dời muộn)",
            returns = "void; rubric trước kết thúc hôm nay + 19; rubric này từ hôm nay + 20; gọi reassignEvaluationTemplates(ADVISOR, hôm nay + 10) (ngày cũ)")
    void UTC516_changeEffectiveFrom_moveLater_reassignFromOldDate() {
        EvaluationTemplate scheduled = template(1L, TODAY.plusDays(10), null);
        EvaluationTemplate previous = template(2L, TODAY.minusDays(30), TODAY.plusDays(9));
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(scheduled));
        when(evaluationTemplateRepository.lockAppliedByType(EvaluationType.ADVISOR)).thenReturn(List.of(scheduled, previous));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);
        when(authenticationService.getAccountInfo()).thenReturn(account());
        when(semesterServiceProvider.getObject()).thenReturn(semesterService);

        evaluationTemplateService.changeEffectiveFrom(TEMPLATE_ID, fromRequest(TODAY.plusDays(20)));

        assertThat(previous.getEffectiveTo()).isEqualTo(TODAY.plusDays(19));
        assertThat(scheduled.getEffectiveFrom()).isEqualTo(TODAY.plusDays(20));
        verify(evaluationTemplateRepository).flush();
        verify(semesterService).reassignEvaluationTemplates(EvaluationType.ADVISOR, TODAY.plusDays(10));
    }

    @Test
    @UnitTestCase(id = "UTC517", method = "changeEffectiveFrom", type = Type.NORMAL,
            precondition = "Rubric Sắp áp dụng từ hôm nay + 10, mới nhất, chưa có phiếu; rubric liền trước áp dụng từ hôm nay - 30",
            input = "publicId = <uuid rubric>; request = {effectiveFrom: hôm nay + 3} (dời sớm)",
            returns = "void; rubric trước kết thúc hôm nay + 2; rubric này từ hôm nay + 3; gọi reassignEvaluationTemplates(ADVISOR, hôm nay + 3) (ngày mới)")
    void UTC517_changeEffectiveFrom_moveEarlier_reassignFromNewDate() {
        EvaluationTemplate scheduled = template(1L, TODAY.plusDays(10), null);
        EvaluationTemplate previous = template(2L, TODAY.minusDays(30), TODAY.plusDays(9));
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(scheduled));
        when(evaluationTemplateRepository.lockAppliedByType(EvaluationType.ADVISOR)).thenReturn(List.of(scheduled, previous));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);
        when(authenticationService.getAccountInfo()).thenReturn(account());
        when(semesterServiceProvider.getObject()).thenReturn(semesterService);

        evaluationTemplateService.changeEffectiveFrom(TEMPLATE_ID, fromRequest(TODAY.plusDays(3)));

        assertThat(previous.getEffectiveTo()).isEqualTo(TODAY.plusDays(2));
        assertThat(scheduled.getEffectiveFrom()).isEqualTo(TODAY.plusDays(3));
        verify(semesterService).reassignEvaluationTemplates(EvaluationType.ADVISOR, TODAY.plusDays(3));
    }

    @Test
    @UnitTestCase(id = "UTC518", method = "changeEffectiveFrom", type = Type.ABNORMAL,
            precondition = "Rubric Sắp áp dụng từ hôm nay + 10, mới nhất, chưa có phiếu, không có rubric liền trước",
            input = "publicId = <uuid rubric>; request = {effectiveFrom: hôm qua}",
            exception = "AppException: EVALUATION_TEMPLATE_EFFECTIVE_FROM_INVALID (\"Ngày áp dụng không được ở quá khứ và phải sau ngày áp dụng của rubric mới nhất cùng loại\")")
    void UTC518_changeEffectiveFrom_pastDate_throwAppException() {
        EvaluationTemplate scheduled = template(1L, TODAY.plusDays(10), null);
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(scheduled));
        when(evaluationTemplateRepository.lockAppliedByType(EvaluationType.ADVISOR)).thenReturn(List.of(scheduled));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);

        assertThatThrownBy(() -> evaluationTemplateService.changeEffectiveFrom(TEMPLATE_ID, fromRequest(TODAY.minusDays(1))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_EFFECTIVE_FROM_INVALID);
        assertThat(scheduled.getEffectiveFrom()).isEqualTo(TODAY.plusDays(10));
        verify(evaluationTemplateRepository, never()).flush();
    }

    // ===== cancelApply (A10) =====

    @Test
    @UnitTestCase(id = "UTC519", method = "cancelApply", type = Type.ABNORMAL,
            precondition = "Rubric Nháp (chưa áp dụng); chưa có rubric nào đã áp dụng cùng loại",
            input = "publicId = <uuid rubric>",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_SCHEDULED (\"Chỉ được đổi ngày hoặc hủy áp dụng rubric chưa đến ngày áp dụng\")")
    void UTC519_cancelApply_draft_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(template(1L, null, null)));
        when(evaluationTemplateRepository.lockAppliedByType(EvaluationType.ADVISOR)).thenReturn(List.of());

        assertThatThrownBy(() -> evaluationTemplateService.cancelApply(TEMPLATE_ID))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_SCHEDULED);
        verify(evaluationTemplateRepository, never()).flush();
    }

    @Test
    @UnitTestCase(id = "UTC520", method = "cancelApply", type = Type.NORMAL,
            precondition = "Rubric Sắp áp dụng từ hôm nay + 10, mới nhất, chưa có phiếu; rubric liền trước kết thúc hôm nay + 9",
            input = "publicId = <uuid rubric>",
            returns = "void; rubric trước mở lại (effectiveTo null); rubric này về Nháp (effectiveFrom/To null), updatedBy = tài khoản hiện tại; "
                    + "flush rồi gọi replaceEvaluationTemplate(ADVISOR, id rubric này, rubric trước); không gọi reassignEvaluationTemplates")
    void UTC520_cancelApply_withPrevious_replaceWithPrevious() {
        EvaluationTemplate scheduled = template(1L, TODAY.plusDays(10), null);
        EvaluationTemplate previous = template(2L, TODAY.minusDays(30), TODAY.plusDays(9));
        Account current = account();
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(scheduled));
        when(evaluationTemplateRepository.lockAppliedByType(EvaluationType.ADVISOR)).thenReturn(List.of(scheduled, previous));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);
        when(authenticationService.getAccountInfo()).thenReturn(current);
        when(semesterServiceProvider.getObject()).thenReturn(semesterService);

        evaluationTemplateService.cancelApply(TEMPLATE_ID);

        assertThat(previous.getEffectiveTo()).isNull();
        assertThat(scheduled.getEffectiveFrom()).isNull();
        assertThat(scheduled.getEffectiveTo()).isNull();
        assertThat(scheduled.getUpdatedBy()).isSameAs(current);
        InOrder inOrder = inOrder(evaluationTemplateRepository, semesterService);
        inOrder.verify(evaluationTemplateRepository).flush();
        inOrder.verify(semesterService).replaceEvaluationTemplate(EvaluationType.ADVISOR, 1L, previous);
        verify(semesterService, never()).reassignEvaluationTemplates(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC521", method = "cancelApply", type = Type.NORMAL,
            precondition = "Rubric Sắp áp dụng từ hôm nay + 10, mới nhất, chưa có phiếu, không có rubric liền trước",
            input = "publicId = <uuid rubric>",
            returns = "void; rubric về Nháp; gọi replaceEvaluationTemplate(ADVISOR, id rubric này, null); không gọi reassignEvaluationTemplates")
    void UTC521_cancelApply_noPrevious_replaceWithNull() {
        EvaluationTemplate scheduled = template(1L, TODAY.plusDays(10), null);
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(scheduled));
        when(evaluationTemplateRepository.lockAppliedByType(EvaluationType.ADVISOR)).thenReturn(List.of(scheduled));
        when(evaluationSheetService.existsByTemplate(1L)).thenReturn(false);
        when(authenticationService.getAccountInfo()).thenReturn(account());
        when(semesterServiceProvider.getObject()).thenReturn(semesterService);

        evaluationTemplateService.cancelApply(TEMPLATE_ID);

        assertThat(scheduled.getEffectiveFrom()).isNull();
        verify(semesterService).replaceEvaluationTemplate(EvaluationType.ADVISOR, 1L, null);
        verify(semesterService, never()).reassignEvaluationTemplates(any(), any());
    }

    // ===== getTemplateEntity =====

    @Test
    @UnitTestCase(id = "UTC522", method = "getTemplateEntity", type = Type.NORMAL,
            precondition = "findByPublicId trả rubric id 1",
            input = "publicId = <uuid rubric>",
            returns = "Entity rubric id 1")
    void UTC522_getTemplateEntity_found_returnEntity() {
        EvaluationTemplate entity = template(1L, null, null);
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.of(entity));

        assertThat(evaluationTemplateService.getTemplateEntity(TEMPLATE_ID)).isSameAs(entity);
    }

    @Test
    @UnitTestCase(id = "UTC523", method = "getTemplateEntity", type = Type.ABNORMAL,
            precondition = "findByPublicId trả rỗng",
            input = "publicId = <uuid không tồn tại>",
            exception = "AppException: EVALUATION_TEMPLATE_NOT_FOUND (\"Không tìm thấy rubric chấm điểm\")")
    void UTC523_getTemplateEntity_notFound_throwAppException() {
        when(evaluationTemplateRepository.findByPublicId(TEMPLATE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> evaluationTemplateService.getTemplateEntity(TEMPLATE_ID))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND);
    }

    // ===== resolveDisplayStatus =====

    @Test
    @UnitTestCase(id = "UTC524", method = "resolveDisplayStatus", type = Type.BOUNDARY,
            input = "template = null (học kỳ chưa gán rubric)",
            returns = "null")
    void UTC524_resolveDisplayStatus_nullTemplate_returnNull() {
        assertThat(evaluationTemplateService.resolveDisplayStatus(null)).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC525", method = "resolveDisplayStatus", type = Type.NORMAL,
            input = "template = {effectiveFrom: hôm nay - 60, effectiveTo: hôm qua}",
            returns = "EXPIRED")
    void UTC525_resolveDisplayStatus_expiredTemplate_returnExpired() {
        assertThat(evaluationTemplateService.resolveDisplayStatus(template(1L, TODAY.minusDays(60), TODAY.minusDays(1))))
                .isEqualTo(TemplateDisplayStatus.EXPIRED);
    }
}
