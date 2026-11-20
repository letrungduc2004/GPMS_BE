package com.example.tlu_gpms_system.features.score_config.service.impl;

import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.EvaluationSheetService;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.ThesisScoreService;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateSemesterRangeRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.ScoreWeightConfigCreationRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.ScoreWeightConfigUpdateRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateApplyPreviewResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.ScoreWeightConfigResponse;
import com.example.tlu_gpms_system.features.score_config.entity.ScoreWeightConfig;
import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import com.example.tlu_gpms_system.features.score_config.mapper.ScoreWeightConfigMapping;
import com.example.tlu_gpms_system.features.score_config.repository.ScoreWeightConfigRepository;
import com.example.tlu_gpms_system.features.score_config.service.ScoreWeightConfigService;
import com.example.tlu_gpms_system.features.score_config.service.helper.ScoreWeightRules;
import com.example.tlu_gpms_system.features.score_config.service.helper.SemesterRangeRules;
import com.example.tlu_gpms_system.features.score_config.service.helper.TemplateStatusRules;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Cấu hình trọng số 3 đầu điểm, quy tắc khoảng kỳ R1–R5 giống rubric (SemesterRangeRules, TemplateStatusRules).
 * "Đã chấm" = khoảng kỳ áp dụng có phiếu chấm SUBMITTED (bất kỳ loại phiếu).
 *
 * Mọi method ghi gọi lockAll() ĐẦU TIÊN, trước mọi câu đọc thường: MySQL REPEATABLE READ chốt snapshot
 * ở câu đọc thường đầu tiên, khóa trước thì các bước kiểm tra sau đó (trùng kỳ, phiếu đã nộp) thấy dữ liệu mới nhất.
 * Thứ tự khóa luôn là: cấu hình trọng số -> thesis_score (giống lúc nộp phiếu chấm), nên không deadlock.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScoreWeightConfigServiceImpl implements ScoreWeightConfigService {

    private final ScoreWeightConfigRepository scoreWeightConfigRepository;
    private final ScoreWeightConfigMapping scoreWeightConfigMapping;
    // Phiếu chấm thuộc feature grade_capstone: chỉ gọi qua service, không inject repository
    private final EvaluationSheetService evaluationSheetService;
    private final AuthenticationService authenticationService;
    // SemesterServiceImpl phụ thuộc gián tiếp score_config -> lấy lúc dùng để tránh vòng lặp bean
    private final ObjectProvider<SemesterService> semesterServiceProvider;
    // ThesisScoreServiceImpl gọi ngược ScoreWeightConfigService khi tính điểm -> lấy lúc dùng để tránh vòng lặp bean
    private final ObjectProvider<ThesisScoreService> thesisScoreServiceProvider;

    // ===================== API cho Trưởng ngành =====================

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public List<ScoreWeightConfigResponse> getAll() {
        List<ScoreWeightConfig> configs = scoreWeightConfigRepository.findAllForList();
        if (configs.isEmpty()) {
            return List.of();
        }

        // Lấy học kỳ một lần từ "Từ kỳ" sớm nhất, rồi tra phiếu SUBMITTED của mọi kỳ bằng 1 câu truy vấn
        Optional<LocalDate> earliestStart = configs.stream()
                .map(ScoreWeightConfig::getFromSemester)
                .filter(Objects::nonNull)
                .map(Semester::getStartDate)
                .min(Comparator.naturalOrder());
        List<Semester> candidates = earliestStart.map(this::semestersStartingFrom).orElse(List.of());
        Set<Long> submittedSemesterIds = evaluationSheetService.findSemesterIdsWithSubmittedSheets(idsOf(candidates));

        LocalDate today = LocalDate.now();
        List<ScoreWeightConfigResponse> result = new ArrayList<>();
        for (ScoreWeightConfig config : configs) {
            boolean hasSubmitted = rangeOf(config, candidates).stream()
                    .anyMatch(s -> submittedSemesterIds.contains(s.getId()));
            result.add(toResponse(config, hasSubmitted, today));
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public ScoreWeightConfigResponse getDetail(UUID publicId) {
        ScoreWeightConfig config = scoreWeightConfigRepository.findDetailByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_NOT_FOUND));
        boolean hasSubmitted = hasSubmittedSheets(semestersInRange(config));
        return toResponse(config, hasSubmitted, LocalDate.now());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public UUID create(ScoreWeightConfigCreationRequest request) {
        ScoreWeightRules.validate(request.getAdvisorWeight(), request.getExaminerWeight(), request.getCouncilWeight());
        String name = requireName(request.getName());
        Account currentAccount = authenticationService.getAccountInfo();

        // Cấu hình mới luôn là Nháp (from_semester = null), version do JPA tự đặt
        ScoreWeightConfig config = scoreWeightConfigMapping.toEntity(request);
        config.setName(name);
        config.setCreatedBy(currentAccount);
        config.setUpdatedBy(currentAccount);
        return scoreWeightConfigRepository.save(config).getPublicId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void update(UUID publicId, ScoreWeightConfigUpdateRequest request) {
        ScoreWeightRules.validate(request.getAdvisorWeight(), request.getExaminerWeight(), request.getCouncilWeight());
        String name = requireName(request.getName());

        scoreWeightConfigRepository.lockAll();
        ScoreWeightConfig config = findConfig(publicId);
        TemplateDisplayStatus status = statusOf(config);
        List<Semester> range = semestersInRange(config);
        // Nháp, hoặc đã áp dụng (chưa hết áp dụng) mà các kỳ trong khoảng chưa có phiếu nộp chính thức
        if (!TemplateStatusRules.canEdit(status, hasSubmittedSheets(range))) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_NOT_EDITABLE);
        }
        // FE đang giữ bản cũ (người khác đã lưu sau khi FE tải trang) -> không ghi đè
        if (!Objects.equals(request.getVersion(), config.getVersion())) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_VERSION_CONFLICT);
        }

        config.setName(name);
        config.setAdvisorWeight(request.getAdvisorWeight());
        config.setExaminerWeight(request.getExaminerWeight());
        config.setCouncilWeight(request.getCouncilWeight());
        config.setUpdatedBy(authenticationService.getAccountInfo());
        // Gán updatedAt để bản ghi chắc chắn thay đổi -> version luôn tăng
        config.setUpdatedAt(LocalDateTime.now());
        flushOrConflict();

        // Cấu hình đang áp dụng: tính lại điểm Tổng kết các kỳ trong khoảng theo trọng số mới
        if (TemplateStatusRules.isApplied(status)) {
            thesisScoreServiceProvider.getObject().recalculateFinalScores(idsOf(range), config);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void delete(UUID publicId) {
        scoreWeightConfigRepository.lockAll();
        ScoreWeightConfig config = findConfig(publicId);
        // Chỉ xóa Nháp: Nháp không thuộc kỳ nào nên không ảnh hưởng điểm
        if (!TemplateStatusRules.canDelete(statusOf(config))) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_NOT_DRAFT);
        }
        scoreWeightConfigRepository.delete(config);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public EvaluationTemplateApplyPreviewResponse previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId) {
        ScoreWeightConfig config = findConfig(publicId);
        // Nháp -> xem trước Áp dụng; Sắp áp dụng / Đang áp dụng -> xem trước Sửa kỳ áp dụng
        TemplateDisplayStatus status = statusOf(config);
        if (status != TemplateDisplayStatus.DRAFT && !TemplateStatusRules.isApplied(status)) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_NOT_APPLIED_STATUS);
        }
        Semester fromSemester = requireFromSemester(fromSemesterId);
        Semester toSemester = findSemester(toSemesterId);

        // Không khóa: chỉ để hiển thị, khi lưu sẽ kiểm tra lại trong transaction có khóa
        RangeChange change = planRangeChange(config, fromSemester, toSemester);
        return EvaluationTemplateApplyPreviewResponse.builder()
                .fromSemester(scoreWeightConfigMapping.toSemesterResponse(fromSemester))
                .toSemester(scoreWeightConfigMapping.toSemesterResponse(toSemester))
                .assignedSemesters(scoreWeightConfigMapping.toListSemesterResponse(change.assigned()))
                .releasedSemesters(scoreWeightConfigMapping.toListSemesterResponse(change.released()))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public EvaluationTemplateApplyPreviewResponse previewCancelApply(UUID publicId) {
        ScoreWeightConfig config = findConfig(publicId);
        List<Semester> range = semestersInRange(config);
        validateCancelApply(config, range);
        return EvaluationTemplateApplyPreviewResponse.builder()
                .releasedSemesters(scoreWeightConfigMapping.toListSemesterResponse(range))
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request) {
        // Khóa mọi cấu hình (kể cả Nháp, nên tập khóa không rỗng) rồi mới kiểm tra trùng kỳ (R3),
        // để 2 thao tác đồng thời không cùng lọt qua. Cùng cấu hình bị áp dụng 2 lần thì @Version chặn ở flushOrConflict.
        scoreWeightConfigRepository.lockAll();
        ScoreWeightConfig config = findConfig(publicId);
        if (statusOf(config) != TemplateDisplayStatus.DRAFT) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_NOT_DRAFT);
        }
        // Trọng số đã kiểm tra lúc tạo / sửa, kiểm tra lại cho chắc trước khi đưa vào tính điểm
        ScoreWeightRules.validate(config.getAdvisorWeight(), config.getExaminerWeight(), config.getCouncilWeight());
        Semester fromSemester = requireFromSemester(request.getFromSemesterId());
        Semester toSemester = findSemester(request.getToSemesterId());
        RangeChange change = planRangeChange(config, fromSemester, toSemester);

        config.setFromSemester(fromSemester);
        config.setToSemester(toSemester);
        config.setUpdatedBy(authenticationService.getAccountInfo());
        flushOrConflict();

        // Kỳ trong khoảng đang chưa có cấu hình (không trùng kỳ với cấu hình khác) -> tính điểm Tổng kết theo cấu hình này
        thesisScoreServiceProvider.getObject().recalculateFinalScores(idsOf(change.inRange()), config);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void changeSemesterRange(UUID publicId, EvaluationTemplateSemesterRangeRequest request) {
        scoreWeightConfigRepository.lockAll();
        ScoreWeightConfig config = findConfig(publicId);
        if (!TemplateStatusRules.isApplied(statusOf(config))) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_NOT_APPLIED_STATUS);
        }
        Semester fromSemester = requireFromSemester(request.getFromSemesterId());
        Semester toSemester = findSemester(request.getToSemesterId());
        RangeChange change = planRangeChange(config, fromSemester, toSemester);

        config.setFromSemester(fromSemester);
        config.setToSemester(toSemester);
        config.setUpdatedBy(authenticationService.getAccountInfo());
        flushOrConflict();

        // Kỳ trong khoảng mới -> tính theo cấu hình này; kỳ rời khoảng -> không còn cấu hình, chưa có điểm Tổng kết
        ThesisScoreService thesisScoreService = thesisScoreServiceProvider.getObject();
        thesisScoreService.recalculateFinalScores(idsOf(change.inRange()), config);
        thesisScoreService.recalculateFinalScores(idsOf(change.released()), null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void cancelApply(UUID publicId) {
        scoreWeightConfigRepository.lockAll();
        ScoreWeightConfig config = findConfig(publicId);
        List<Semester> released = semestersInRange(config);
        validateCancelApply(config, released);

        config.setFromSemester(null);
        config.setToSemester(null);
        config.setUpdatedBy(authenticationService.getAccountInfo());
        flushOrConflict();

        // Các kỳ trong khoảng không còn cấu hình, không tự gán cấu hình khác
        thesisScoreServiceProvider.getObject().recalculateFinalScores(idsOf(released), null);
    }

    // ===================== Dùng nội bộ cho feature khác =====================

    @Override
    @Transactional(readOnly = true)
    public Optional<ScoreWeightConfig> findEffective(Semester semester) {
        if (semester == null || semester.getStartDate() == null) {
            return Optional.empty();
        }
        return scoreWeightConfigRepository.findCoveringSemesterStart(semester.getStartDate());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ScoreWeightConfig> findEffectiveForScoring(Semester semester) {
        if (semester == null || semester.getStartDate() == null) {
            return Optional.empty();
        }
        // Khóa đọc mọi cấu hình (không JOIN học kỳ) rồi lọc khoảng kỳ trong Java; số cấu hình rất ít
        return scoreWeightConfigRepository.lockAllForShare().stream()
                .filter(c -> c.getFromSemester() != null
                        && SemesterRangeRules.contains(c.getFromSemester(), c.getToSemester(), semester))
                .findFirst();
    }

    // ===================== Hàm phụ =====================

    /**
     * Kết quả kiểm tra một khoảng kỳ mới [from, to] của cấu hình:
     * - inRange : mọi học kỳ thuộc khoảng mới (tính điểm theo cấu hình này)
     * - assigned: học kỳ mới vào khoảng (trước đó không thuộc khoảng cũ)
     * - released: học kỳ thuộc khoảng cũ nhưng rời khỏi khoảng mới (sẽ không còn cấu hình)
     * Mỗi danh sách sắp theo start_date tăng dần.
     */
    private record RangeChange(List<Semester> inRange, List<Semester> assigned, List<Semester> released) {
    }

    /**
     * Kiểm tra khoảng kỳ mới [fromSemester, toSemester] (Áp dụng hoặc Sửa kỳ áp dụng) theo R1–R3, R5
     * và tính các học kỳ bị ảnh hưởng. Khi lưu phải gọi sau lockAll trong cùng transaction.
     */
    private RangeChange planRangeChange(ScoreWeightConfig config, Semester fromSemester, Semester toSemester) {
        Semester oldFrom = config.getFromSemester();
        Semester oldTo = config.getToSemester();
        boolean fromChanged = oldFrom == null || !oldFrom.getId().equals(fromSemester.getId());

        // Lấy học kỳ một lần từ start_date sớm hơn giữa "Từ kỳ" cũ và mới, rồi chia theo khoảng cũ / mới
        LocalDate loadFrom = oldFrom == null || fromSemester.getStartDate().isBefore(oldFrom.getStartDate())
                ? fromSemester.getStartDate()
                : oldFrom.getStartDate();
        List<Semester> candidates = semestersStartingFrom(loadFrom);
        List<Semester> oldRange = oldFrom == null
                ? List.of()
                : candidates.stream().filter(s -> SemesterRangeRules.contains(oldFrom, oldTo, s)).toList();
        List<Semester> newRange = candidates.stream()
                .filter(s -> SemesterRangeRules.contains(fromSemester, toSemester, s))
                .toList();
        // Kỳ thuộc khoảng cũ đã có phiếu nộp chính thức (Nháp chưa thuộc kỳ nào)
        Set<Long> submittedIds = evaluationSheetService.findSemesterIdsWithSubmittedSheets(idsOf(oldRange));

        // "Từ kỳ" chỉ đổi được khi các kỳ trong khoảng chưa có phiếu nộp chính thức
        if (fromChanged && !submittedIds.isEmpty()) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_HAS_SUBMITTED_SHEETS);
        }
        // R1 chỉ xét khi chọn "Từ kỳ" mới: cấu hình Đang áp dụng giữ nguyên "Từ kỳ" đã kết thúc vẫn được sửa "Đến kỳ"
        if (fromChanged && !SemesterRangeRules.isValidFromSemester(fromSemester, LocalDate.now())) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_FROM_SEMESTER_ENDED);
        }
        // R2
        if (!SemesterRangeRules.isValidOrder(fromSemester, toSemester)) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_SEMESTER_RANGE_INVALID);
        }
        // R3: không giao nhau với cấu hình khác đã áp dụng (kể cả Hết áp dụng); không tự cắt cấu hình kia
        List<ScoreWeightConfig> overlapping = scoreWeightConfigRepository.findOverlapping(config.getId(),
                fromSemester.getStartDate(), toSemester == null ? null : toSemester.getStartDate());
        if (!overlapping.isEmpty()) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_SEMESTER_OVERLAP, overlapMessage(overlapping.get(0)));
        }

        // R5: kỳ đã có phiếu nộp chính thức (thuộc khoảng cũ) không được rời khoảng
        if (!submittedIds.isEmpty()) {
            List<Semester> withSubmitted = oldRange.stream().filter(s -> submittedIds.contains(s.getId())).toList();
            List<Semester> excluded = SemesterRangeRules.findExcludedSemesters(withSubmitted, fromSemester, toSemester);
            if (!excluded.isEmpty()) {
                throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_SEMESTER_HAS_SHEETS_EXCLUDED,
                        ErrorCode.SCORE_WEIGHT_CONFIG_SEMESTER_HAS_SHEETS_EXCLUDED.getMessage() + ": "
                                + semesterNames(excluded));
            }
        }

        Set<Long> oldIds = new HashSet<>(idsOf(oldRange));
        Set<Long> newIds = new HashSet<>(idsOf(newRange));
        List<Semester> assigned = newRange.stream().filter(s -> !oldIds.contains(s.getId())).toList();
        List<Semester> released = oldRange.stream().filter(s -> !newIds.contains(s.getId())).toList();
        return new RangeChange(newRange, assigned, released);
    }

    // Hủy áp dụng: chỉ cấu hình đã áp dụng (chưa hết áp dụng) mà các kỳ trong khoảng chưa có phiếu nộp chính thức
    private void validateCancelApply(ScoreWeightConfig config, List<Semester> range) {
        if (!TemplateStatusRules.isApplied(statusOf(config))) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_NOT_APPLIED_STATUS);
        }
        if (hasSubmittedSheets(range)) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_HAS_SUBMITTED_SHEETS);
        }
    }

    private ScoreWeightConfigResponse toResponse(ScoreWeightConfig config, boolean hasSubmitted, LocalDate today) {
        TemplateDisplayStatus status = TemplateStatusRules.resolveStatus(
                config.getFromSemester(), config.getToSemester(), today);
        ScoreWeightConfigResponse response = scoreWeightConfigMapping.toResponse(config);
        response.setDisplayStatus(status);
        response.setDisplayStatusName(status.getDescription());
        response.setHasSubmittedSheets(hasSubmitted);
        response.setCanEdit(TemplateStatusRules.canEdit(status, hasSubmitted));
        // Trọng số luôn hợp lệ từ lúc tạo nên Nháp nào cũng áp dụng được
        response.setCanApply(TemplateStatusRules.canApply(status, true));
        response.setCanChangeFromSemester(TemplateStatusRules.canChangeFromSemester(status, hasSubmitted));
        response.setCanChangeToSemester(TemplateStatusRules.canChangeToSemester(status));
        response.setCanCancelApply(TemplateStatusRules.canCancelApply(status, hasSubmitted));
        response.setCanDelete(TemplateStatusRules.canDelete(status));
        response.setCreatedByName(fullName(config.getCreatedBy()));
        response.setUpdatedByName(fullName(config.getUpdatedBy()));
        return response;
    }

    private TemplateDisplayStatus statusOf(ScoreWeightConfig config) {
        return TemplateStatusRules.resolveStatus(config.getFromSemester(), config.getToSemester(), LocalDate.now());
    }

    private boolean hasSubmittedSheets(List<Semester> semesters) {
        return !semesters.isEmpty()
                && !evaluationSheetService.findSemesterIdsWithSubmittedSheets(idsOf(semesters)).isEmpty();
    }

    // Học kỳ thuộc khoảng áp dụng hiện tại của cấu hình; Nháp -> rỗng
    private List<Semester> semestersInRange(ScoreWeightConfig config) {
        if (config.getFromSemester() == null) {
            return List.of();
        }
        return rangeOf(config, semestersStartingFrom(config.getFromSemester().getStartDate()));
    }

    // Lọc các học kỳ (đã sắp theo start_date) thuộc khoảng áp dụng hiện tại của cấu hình
    private List<Semester> rangeOf(ScoreWeightConfig config, List<Semester> candidates) {
        Semester fromSemester = config.getFromSemester();
        if (fromSemester == null) {
            return List.of();
        }
        return candidates.stream()
                .filter(s -> SemesterRangeRules.contains(fromSemester, config.getToSemester(), s))
                .toList();
    }

    private List<Semester> semestersStartingFrom(LocalDate fromDate) {
        return semesterServiceProvider.getObject().findSemesterEntitiesStartingFrom(fromDate).stream()
                .sorted(Comparator.comparing(Semester::getStartDate).thenComparing(Semester::getId))
                .toList();
    }

    private Semester requireFromSemester(UUID fromSemesterId) {
        if (fromSemesterId == null) {
            throw new AppException(ErrorCode.EVALUATION_FROM_SEMESTER_NULL);
        }
        return semesterServiceProvider.getObject().getSemesterEntity(fromSemesterId);
    }

    // "Đến kỳ" không bắt buộc: null = chưa xác định kỳ kết thúc
    private Semester findSemester(UUID semesterId) {
        return semesterId == null ? null : semesterServiceProvider.getObject().getSemesterEntity(semesterId);
    }

    private ScoreWeightConfig findConfig(UUID publicId) {
        return scoreWeightConfigRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_NOT_FOUND));
    }

    private List<Long> idsOf(List<Semester> semesters) {
        return semesters.stream().map(Semester::getId).toList();
    }

    private String semesterNames(List<Semester> semesters) {
        return semesters.stream().map(Semester::getName).collect(Collectors.joining(", "));
    }

    // Lỗi trùng kỳ nêu tên cấu hình bị trùng và khoảng kỳ của nó
    private String overlapMessage(ScoreWeightConfig other) {
        String toName = other.getToSemester() == null ? "chưa xác định" : other.getToSemester().getName();
        return "Khoảng học kỳ bị trùng với cấu hình trọng số \"" + other.getName() + "\" ("
                + other.getFromSemester().getName() + " → " + toName + "). Hãy sửa \"Đến kỳ\" của cấu hình đó trước";
    }

    // Chuẩn hóa tên (xóa ký tự ẩn, gộp khoảng trắng); rỗng sau chuẩn hóa thì ném lỗi
    private String requireName(String value) {
        String normalized = TextNormalizer.normalize(value);
        if (normalized.isEmpty()) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_NAME_EMPTY);
        }
        return normalized;
    }

    // Flush ngay để lỗi optimistic lock (người khác lưu cùng lúc) trả 409 thay vì 500 lúc commit
    private void flushOrConflict() {
        try {
            scoreWeightConfigRepository.flush();
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_CONFIG_VERSION_CONFLICT);
        }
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
