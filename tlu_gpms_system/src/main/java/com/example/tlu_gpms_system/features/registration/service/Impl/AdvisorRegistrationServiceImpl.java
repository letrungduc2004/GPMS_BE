package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.dto.request.SubmitAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.UpdateAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AvailableAdvisorResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.RegistrationOverviewResponse;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.mapper.AdvisorRegistrationMapper;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.registration.repository.StudentRegistrationRepository;
import com.example.tlu_gpms_system.features.registration.service.AdvisorRegistrationService;
import com.example.tlu_gpms_system.features.semester.entity.Deadline;
import com.example.tlu_gpms_system.features.semester.entity.DeadlineType;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.repository.DeadlineRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdvisorRegistrationServiceImpl implements AdvisorRegistrationService {

    private final AdvisorRegistrationRepository registrationRepository;
    private final StudentRegistrationRepository studentRepository;
    private final AuthenticationService authenticationService;
    private final EntityManager entityManager;
    private final AdvisorRegistrationMapper mapper;
    private final DeadlineRepository deadlineRepository;
    private final ThesisTopicService thesisTopicService;
    private final SemesterAdvisorRepository semesterAdvisorRepository;

    // Các trạng thái đang chiếm chỉ tiêu của giảng viên.
    // REJECTED không chiếm chỉ tiêu.
    private static final List<RegistrationStatus> OCCUPYING_STATUSES = List.of(
            RegistrationStatus.TEACHER_APPROVED,
            RegistrationStatus.HOD_APPROVED,
            RegistrationStatus.ASSIGNED_BY_HOD
    );

    // =========================================================
    // 1. LẤY ĐƠN ĐĂNG KÝ HIỆN TẠI CỦA SINH VIÊN
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public AdvisorRegistrationResponse getCurrentRegistration() {

        Student student = getCurrentStudent();
        Semester semester = findOngoingSemester();

        AdvisorRegistration registration =
                findLatestRegistration(student, semester);

        if (registration == null) {
            return null;
        }

        return mapper.toResponse(registration);
    }

    // =========================================================
    // 2. LẤY LỊCH SỬ ĐĂNG KÝ THEO HỌC KỲ
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public List<AdvisorRegistrationResponse> getRegistrationHistory(
            UUID semesterPublicId) {

        Student student = getCurrentStudent();
        Semester semester = findSemester(semesterPublicId);

        return registrationRepository
                .findHistoryForStudentAndSemester(
                        student.getId(),
                        semester.getId()
                )
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    // =========================================================
    // 3. LẤY DANH SÁCH GIẢNG VIÊN CÒN CHỈ TIÊU
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public List<AvailableAdvisorResponse> getAvailableAdvisors(
            UUID semesterPublicId) {

        Semester semester = findOngoingSemester();

        if (semesterPublicId == null
                || !semester.getPublicId().equals(semesterPublicId)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Chỉ được xem danh sách giảng viên của học kỳ hiện tại"
            );
        }

        List<SemesterAdvisor> assignments = entityManager.createQuery(
                        "SELECT sa FROM SemesterAdvisor sa " +
                                "JOIN FETCH sa.teacher t " +
                                "JOIN FETCH t.account a " +
                                "LEFT JOIN FETCH t.academicTitle " +
                                "LEFT JOIN FETCH t.major " +
                                "WHERE sa.semester.id = :semesterId " +
                                "AND sa.status = :active " +
                                "AND a.status = true " +
                                "ORDER BY t.teacherCode",
                        SemesterAdvisor.class
                )
                .setParameter("semesterId", semester.getId())
                .setParameter("active", ActiveStatus.ACTIVE)
                .getResultList();

        List<AvailableAdvisorResponse> result = new ArrayList<>();

        for (SemesterAdvisor sa : assignments) {

            long occupied = registrationRepository.countOccupiedSlots(
                    semester.getId(),
                    sa.getTeacher().getId(),
                    OCCUPYING_STATUSES
            );

            // Nếu maxStudents chưa được cấu hình (null),
            // hiện tại xem như chưa có chỉ tiêu để nhận đăng ký.
            int max = sa.getMaxStudents() == null
                    ? 0
                    : sa.getMaxStudents();

            if (occupied < max) {
                result.add(
                        mapper.toAvailableAdvisorResponse(sa, occupied)
                );
            }
        }

        return result;
    }

    // =========================================================
    // 4. SINH VIÊN TẠO ĐƠN ĐĂNG KÝ GVHD
    // =========================================================

    @Override
    @Transactional
    public AdvisorRegistrationResponse submit(
            SubmitAdvisorRegistrationRequest request) {

        // Bước 1: Lấy sinh viên đang đăng nhập.
        Student student = getCurrentStudent();

        // Bước 2: Kiểm tra tài khoản sinh viên.
        checkStudentCanRegister(student);

        // Bước 3: Lấy học kỳ đang diễn ra.
        Semester semester = findOngoingSemester();

        // Bước 4: Tìm Deadline đăng ký GVHD đang mở.
        Deadline deadline = findOpenAdvisorRegistrationDeadline(semester);

        // Bước 5: Lấy đơn đăng ký mới nhất trong học kỳ.
        AdvisorRegistration latestRegistration =
                findLatestRegistration(student, semester);

        // Bước 6: Chỉ được tạo đơn mới nếu chưa có đơn
        // hoặc đơn gần nhất đã bị từ chối.
        if (latestRegistration != null
                && latestRegistration.getStatus() != RegistrationStatus.REJECTED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Bạn đã có đơn đăng ký GVHD chưa bị từ chối, không thể tạo đơn mới"
            );
        }

        // Bước 7: Tìm giảng viên theo teacherPublicId
        // trong danh sách phân công của học kỳ hiện tại.
        SemesterAdvisor sa = findSemesterAdvisor(
                semester.getId(),
                request.getTeacherPublicId()
        );

        // Bước 8: Kiểm tra giảng viên được phép nhận đăng ký.
        checkAdvisor(sa, semester);

        // Bước 9: Kiểm tra chỉ tiêu giảng viên.
        checkCapacity(sa, null);

        // Bước 10: Chuẩn hóa tên đề tài (không bắt buộc nhập).
        String topicName = normalizeTopicName(request.getTopicName());

        // Bước 11: Tạo đơn đăng ký.
        AdvisorRegistration registration = AdvisorRegistration.builder()
                .student(student)
                .semester(semester)
                .deadline(deadline)
                .lecturer(sa.getTeacher())
                .topicName(topicName)
                .status(RegistrationStatus.PENDING)
                .submittedAt(LocalDateTime.now())
                .build();

        // Bước 12: Lưu đơn.
        return mapper.toResponse(
                registrationRepository.save(registration)
        );
    }

    // =========================================================
    // 5. SINH VIÊN CẬP NHẬT ĐƠN ĐĂNG KÝ GVHD
    // =========================================================

    @Override
    @Transactional
    public AdvisorRegistrationResponse update(
            UpdateAdvisorRegistrationRequest request) {

        // Bước 1: Lấy sinh viên đang đăng nhập.
        Student student = getCurrentStudent();

        // Bước 2: Kiểm tra tài khoản sinh viên.
        checkStudentCanRegister(student);

        // Bước 3: Lấy học kỳ đang diễn ra.
        Semester semester = findOngoingSemester();

        // Bước 4: Đảm bảo request gửi đúng học kỳ hiện tại.
        if (request.getSemesterPublicId() == null
                || !request.getSemesterPublicId().equals(semester.getPublicId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Học kỳ đăng ký không hợp lệ hoặc không còn là học kỳ hiện tại"
            );
        }

        // Bước 5: Lấy đơn đăng ký mới nhất.
        AdvisorRegistration registration =
                findLatestRegistration(student, semester);

        // Bước 6: Kiểm tra sinh viên đã có đơn chưa.
        if (registration == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Bạn chưa có đơn đăng ký GVHD trong học kỳ hiện tại"
            );
        }

        // Bước 7: Chỉ cho phép cập nhật đơn PENDING.
        if (registration.getStatus() != RegistrationStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Chỉ được cập nhật đơn khi trạng thái là Chờ duyệt"
            );
        }

        // Bước 8: Kiểm tra Deadline của đơn.
        checkDeadline(registration);

        // Bước 9: Tìm giảng viên theo teacherPublicId
        // trong danh sách phân công của học kỳ hiện tại.
        SemesterAdvisor sa = findSemesterAdvisor(
                semester.getId(),
                request.getTeacherPublicId()
        );

        // Bước 10: Kiểm tra giảng viên.
        checkAdvisor(sa, semester);

        // Bước 11: Kiểm tra tên đề tài.
        String topicName = normalizeTopicName(request.getTopicName());

        // Bước 12: Kiểm tra chỉ tiêu.
        // Loại trừ đơn đang cập nhật để không tính trùng chính nó.
        checkCapacity(sa, registration.getId());

        // Bước 13: Cập nhật thông tin đơn.
        // Chỉ lưu Teacher vào trường lecturer.
        registration.setLecturer(sa.getTeacher());
        registration.setTopicName(topicName);

        // Bước 14: Lưu đơn.
        return mapper.toResponse(
                registrationRepository.save(registration)
        );
    }

    // =========================================================
    // 6. LẤY SINH VIÊN ĐANG ĐĂNG NHẬP
    // =========================================================

    private Student getCurrentStudent() {

        Account account = authenticationService.getAccountInfo();

        if (account == null || account.getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Không xác định được tài khoản đăng nhập"
            );
        }

        return studentRepository.findByAccountId(account.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Tài khoản hiện tại không thuộc sinh viên"
                ));
    }

    // =========================================================
    // 7. KIỂM TRA ĐIỀU KIỆN ĐĂNG KÝ CỦA SINH VIÊN
    // =========================================================

    private void checkStudentCanRegister(Student student) {

        if (student == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Không tìm thấy thông tin sinh viên"
            );
        }

        if (student.getAccount() == null
                || !Boolean.TRUE.equals(student.getAccount().getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Tài khoản sinh viên đang bị khóa hoặc không hoạt động"
            );
        }
    }

    // =========================================================
    // 8. TÌM HỌC KỲ THEO PUBLIC ID
    // =========================================================

    private Semester findSemester(UUID publicId) {

        try {
            return entityManager.createQuery(
                            "SELECT s FROM Semester s " +
                                    "WHERE s.publicId = :publicId",
                            Semester.class
                    )
                    .setParameter("publicId", publicId)
                    .getSingleResult();

        } catch (NoResultException ex) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Không tìm thấy học kỳ"
            );
        }
    }

    // =========================================================
    // 9. TÌM HỌC KỲ ĐANG DIỄN RA
    // =========================================================

    private Semester findOngoingSemester() {

        List<Semester> semesters = entityManager.createQuery(
                        "SELECT s FROM Semester s " +
                                "WHERE s.status = :status",
                        Semester.class
                )
                .setParameter("status", SemesterStatus.ONGOING)
                .getResultList();

        if (semesters.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Hiện tại không có học kỳ nào đang diễn ra"
            );
        }

        if (semesters.size() > 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Có nhiều hơn một học kỳ đang diễn ra"
            );
        }

        return semesters.get(0);
    }

    // =========================================================
    // 10. TÌM ĐƠN ĐĂNG KÝ MỚI NHẤT
    // =========================================================

    private AdvisorRegistration findLatestRegistration(
            Student student,
            Semester semester) {

        List<AdvisorRegistration> registrations =
                registrationRepository.findHistoryForStudentAndSemester(
                        student.getId(),
                        semester.getId()
                );

        if (registrations.isEmpty()) {
            return null;
        }

        // Repository cần sắp xếp đơn mới nhất lên đầu.
        return registrations.get(0);
    }

    // =========================================================
    // 11. TÌM GIẢNG VIÊN ĐƯỢC PHÂN CÔNG TRONG HỌC KỲ
    // =========================================================

    private SemesterAdvisor findSemesterAdvisor(
            Long semesterId,
            UUID teacherPublicId) {

        if (teacherPublicId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Chưa chọn giảng viên hướng dẫn"
            );
        }

        return semesterAdvisorRepository
                .findBySemesterIdAndTeacherPublicId(
                        semesterId,
                        teacherPublicId
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Giảng viên chưa được phân công hướng dẫn trong học kỳ này"
                ));
    }

    // =========================================================
    // 12. KIỂM TRA GIẢNG VIÊN
    // =========================================================

    private void checkAdvisor(
            SemesterAdvisor sa,
            Semester semester) {

        // Kiểm tra giảng viên thuộc học kỳ hiện tại.
        if (sa.getSemester() == null
                || !sa.getSemester().getId().equals(semester.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Giảng viên không thuộc danh sách GVHD của học kỳ hiện tại"
            );
        }

        // Kiểm tra trạng thái phân công.
        if (sa.getStatus() != ActiveStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Giảng viên hiện không được phép nhận đăng ký trong học kỳ này"
            );
        }

        // Kiểm tra giảng viên và tài khoản giảng viên.
        if (sa.getTeacher() == null
                || sa.getTeacher().getAccount() == null
                || !Boolean.TRUE.equals(
                sa.getTeacher().getAccount().getStatus()
        )) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tài khoản giảng viên không hoạt động"
            );
        }
    }

    // =========================================================
    // 13. TÌM DEADLINE ĐĂNG KÝ GVHD ĐANG MỞ
    // =========================================================

    private Deadline findOpenAdvisorRegistrationDeadline(
            Semester semester) {

        List<Deadline> deadlines = entityManager.createQuery(
                        "SELECT d FROM Deadline d " +
                                "WHERE d.semester.id = :semesterId " +
                                "AND d.type = :type " +
                                "AND d.isActive = true",
                        Deadline.class
                )
                .setParameter("semesterId", semester.getId())
                .setParameter("type", DeadlineType.ADVISOR_REGISTRATION)
                .getResultList();

        if (deadlines.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Chưa cấu hình thời hạn đăng ký GVHD cho học kỳ này"
            );
        }

        List<Deadline> openDeadlines = deadlines.stream()
                .filter(Deadline::isOpen)
                .toList();

        if (openDeadlines.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Đợt đăng ký GVHD chưa mở hoặc đã hết hạn"
            );
        }

        if (openDeadlines.size() > 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Có nhiều Deadline đăng ký GVHD đang mở trong học kỳ này"
            );
        }

        return openDeadlines.get(0);
    }

    // =========================================================
    // 14. KIỂM TRA DEADLINE CỦA ĐƠN KHI CẬP NHẬT
    // =========================================================

    private void checkDeadline(AdvisorRegistration registration) {

        if (registration.getDeadline() == null
                || registration.getDeadline().getType()
                != DeadlineType.ADVISOR_REGISTRATION
                || !registration.getDeadline().isOpen()) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Đợt đăng ký GVHD chưa mở hoặc đã hết hạn"
            );
        }
    }

    // =========================================================
    // 15. KIỂM TRA CHỈ TIÊU GIẢNG VIÊN
    // =========================================================

    private void checkCapacity(
            SemesterAdvisor sa,
            Long currentRegistrationId) {

        long occupied;

        if (currentRegistrationId == null) {

            // Tạo đơn mới: đếm tất cả đơn đang chiếm chỉ tiêu.
            occupied = registrationRepository.countOccupiedSlots(
                    sa.getSemester().getId(),
                    sa.getTeacher().getId(),
                    OCCUPYING_STATUSES
            );

        } else {

            // Cập nhật đơn: loại trừ chính đơn đang cập nhật.
            occupied = registrationRepository
                    .countOccupiedSlotsExcludingRegistration(
                            sa.getSemester().getId(),
                            sa.getTeacher().getId(),
                            OCCUPYING_STATUSES,
                            currentRegistrationId
                    );
        }

        int max = sa.getMaxStudents() == null
                ? 0
                : sa.getMaxStudents();

        if (occupied >= max) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này"
            );
        }
    }


    // =========================================================
    // 16. LẤY TỔNG QUAN ĐĂNG KÝ GVHD
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public RegistrationOverviewResponse getRegistrationOverview(
            UUID semesterPublicId) {

        // Bước 1: Lấy sinh viên đang đăng nhập.
        Student student = getCurrentStudent();

        // Bước 2: Tìm học kỳ được chọn.
        Semester semester = findSemester(semesterPublicId);

        // Bước 3: Lấy đề tài chính thức của sinh viên trong học kỳ.
        Optional<ThesisTopic> topicOptional =
                thesisTopicService.getTopicByStudentIdAndSemesterId(
                        student.getId(),
                        semester.getId()
                );

        String mentorName = null;
        String topicName = null;

        if (topicOptional.isPresent()) {
            ThesisTopic thesisTopic = topicOptional.get();

            // GVHD chính thức lấy từ ThesisTopic.lecturer.
            if (thesisTopic.getLecturer() != null
                    && thesisTopic.getLecturer().getAccount() != null) {

                Account account = thesisTopic.getLecturer().getAccount();

                String firstName = account.getFirstName() == null
                        ? ""
                        : account.getFirstName();

                String lastName = account.getLastName() == null
                        ? ""
                        : account.getLastName();

                mentorName = (lastName + " " + firstName).trim();
            }

            // Tên đề tài chính thức lấy từ ThesisTopic.name.
            topicName = thesisTopic.getName();
        }

        // Bước 4: Lấy deadline đăng ký GVHD của học kỳ.
        List<Deadline> deadlines =
                deadlineRepository.findBySemesterIdAndType(
                        semester.getId(),
                        DeadlineType.ADVISOR_REGISTRATION
                );

        // Bước 5: Chọn deadline phù hợp.
        LocalDateTime now = LocalDateTime.now();

        List<Deadline> openDeadlines = deadlines.stream()
                .filter(deadline -> deadline.isOpen(now))
                .toList();

        if (openDeadlines.size() > 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Có nhiều Deadline đăng ký GVHD đang mở trong học kỳ này"
            );
        }

        Deadline selectedDeadline;

        if (openDeadlines.size() == 1) {
            selectedDeadline = openDeadlines.get(0);
        } else if (!deadlines.isEmpty()) {
            selectedDeadline = deadlines.get(0);
        } else {
            selectedDeadline = null;
        }

        // Bước 6: Không có deadline được cấu hình.
        if (selectedDeadline == null) {
            return new RegistrationOverviewResponse(
                    semester.getPublicId(),
                    mentorName,
                    topicName,
                    null,
                    null,
                    null,
                    null,
                    "NOT_CONFIGURED"
            );
        }

        // Bước 7: Xác định trạng thái deadline.
        String deadlineStatus;

        if (!Boolean.TRUE.equals(selectedDeadline.getIsActive())) {
            deadlineStatus = "INACTIVE";

        } else if (selectedDeadline.getStartDate() != null
                && now.isBefore(selectedDeadline.getStartDate())) {

            deadlineStatus = "NOT_STARTED";

        } else if (selectedDeadline.getEndDate() != null
                && now.isAfter(selectedDeadline.getEndDate())) {

            deadlineStatus = "CLOSED";

        } else {
            deadlineStatus = "OPEN";
        }

        // Bước 8: Trả kết quả.
        return new RegistrationOverviewResponse(
                semester.getPublicId(),
                mentorName,
                topicName,
                selectedDeadline.getName(),
                selectedDeadline.getStartDate(),
                selectedDeadline.getEndDate(),
                selectedDeadline.getIsActive(),
                deadlineStatus
        );
    }

    /**
     * Chuẩn hóa tên đề tài đăng ký.
     * - Nếu null, chuỗi rỗng hoặc chỉ chứa khoảng trắng: trả về null.
     * - Nếu có nội dung: loại bỏ khoảng trắng thừa ở đầu và cuối.
     * - Nếu dài hơn 500 ký tự: trả về lỗi 400.
     */
    private String normalizeTopicName(String topicName) {
        // Không bắt buộc sinh viên phải nhập tên đề tài
        if (topicName == null || topicName.isBlank()) {
            return null;
        }
        // Loại bỏ khoảng trắng ở đầu và cuối
        String normalizedTopicName = topicName.trim();
        // Kiểm tra độ dài tối đa
        if (normalizedTopicName.length() > 500) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tên đề tài không được vượt quá 500 ký tự"
            );
        }
        return normalizedTopicName;
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveRegistrationsByLecturer(Long semesterId, Long lecturerId) {
        if (semesterId == null || lecturerId == null) {
            return 0;
        }
        List<com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus> activeStatuses = List.of(
                com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.PENDING,
                com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.TEACHER_APPROVED,
                com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.HOD_APPROVED,
                com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.ASSIGNED_BY_HOD
        );
        return registrationRepository.countAssignedByLecturer(semesterId, lecturerId, activeStatuses);
    }
}