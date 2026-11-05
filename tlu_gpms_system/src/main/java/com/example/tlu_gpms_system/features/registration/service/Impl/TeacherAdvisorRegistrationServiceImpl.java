
package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.TeacherAdvisorRegistrationListResponse;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.mapper.AdvisorRegistrationMapper;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.registration.service.TeacherAdvisorRegistrationService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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
    private final TeacherRepository teacherRepository;
    private final AdvisorRegistrationRepository registrationRepository;
    private final SemesterAdvisorRepository semesterAdvisorRepository;
    private final AdvisorRegistrationMapper mapper;

    // Các trạng thái đang chiếm quota
    private static final List<RegistrationStatus> OCCUPYING_STATUSES =
            List.of(
                    RegistrationStatus.TEACHER_APPROVED,
                    RegistrationStatus.HOD_APPROVED,
                    RegistrationStatus.ASSIGNED_BY_HOD
            );

    // Lấy thông tin giảng viên đang đăng nhập
    private Teacher getCurrentTeacher() {

        Account account = authenticationService.getAccountInfo();

        if (account == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Không tìm thấy thông tin tài khoản đăng nhập"
            );
        }

        return teacherRepository.findByEmail(account.getEmail())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Tài khoản hiện tại không phải là giảng viên"
                ));
    }

    // Lấy đơn đăng ký và kiểm tra đơn có thuộc giảng viên hiện tại không
    private AdvisorRegistration getRegistration(
            UUID publicId,
            Long teacherId
    ) {

        return registrationRepository.findByPublicIdAndLecturerId(
                publicId,
                teacherId
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập"
        ));
    }

    // Chỉ cho phép xử lý đơn đang chờ duyệt
    private void checkPending(AdvisorRegistration registration) {

        if (registration.getStatus() != RegistrationStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Đơn đăng ký này đã được xử lý trước đó"
            );
        }
    }

    // Kiểm tra quota của giảng viên trước khi duyệt đơn
    private void checkQuota(
            AdvisorRegistration registration,
            Teacher teacher
    ) {

        // 1. Tìm quota của giảng viên trong học kỳ tương ứng
        SemesterAdvisor semesterAdvisor = semesterAdvisorRepository
                .findBySemesterIdAndTeacherId(
                        registration.getSemester().getId(),
                        teacher.getId()
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Giảng viên chưa được phân bổ quota trong học kỳ này"
                ));

        // 2. Kiểm tra quota có đang hoạt động không
        if (semesterAdvisor.getStatus() != ActiveStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Quota hướng dẫn của giảng viên hiện không hoạt động"
            );
        }

        // 3. Đếm số đơn đang chiếm quota, loại trừ đơn hiện tại
        long occupiedSlots = registrationRepository
                .countOccupiedSlotsExcludingRegistration(
                        registration.getSemester().getId(),
                        teacher.getId(),
                        OCCUPYING_STATUSES,
                        registration.getId()
                );

        // 4. Kiểm tra số lượng đã đạt quota tối đa chưa
        if (occupiedSlots >= semesterAdvisor.getMaxStudents()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Giảng viên đã đủ số lượng sinh viên hướng dẫn, không thể duyệt đơn"
            );
        }
    }

    // Lấy danh sách đơn đăng ký gửi đến giảng viên
    @Override
    public TeacherAdvisorRegistrationListResponse getAllRegistrations(
            UUID semesterPublicId,
            RegistrationStatus status,
            String keyword
    ) {

        Teacher teacher = getCurrentTeacher();

        // Lấy danh sách đơn theo học kỳ và trạng thái và keyword
        List<AdvisorRegistration> registrations =
                registrationRepository.findByTeacherAndSemesterAndStatus(
                        teacher.getId(),
                        semesterPublicId,
                        status,
                        keyword
                );

        // Đếm số lượng đơn của từng trạng thái
        long pendingCount =
                registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatus(
                        teacher.getId(),
                        semesterPublicId,
                        RegistrationStatus.PENDING
                );

        long approvedCount =
                registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatus(
                        teacher.getId(),
                        semesterPublicId,
                        RegistrationStatus.TEACHER_APPROVED
                );

        long rejectedCount =
                registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatus(
                        teacher.getId(),
                        semesterPublicId,
                        RegistrationStatus.REJECTED
                );

        long totalCount =
                registrationRepository.countByLecturer_IdAndSemester_PublicId(
                        teacher.getId(),
                        semesterPublicId
                );

        // Chuyển danh sách entity thành response DTO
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

    // Xem chi tiết đơn đăng ký
    @Override
    public AdvisorRegistrationResponse getRegistrationDetail(UUID publicId) {
        Teacher teacher = getCurrentTeacher();
        AdvisorRegistration registration = getRegistration(publicId, teacher.getId());
        return mapper.toResponse(registration);
    }

    // Duyệt đơn đăng ký
    @Override
    @Transactional
    public AdvisorRegistrationResponse approveRegistration(UUID publicId) {
        // 1. Lấy thông tin giảng viên đang đăng nhập
        Teacher teacher = getCurrentTeacher();
        // 2. Tìm đơn đăng ký thuộc giảng viên hiện tại
        AdvisorRegistration registration = getRegistration(publicId, teacher.getId());
        // 3. Kiểm tra đơn phải đang chờ duyệt
        checkPending(registration);
        // 4. Kiểm tra quota trước khi duyệt
        checkQuota(registration, teacher);
        // 5. Cập nhật trạng thái đơn
        registration.setStatus(RegistrationStatus.TEACHER_APPROVED);
        registration.setProcessedAt(LocalDateTime.now());
        // 6. Lưu dữ liệu
        AdvisorRegistration saved = registrationRepository.save(registration);
        // 7. Trả kết quả
        return mapper.toResponse(saved);
    }

    // Từ chối đơn đăng ký
    @Override
    @Transactional
    public AdvisorRegistrationResponse rejectRegistration(UUID publicId) {
        Teacher teacher = getCurrentTeacher();
        AdvisorRegistration registration = getRegistration(publicId, teacher.getId());
        checkPending(registration);
        registration.setStatus(RegistrationStatus.REJECTED);
        registration.setProcessedAt(LocalDateTime.now());
        AdvisorRegistration saved = registrationRepository.save(registration);
        return mapper.toResponse(saved);
    }
}
