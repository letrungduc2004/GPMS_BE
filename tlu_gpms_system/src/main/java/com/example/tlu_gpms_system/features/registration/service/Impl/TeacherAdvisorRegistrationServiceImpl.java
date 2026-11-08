package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationDeadlineResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.TeacherAdvisorRegistrationListResponse;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.mapper.AdvisorRegistrationMapper;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.registration.service.TeacherAdvisorRegistrationService;
import com.example.tlu_gpms_system.features.semester.entity.Deadline;
import com.example.tlu_gpms_system.features.semester.entity.DeadlineType;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.DeadlineService;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TeacherAdvisorRegistrationServiceImpl
        implements TeacherAdvisorRegistrationService {

    private final AuthenticationService authenticationService;
    private final TeacherService teacherService;
    private final AdvisorRegistrationRepository registrationRepository;
    private final AdvisorService advisorService;
    private final AdvisorRegistrationMapper mapper;
    private final NotificationService notificationService;
    private final DeadlineService deadlineService;
    private final SemesterService semesterService;

    // Các trạng thái đang chiếm quota.
    private static final List<RegistrationStatus> OCCUPYING_STATUSES =
            List.of(
                    RegistrationStatus.TEACHER_APPROVED,
                    RegistrationStatus.HOD_APPROVED,
                    RegistrationStatus.ASSIGNED_BY_HOD
            );

    // =========================================================
    // 1. LẤY GIẢNG VIÊN ĐANG ĐĂNG NHẬP
    // =========================================================

    private Teacher getCurrentTeacher() {
        Account account = authenticationService.getAccountInfo();
        if (account == null) {
            throw new AppException(
                    ErrorCode.UNAUTHORIZED,
                    "Không tìm thấy thông tin tài khoản đăng nhập"
            );
        }
        return teacherService.findTeacherByEmail(account.getEmail())
                .orElseThrow(() -> new AppException(
                        ErrorCode.FORBIDDEN,
                        "Tài khoản hiện tại không phải là giảng viên"
                ));
    }

    // =========================================================
    // 2. LẤY ĐƠN VÀ KIỂM TRA QUYỀN TRUY CẬP
    // =========================================================

    private AdvisorRegistration getRegistration(
            UUID publicId,
            Long teacherId
    ) {

        return registrationRepository.findByPublicIdAndLecturerId(
                publicId,
                teacherId
        ).orElseThrow(() -> new AppException(
                ErrorCode.REGISTRATION_NOT_FOUND,
                "Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập"
        ));
    }

    // =========================================================
    // 3. KIỂM TRA TRẠNG THÁI ĐƠN
    // =========================================================

    private void checkPending(AdvisorRegistration registration) {

        if (registration.getStatus() != RegistrationStatus.PENDING) {
            throw new AppException(
                    ErrorCode.REGISTRATION_STATUS_INVALID,
                    "Đơn đăng ký này đã được xử lý trước đó"
            );
        }
    }

    // =========================================================
    // 4. KIỂM TRA QUOTA CỦA GIẢNG VIÊN
    // =========================================================

    private void checkQuota(
            AdvisorRegistration registration,
            Teacher teacher
    ) {

        // Bước 1: Tìm quota của giảng viên trong học kỳ tương ứng
        // thông qua AdvisorService.
        SemesterAdvisor semesterAdvisor = advisorService
                .findSemesterAdvisorByTeacherPublicId(
                        registration.getSemester().getId(),
                        teacher.getPublicId()
                )
                .orElseThrow(() -> new AppException(
                        ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER,
                        "Giảng viên chưa được phân bổ quota trong học kỳ này"
                ));

        // Bước 2: Kiểm tra quota có đang hoạt động không.
        if (semesterAdvisor.getStatus() != ActiveStatus.ACTIVE) {
            throw new AppException(
                    ErrorCode.INVALID_REQUEST,
                    "Quota hướng dẫn của giảng viên hiện không hoạt động"
            );
        }

        // Bước 3: Kiểm tra số suất tối đa đã được cấu hình chưa.
        Integer maxStudents = semesterAdvisor.getMaxStudents();

        if (maxStudents == null || maxStudents <= 0) {
            throw new AppException(
                    ErrorCode.INVALID_REQUEST,
                    "Quota hướng dẫn của giảng viên chưa được cấu hình hợp lệ"
            );
        }

        // Bước 4: Đếm số đơn đang chiếm quota, loại trừ đơn hiện tại.
        long occupiedSlots = registrationRepository
                .countOccupiedSlotsExcludingRegistration(
                        registration.getSemester().getId(),
                        teacher.getId(),
                        OCCUPYING_STATUSES,
                        registration.getId()
                );

        // Bước 5: Kiểm tra số lượng đã đạt quota tối đa chưa.
        if (occupiedSlots >= maxStudents) {
            throw new AppException(
                    ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                    "Giảng viên đã đủ số lượng sinh viên hướng dẫn, không thể duyệt đơn"
            );
        }
    }

    // =========================================================
    // 5. LẤY DANH SÁCH ĐƠN ĐĂNG KÝ GỬI ĐẾN GIẢNG VIÊN
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('VIEW_ADVISOR_REQUEST') or hasRole('SUPERVISOR')")
    public TeacherAdvisorRegistrationListResponse getAllRegistrations(
            UUID semesterPublicId,
            RegistrationStatus status,
            String keyword
    ) {

        Teacher teacher = getCurrentTeacher();

        // Lấy danh sách đơn theo học kỳ, trạng thái và keyword.
        List<AdvisorRegistration> registrations =
                registrationRepository.findByTeacherAndSemesterAndStatus(
                        teacher.getId(),
                        semesterPublicId,
                        status,
                        keyword
                );

        // Đếm số lượng đơn đang chờ duyệt.
        long pendingCount =
                registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatus(
                        teacher.getId(),
                        semesterPublicId,
                        RegistrationStatus.PENDING
                );

        // Đếm số lượng đơn đã được duyệt.
        long approvedCount =
                registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatus(
                        teacher.getId(),
                        semesterPublicId,
                        RegistrationStatus.TEACHER_APPROVED
                );

        // Đếm số lượng đơn đã bị từ chối.
        long rejectedCount =
                registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatus(
                        teacher.getId(),
                        semesterPublicId,
                        RegistrationStatus.REJECTED
                );

        // Tổng số đơn.
        long totalCount =
                registrationRepository.countByLecturer_IdAndSemester_PublicId(
                        teacher.getId(),
                        semesterPublicId
                );

        // Chuyển danh sách entity thành response DTO.
        List<AdvisorRegistrationResponse> registrationResponses =
                registrations.stream()
                        .map(mapper::toResponse)
                        .collect(Collectors.toList());

        return TeacherAdvisorRegistrationListResponse.builder()
                .registrations(registrationResponses)
                .pendingCount(pendingCount)
                .approvedCount(approvedCount)
                .rejectedCount(rejectedCount)
                .totalCount(totalCount)
                .build();
    }

    // =========================================================
    // 6. XEM CHI TIẾT ĐƠN ĐĂNG KÝ
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('VIEW_ADVISOR_REQUEST') or hasRole('SUPERVISOR')")
    public AdvisorRegistrationResponse getRegistrationDetail(UUID publicId) {

        Teacher teacher = getCurrentTeacher();

        AdvisorRegistration registration =
                getRegistration(publicId, teacher.getId());

        return mapper.toResponse(registration);
    }

    // =========================================================
    // 7. DUYỆT ĐƠN ĐĂNG KÝ
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('REVIEW_ADVISOR_REQUEST') or hasRole('SUPERVISOR')")
    @Transactional(rollbackFor = Exception.class)
    public AdvisorRegistrationResponse approveRegistration(UUID publicId) {

        // Bước 1: Lấy thông tin giảng viên đang đăng nhập.
        Teacher teacher = getCurrentTeacher();

        // Bước 2: Tìm đơn đăng ký thuộc giảng viên hiện tại.
        AdvisorRegistration registration =
                getRegistration(publicId, teacher.getId());

        // Bước 3: Kiểm tra đơn phải đang chờ duyệt.
        checkPending(registration);

        // Bước 4: Kiểm tra thời hạn xử lý đơn đăng ký GVHD.
        checkRegistrationDeadline(registration);

        // Bước 5: Kiểm tra quota trước khi duyệt.
        checkQuota(registration, teacher);

        // Bước 6: Cập nhật trạng thái đơn.
        registration.setStatus(RegistrationStatus.TEACHER_APPROVED);
        registration.setProcessedAt(LocalDateTime.now());

        // Bước 7: Lưu dữ liệu.
        AdvisorRegistration saved = registrationRepository.save(registration);

        // Bước 8: Trả kết quả.
        return mapper.toResponse(saved);
    }

    // =========================================================
    // 8. TỪ CHỐI ĐƠN ĐĂNG KÝ VÀ GỬI THÔNG BÁO
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('REVIEW_ADVISOR_REQUEST') or hasRole('SUPERVISOR')")
    @Transactional(rollbackFor = Exception.class)
    public AdvisorRegistrationResponse rejectRegistration(UUID publicId) {

        // Bước 1: Lấy thông tin giảng viên đang đăng nhập.
        Teacher teacher = getCurrentTeacher();

        // Bước 2: Tìm đơn đăng ký thuộc giảng viên hiện tại.
        AdvisorRegistration registration = getRegistration(
                publicId,
                teacher.getId()
        );

        // Bước 3: Kiểm tra đơn phải đang chờ duyệt.
        checkPending(registration);

        // Bước 4: Kiểm tra thời hạn xử lý đơn đăng ký GVHD.
        checkRegistrationDeadline(registration);

        // Bước 5: Lấy tài khoản sinh viên nhận thông báo.
        if (registration.getStudent() == null
                || registration.getStudent().getAccount() == null) {

            throw new AppException(
                    ErrorCode.STUDENT_NOT_FOUND,
                    "Không tìm thấy tài khoản sinh viên để gửi thông báo"
            );
        }

        Account studentAccount = registration.getStudent().getAccount();

        // Bước 6: Cập nhật trạng thái đơn thành REJECTED.
        registration.setStatus(RegistrationStatus.REJECTED);
        registration.setProcessedAt(LocalDateTime.now());

        // Bước 7: Lưu đơn đăng ký.
        AdvisorRegistration saved = registrationRepository.save(registration);

        // Bước 8: Tạo và gửi thông báo cho sinh viên.
        String message = "Đơn đăng ký giảng viên hướng dẫn của bạn đã bị từ chối. "
                + "Vui lòng kiểm tra thông tin đơn đăng ký.";

        notificationService.pushNotification(message, studentAccount);

        // Bước 9: Trả kết quả.
        return mapper.toResponse(saved);
    }

    // =========================================================
    // 9. KIỂM TRA THỜI HẠN XỬ LÝ ĐƠN ĐĂNG KÝ GVHD
    // =========================================================

    private void checkRegistrationDeadline(AdvisorRegistration registration) {

        if (registration.getSemester() == null
                || registration.getSemester().getStatus() != SemesterStatus.ONGOING) {

            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Học kỳ không còn trong thời gian xử lý đơn đăng ký GVHD"
            );
        }

        List<Deadline> deadlines = deadlineService.getBySemesterIdAndType(
                registration.getSemester().getId(),
                DeadlineType.ADVISOR_REGISTRATION
        );

        LocalDateTime now = LocalDateTime.now();

        boolean isDeadlineOpen = deadlines.stream()
                .filter(Deadline::getIsActive)
                .anyMatch(deadline ->
                        !now.isBefore(deadline.getStartDate())
                                && !now.isAfter(deadline.getEndDate())
                );

        if (!isDeadlineOpen) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Đã hết thời hạn xử lý đơn đăng ký GVHD"
            );
        }
    }

    @Override
    @Transactional(readOnly = true)
    public AdvisorRegistrationDeadlineResponse getRegistrationDeadline(UUID semesterPublicId) {

        // 1. Tìm học kỳ thông qua SemesterService
        Semester semester = semesterService.getSemesterEntity(semesterPublicId);

        // 2. Lấy deadline đăng ký GVHD thông qua DeadlineService
        List<Deadline> deadlines = deadlineService.getBySemesterIdAndType(
                semester.getId(),
                DeadlineType.ADVISOR_REGISTRATION
        );

        LocalDateTime now = LocalDateTime.now();

        // 3. Tìm deadline đang mở
        List<Deadline> openDeadlines = deadlines.stream()
                .filter(deadline -> deadline.isOpen(now))
                .toList();

        if (openDeadlines.size() > 1) {
            throw new AppException(
                    ErrorCode.SEMESTER_CONFIG_INVALID,
                    "Có nhiều Deadline đăng ký GVHD đang mở trong học kỳ này"
            );
        }

        // 4. Chọn deadline
        Deadline selectedDeadline;

        if (openDeadlines.size() == 1) {
            selectedDeadline = openDeadlines.get(0);
        } else if (!deadlines.isEmpty()) {
            selectedDeadline = deadlines.get(0);
        } else {
            selectedDeadline = null;
        }

        // 5. Không có deadline
        if (selectedDeadline == null) {
            return AdvisorRegistrationDeadlineResponse.builder()
                    .semesterPublicId(semester.getPublicId())
                    .name(null)
                    .startDate(null)
                    .endDate(null)
                    .isActive(null)
                    .status("NOT_CONFIGURED")
                    .build();
        }

        // 6. Xác định trạng thái deadline
        String status;

        if (!Boolean.TRUE.equals(selectedDeadline.getIsActive())) {
            status = "INACTIVE";

        } else if (selectedDeadline.getStartDate() != null
                && now.isBefore(selectedDeadline.getStartDate())) {
            status = "NOT_STARTED";

        } else if (selectedDeadline.getEndDate() != null
                && now.isAfter(selectedDeadline.getEndDate())) {
            status = "CLOSED";

        } else {
            status = "OPEN";
        }

        // 7. Trả kết quả
        return AdvisorRegistrationDeadlineResponse.builder()
                .semesterPublicId(semester.getPublicId())
                .name(selectedDeadline.getName())
                .startDate(selectedDeadline.getStartDate())
                .endDate(selectedDeadline.getEndDate())
                .isActive(selectedDeadline.getIsActive())
                .status(status)
                .build();
    }
}