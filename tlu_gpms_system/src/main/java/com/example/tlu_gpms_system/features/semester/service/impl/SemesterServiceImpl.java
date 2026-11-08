package com.example.tlu_gpms_system.features.semester.service.impl;

import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterConfigRequest;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterRequest;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterConfigResponse;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterResponse;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.entity.SemesterConfig;
import com.example.tlu_gpms_system.features.semester.mapper.SemesterMapping;
import com.example.tlu_gpms_system.features.semester.repository.SemesterConfigRepository;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SemesterServiceImpl implements SemesterService {

    private final SemesterRepository semesterRepository;
    private final SemesterConfigRepository semesterConfigRepository;
    private final SemesterMapping semesterMapping;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SemesterResponse> getAll(String keyword, String status, Pageable pageable) {
        SemesterStatus statusEnum = null;
        if (status != null && !status.trim().isEmpty() && !"ALL".equalsIgnoreCase(status.trim())) {
            statusEnum = SemesterStatus.fromValue(status.trim());
        }

        Page<Semester> page = semesterRepository.findAllWithFilter(keyword, statusEnum, pageable);
        return PageResponse.from(page.map(semesterMapping::toResponse));
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('VIEW_SEMESTER')")
    @Transactional(readOnly = true)
    public SemesterResponse getByPublicId(UUID publicId) {
        Semester semester = semesterRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.SEMESTER_NOT_FOUND));
        return semesterMapping.toResponse(semester);
    }

    @Override
    @Transactional(readOnly = true)
    public Semester getSemesterEntity(UUID publicId) {
        return semesterRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.SEMESTER_NOT_FOUND));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Semester> findCurrentSemesterEntity() {
        return semesterRepository.findSemesterByDate(LocalDate.now())
                .or(() -> semesterRepository.findFirstByStatus(SemesterStatus.ONGOING));
    }

    @Override
    @Transactional(readOnly = true)
    public Semester resolveSemesterEntity(String semesterIdStr) {
        if (semesterIdStr == null || semesterIdStr.isBlank() || "current".equalsIgnoreCase(semesterIdStr)) {
            return findCurrentSemesterEntity()
                    .orElseThrow(() -> new AppException(ErrorCode.CURRENT_SEMESTER_NOT_FOUND));
        }
        try {
            Long id = Long.parseLong(semesterIdStr);
            return semesterRepository.findById(id)
                    .orElseThrow(() -> new AppException(ErrorCode.SEMESTER_NOT_FOUND));
        } catch (NumberFormatException ignored) {
        }
        try {
            UUID publicId = UUID.fromString(semesterIdStr);
            return getSemesterEntity(publicId);
        } catch (IllegalArgumentException ignored) {
        }
        throw new AppException(ErrorCode.SEMESTER_NOT_FOUND);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Semester saveSemesterEntity(Semester semester) {
        return semesterRepository.save(semester);
    }

    @Override
    @Transactional
    public SemesterResponse getCurrentSemester() {
        LocalDate today = LocalDate.now();
        // 1. Tìm học kỳ chứa ngày hôm nay hoặc đang có trạng thái ONGOING
        Semester semester = semesterRepository.findSemesterByDate(today)
                .or(() -> semesterRepository.findFirstByStatus(SemesterStatus.ONGOING))
                .orElse(null);

        // 2. Nếu chưa có học kỳ nào, tự động kích hoạt đồng bộ để khởi tạo
        if (semester == null) {
            autoSyncSemesters();
            semester = semesterRepository.findSemesterByDate(today)
                    .or(() -> semesterRepository.findFirstByStatus(SemesterStatus.ONGOING))
                    .orElseThrow(() -> new AppException(ErrorCode.SEMESTER_NOT_FOUND));
        }

        return semesterMapping.toResponse(semester);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('UPDATE_SEMESTER')")
    public void update(UUID publicId, SemesterRequest request) {
        Semester entity = semesterRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        if (request.getStartDate() == null) {
            throw new AppException(ErrorCode.SEMESTER_START_DATE_NULL);
        }
        if (request.getEndDate() == null) {
            throw new AppException(ErrorCode.SEMESTER_END_DATE_NULL);
        }

        // Ràng buộc: Ngày bắt đầu phải đứng trước ngày kết thúc
        if (!request.getStartDate().isBefore(request.getEndDate())) {
            throw new AppException(ErrorCode.INVALID_SEMESTER_DATES);
        }

        // Ràng buộc: Khoảng thời gian không được trùng lặp với học kỳ khác
        var overlappingSemesters = semesterRepository.findOverlappingSemesters(
                publicId, request.getStartDate(), request.getEndDate()
        );
        if (!overlappingSemesters.isEmpty()) {
            throw new AppException(ErrorCode.SEMESTER_DATE_OVERLAP);
        }

        // Cập nhật tên nếu có truyền vào và khác tên cũ
        if (request.getName() != null && !request.getName().trim().isEmpty()) {
            String trimmedName = request.getName().trim();
            if (semesterRepository.existsByNameAndPublicIdNot(trimmedName, publicId)) {
                throw new AppException(ErrorCode.SEMESTER_NAME_EXIST);
            }
            entity.setName(trimmedName);
        }

        if (request.getAcademicYear() != null && !request.getAcademicYear().trim().isEmpty()) {
            entity.setAcademicYear(request.getAcademicYear().trim());
        }
        if (request.getTerm() != null && !request.getTerm().trim().isEmpty()) {
            entity.setTerm(request.getTerm().trim());
        }

        entity.setStartDate(request.getStartDate());
        entity.setEndDate(request.getEndDate());

        // Trạng thái (status) tự động tính toán lại theo khoảng thời gian mới
        entity.setStatus(entity.calculateStatus());
        semesterRepository.save(entity);

        // Nếu người dùng chọn lưu khung thời gian này làm chuẩn cho các năm tiếp theo:
        if (Boolean.TRUE.equals(request.getApplyToFutureSemesters())) {
            SemesterConfig config = getOrCreateConfig();
            int startMonth = request.getStartDate().getMonthValue();
            int startDay = request.getStartDate().getDayOfMonth();
            int endMonth = request.getEndDate().getMonthValue();
            int endDay = request.getEndDate().getDayOfMonth();

            if (entity.getName() != null && entity.getName().contains("Học kỳ 2")) {
                config.setTerm2StartMonth(startMonth);
                config.setTerm2StartDay(startDay);
                config.setTerm2EndMonth(endMonth);
                config.setTerm2EndDay(endDay);
            } else {
                config.setTerm1StartMonth(startMonth);
                config.setTerm1StartDay(startDay);
                config.setTerm1EndMonth(endMonth);
                config.setTerm1EndDay(endDay);
            }
            semesterConfigRepository.save(config);
            log.info("Đã áp dụng mốc thời gian của '{}' làm chuẩn tự động cho tất cả các năm học tiếp theo", entity.getName());
        }

        log.info("Cập nhật thời gian học kỳ '{}': [{} - {}], trạng thái mới: {}",
                entity.getName(), entity.getStartDate(), entity.getEndDate(), entity.getStatus());
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('VIEW_SEMESTER')")
    public SemesterConfigResponse getSemesterConfig() {
        return toConfigResponse(getOrCreateConfig());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('UPDATE_SEMESTER')")
    public SemesterConfigResponse updateSemesterConfig(SemesterConfigRequest request) {
        if (request.getTerm1StartMonth() == null || request.getTerm1EndMonth() == null ||
            request.getTerm2StartMonth() == null || request.getTerm2EndMonth() == null) {
            throw new AppException(ErrorCode.SEMESTER_CONFIG_INVALID);
        }

        SemesterConfig config = getOrCreateConfig();

        config.setTerm1StartMonth(request.getTerm1StartMonth());
        config.setTerm1StartDay(request.getTerm1StartDay() != null ? request.getTerm1StartDay() : 1);
        config.setTerm1EndMonth(request.getTerm1EndMonth());
        config.setTerm1EndDay(request.getTerm1EndDay() != null ? request.getTerm1EndDay() : 31);

        config.setTerm2StartMonth(request.getTerm2StartMonth());
        config.setTerm2StartDay(request.getTerm2StartDay() != null ? request.getTerm2StartDay() : 1);
        config.setTerm2EndMonth(request.getTerm2EndMonth());
        config.setTerm2EndDay(request.getTerm2EndDay() != null ? request.getTerm2EndDay() : 31);

        semesterConfigRepository.save(config);
        log.info("Cập nhật cấu hình khung thời gian học kỳ thành công: Kỳ 1 (T{}-T{}), Kỳ 2 (T{}-T{})",
                config.getTerm1StartMonth(), config.getTerm1EndMonth(),
                config.getTerm2StartMonth(), config.getTerm2EndMonth());

        // Tự động đồng bộ và áp dụng khung thời gian mới cho các kỳ trong hệ thống
        autoSyncSemesters();

        return toConfigResponse(config);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void autoSyncSemesters() {
        LocalDate today = LocalDate.now();
        int month = today.getMonthValue();
        int year = today.getYear();

        SemesterConfig config = getOrCreateConfig();
        int m1Start = config.getTerm1StartMonth();
        int d1Start = config.getTerm1StartDay();
        int m1End = config.getTerm1EndMonth();
        int d1End = config.getTerm1EndDay();

        int m2Start = config.getTerm2StartMonth();
        int d2Start = config.getTerm2StartDay();
        int m2End = config.getTerm2EndMonth();
        int d2End = config.getTerm2EndDay();

        int academicStartYear;
        int semesterNum;
        LocalDate defaultStart;
        LocalDate defaultEnd;

        // Tính toán học kỳ dựa theo cấu hình chu kỳ năm học:
        if (month >= m1Start) {
            // Ví dụ: Tháng >= 9: Kỳ 1 năm học year-(year+1)
            academicStartYear = year;
            semesterNum = 1;
            defaultStart = createSafeDate(year, m1Start, d1Start);
            defaultEnd = createSafeDate(year + 1, m1End, d1End);
        } else if (month <= m1End) {
            // Ví dụ: Tháng 1: Vẫn là Kỳ 1 năm học (year-1)-year
            academicStartYear = year - 1;
            semesterNum = 1;
            defaultStart = createSafeDate(year - 1, m1Start, d1Start);
            defaultEnd = createSafeDate(year, m1End, d1End);
        } else if (month >= m2Start && month <= m2End) {
            // Ví dụ: Tháng 2-7: Kỳ 2 năm học (year-1)-year
            academicStartYear = year - 1;
            semesterNum = 2;
            defaultStart = createSafeDate(year, m2Start, d2Start);
            defaultEnd = createSafeDate(year, m2End, d2End);
        } else {
            // Khoảng nghỉ trước khi bắt đầu Kỳ 1 (Ví dụ: Kỳ 1 bắt đầu tháng 9, hôm nay là tháng 8)
            // Chuẩn bị cho Kỳ 1 của năm học mới
            academicStartYear = year;
            semesterNum = 1;
            defaultStart = createSafeDate(year, m1Start, d1Start);
            defaultEnd = createSafeDate(year + 1, m1End, d1End);
        }

        String currentName = String.format("Học kỳ %d năm học %d-%d", semesterNum, academicStartYear, academicStartYear + 1);

        // Xác định học kỳ tiếp theo
        int nextSemesterNum;
        int nextAcademicStartYear;
        LocalDate nextDefaultStart;
        LocalDate nextDefaultEnd;

        if (semesterNum == 1) {
            nextSemesterNum = 2;
            nextAcademicStartYear = academicStartYear;
            nextDefaultStart = createSafeDate(academicStartYear + 1, m2Start, d2Start);
            nextDefaultEnd = createSafeDate(academicStartYear + 1, m2End, d2End);
        } else {
            nextSemesterNum = 1;
            nextAcademicStartYear = academicStartYear + 1;
            nextDefaultStart = createSafeDate(academicStartYear + 1, m1Start, d1Start);
            nextDefaultEnd = createSafeDate(academicStartYear + 2, m1End, d1End);
        }

        String nextName = String.format("Học kỳ %d năm học %d-%d", nextSemesterNum, nextAcademicStartYear, nextAcademicStartYear + 1);

        // 1. Kiểm tra và tự động thêm học kỳ hiện tại nếu chưa tồn tại
        var currentOpt = semesterRepository.findByName(currentName)
                .or(() -> semesterRepository.findSemesterByDate(today));

        if (currentOpt.isEmpty()) {
            Semester currentSemester = Semester.builder()
                    .name(currentName)
                    .academicYear(String.format("%d-%d", academicStartYear, academicStartYear + 1))
                    .term(String.format("Học kỳ %d", semesterNum))
                    .startDate(defaultStart)
                    .endDate(defaultEnd)
                    .status(today.isBefore(defaultStart) ? SemesterStatus.UPCOMING : SemesterStatus.ONGOING)
                    .build();
            semesterRepository.save(currentSemester);
            log.info("Tự động khởi tạo học kỳ: {} [{} - {}], trạng thái: {}",
                    currentName, defaultStart, defaultEnd, currentSemester.getStatus());
        }

        // 2. Kiểm tra và chuẩn bị học kỳ tiếp theo (UPCOMING) để người dùng có thể chỉnh sửa thời gian trước khi bắt đầu
        var nextOpt = semesterRepository.findByName(nextName);
        if (nextOpt.isEmpty()) {
            var overlaps = semesterRepository.findOverlappingSemesters(null, nextDefaultStart, nextDefaultEnd);
            if (overlaps.isEmpty()) {
                Semester nextSemester = Semester.builder()
                        .name(nextName)
                        .academicYear(String.format("%d-%d", nextAcademicStartYear, nextAcademicStartYear + 1))
                        .term(String.format("Học kỳ %d", nextSemesterNum))
                        .startDate(nextDefaultStart)
                        .endDate(nextDefaultEnd)
                        .status(SemesterStatus.UPCOMING)
                        .build();
                semesterRepository.save(nextSemester);
                log.info("Tự động chuẩn bị học kỳ tiếp theo: {} [{} - {}]", nextName, nextDefaultStart, nextDefaultEnd);
            }
        }

        // 3. Đồng bộ trạng thái cho toàn bộ học kỳ dựa trên ngày hiện tại và khoảng thời gian thực tế đã cấu hình
        var allSemesters = semesterRepository.findAll();
        for (Semester s : allSemesters) {
            SemesterStatus expectedStatus = s.calculateStatus(today);
            if (s.getStatus() != expectedStatus) {
                log.info("Tự động chuyển trạng thái học kỳ '{}': {} -> {}", s.getName(), s.getStatus(), expectedStatus);
                s.setStatus(expectedStatus);
                semesterRepository.save(s);
            }
        }
    }

    private SemesterConfig getOrCreateConfig() {
        return semesterConfigRepository.findFirstByOrderByIdAsc()
                .orElseGet(() -> semesterConfigRepository.save(
                        SemesterConfig.builder()
                                .term1StartMonth(8)
                                .term1StartDay(1)
                                .term1EndMonth(1)
                                .term1EndDay(31)
                                .term2StartMonth(2)
                                .term2StartDay(1)
                                .term2EndMonth(7)
                                .term2EndDay(31)
                                .build()
                ));
    }

    private LocalDate createSafeDate(int year, int month, int day) {
        int maxDay = YearMonth.of(year, month).lengthOfMonth();
        int safeDay = Math.min(Math.max(1, day), maxDay);
        return LocalDate.of(year, month, safeDay);
    }

    private SemesterConfigResponse toConfigResponse(SemesterConfig config) {
        return SemesterConfigResponse.builder()
                .term1StartMonth(config.getTerm1StartMonth())
                .term1StartDay(config.getTerm1StartDay())
                .term1EndMonth(config.getTerm1EndMonth())
                .term1EndDay(config.getTerm1EndDay())
                .term2StartMonth(config.getTerm2StartMonth())
                .term2StartDay(config.getTerm2StartDay())
                .term2EndMonth(config.getTerm2EndMonth())
                .term2EndDay(config.getTerm2EndDay())
                .term1Description(String.format("Học kỳ 1: Ngày %02d/%02d đến %02d/%02d (năm sau)",
                        config.getTerm1StartDay(), config.getTerm1StartMonth(),
                        config.getTerm1EndDay(), config.getTerm1EndMonth()))
                .term2Description(String.format("Học kỳ 2: Ngày %02d/%02d đến %02d/%02d",
                        config.getTerm2StartDay(), config.getTerm2StartMonth(),
                        config.getTerm2EndDay(), config.getTerm2EndMonth()))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Semester> findOngoingSemesterEntities() {
        return semesterRepository.findAll().stream()
                .filter(s -> s.getStatus() == SemesterStatus.ONGOING)
                .toList();
    }
}


