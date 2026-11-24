package com.example.tlu_gpms_system.features.registration.controller;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình Phân công GVHD của Trưởng bộ môn (/department/supervisors).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/registration/PhanCongGVHD.lecturer.spec.ts.
 * Các case mà bộ Playwright kiểm tra ở giao diện (lọc, tìm kiếm, chặn trước khi gọi API, hủy thao tác)
 * ở đây kiểm tra API / dữ liệu tương ứng.
 * Chạy trên DB local thật với dữ liệu phân công đang có của học kỳ hiện tại; mỗi test nằm trong 1 transaction
 * và tự rollback. Các case ghi dựa trên trạng thái: mốc "Hạn TBM chốt & gửi danh sách GVHD dự kiến"
 * chưa được thiết lập và danh sách phân công chưa khóa.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Phân công GVHD (Trưởng bộ môn)",
        sheet = "PhanCongGVHD",
        requirement = "Trưởng bộ môn xem danh sách GVHD của kỳ, sửa hạn mức, loại bỏ GVHD, đổi GVHD 1, gán GVHD 2 và chốt danh sách phân công",
        description = "Màn hình Phân công GVHD (/department/supervisors)",
        precondition = "Có tài khoản Trưởng bộ môn ngành Kỹ thuật phần mềm và Sinh viên đang hoạt động; học kỳ hiện tại đã có danh sách GVHD và sinh viên đã được phân công GVHD")
class PhanCongGVHDIntegrationTest {

    private static final String FN_OVERVIEW = "Xem danh sách GVHD của học kỳ";
    private static final String FN_QUOTA = "Sửa hạn mức GVHD";
    private static final String FN_REMOVE = "Loại bỏ GVHD khỏi học kỳ";
    private static final String FN_WORKSPACE = "Xem màn phân công GVHD";
    private static final String FN_CHANGE = "Đổi GVHD 1";
    private static final String FN_CO = "Gán GVHD 2";
    private static final String FN_LOCK = "Chốt danh sách GVHD";

    private static final String KTPM = "Kỹ thuật phần mềm";
    private static final String DEADLINE_MSG = "Thời hạn 'Hạn TBM chốt & gửi danh sách GVHD dự kiến' chưa được thiết lập cho học kỳ này";
    private static final String PRE_TBM = "Trưởng bộ môn ngành Kỹ thuật phần mềm đã đăng nhập; học kỳ hiện tại đã có danh sách GVHD và sinh viên đã được phân công GVHD";
    private static final String PRE_DEADLINE = PRE_TBM + "; thời hạn đăng ký GVHD của sinh viên đã kết thúc; mốc \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\" chưa được thiết lập; danh sách phân công chưa khóa";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie hom;
    private String semesterPublicId;
    private Long semesterId;

    @BeforeEach
    void setUp() throws Exception {
        hom = cookieOf(firstLong("SELECT m.head_account_id FROM major m JOIN account a ON a.id = m.head_account_id "
                + "WHERE m.name = 'Kỹ thuật phần mềm' AND a.status = 1"));
        JsonNode cur = expect(mockMvc.perform(get("/semester/current").cookie(hom)).andReturn(), 200, 1000).path("data");
        semesterPublicId = cur.has("publicId") ? cur.path("publicId").asText() : cur.path("id").asText();
        semesterId = firstLong("SELECT id FROM semester WHERE name = '" + cur.path("name").asText().replace("'", "''") + "'");
    }

    // ================================================================ Danh sách GVHD của kỳ

    @Test
    @IntegrationTestCase(id = "ITC139", function = FN_OVERVIEW,
            description = "Kiểm tra lấy danh sách GVHD của học kỳ hiện tại",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /semesters/{mã học kỳ hiện tại}/advisors.",
            expected = "1. HTTP 200, code = 1000, message \"Lấy danh sách giáo viên hướng dẫn trong kỳ thành công\".\n"
                    + "2. Danh sách có đủ GVHD ngành Kỹ thuật phần mềm của học kỳ; hạn mức (số SV tối đa) của mỗi giảng viên đúng với dữ liệu đang lưu.",
            precondition = PRE_TBM)
    void ITC139_listSemesterAdvisors() throws Exception {
        JsonNode res = expect(mockMvc.perform(get("/semesters/" + semesterPublicId + "/advisors").cookie(hom)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy danh sách giáo viên hướng dẫn trong kỳ thành công");
        long ktpmInDb = count("SELECT COUNT(*) FROM semester_advisor sa JOIN teacher t ON t.id = sa.teacher_id "
                + "JOIN major m ON m.id = t.major_id WHERE sa.semester_id = ? AND m.name = ?", semesterId, KTPM);
        long ktpmInApi = 0;
        for (JsonNode a : res.path("data")) {
            if (KTPM.equals(a.path("majorName").asText())) ktpmInApi++;
            Integer max = jdbcTemplate.queryForObject("SELECT max_students FROM semester_advisor WHERE semester_id = ? AND teacher_id = ?",
                    Integer.class, semesterId, a.path("teacherId").asLong());
            assertThat(a.path("maxStudents").asInt()).isEqualTo(max);
        }
        assertThat(ktpmInApi).isEqualTo(ktpmInDb).isPositive();
    }

    @Test
    @IntegrationTestCase(id = "ITC140", function = FN_OVERVIEW,
            description = "Kiểm tra tìm kiếm GVHD với từ khóa không khớp giảng viên nào",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /semesters/{mã học kỳ}/advisors với keyword = \"KHONGTONTAI9999\".",
            expected = "1. HTTP 200, code = 1000.\n2. Danh sách GVHD trả về rỗng.",
            precondition = PRE_TBM)
    void ITC140_searchNoMatch() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/semesters/" + semesterPublicId + "/advisors")
                .param("keyword", "KHONGTONTAI9999").cookie(hom)).andReturn(), 200, 1000).path("data");
        assertThat(data).isEmpty();
    }

    @Test
    @IntegrationTestCase(id = "ITC141", function = FN_OVERVIEW,
            description = "Kiểm tra số sinh viên đang nhận của GVHD \"Chưa phân công\" bằng 0",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /semesters/{mã học kỳ}/advisors, lấy các GVHD ngành Kỹ thuật phần mềm có số sinh viên đang nhận = 0.",
            expected = "1. HTTP 200, code = 1000; có ít nhất 1 GVHD ngành Kỹ thuật phần mềm đang nhận 0 sinh viên.\n"
                    + "2. Dữ liệu: các giảng viên này không là GVHD 1 hay GVHD 2 của đề tài nào trong học kỳ.",
            precondition = PRE_TBM + "; có ít nhất 1 GVHD ngành Kỹ thuật phần mềm chưa nhận sinh viên nào")
    void ITC141_unassignedAdvisorsHaveNoTopic() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/semesters/" + semesterPublicId + "/advisors").cookie(hom)).andReturn(), 200, 1000).path("data");
        int idle = 0;
        for (JsonNode a : data) {
            if (!KTPM.equals(a.path("majorName").asText()) || a.path("currentStudents").asInt() != 0) continue;
            idle++;
            assertThat(count("SELECT COUNT(*) FROM thesis_topic WHERE semester_id = ? AND (lecturer_id = ? OR co_lecturer_id = ?)",
                    semesterId, a.path("teacherId").asLong(), a.path("teacherId").asLong())).isZero();
        }
        assertThat(idle).isPositive();
    }

    // ================================================================ Hạn mức

    @Test
    @IntegrationTestCase(id = "ITC142", function = FN_QUOTA,
            description = "Kiểm tra không cho giảm hạn mức xuống dưới số sinh viên giảng viên đang hướng dẫn",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /semesters/{mã học kỳ}/advisors/{mã giảng viên}/quota với hạn mức 1 cho một GVHD đang hướng dẫn từ 2 sinh viên trở lên.",
            expected = "1. HTTP 400, code = 4000, message \"Không thể giảm hạn mức xuống 1 vì giảng viên <tên giảng viên> hiện đang hướng dẫn <số SV> sinh viên\".\n"
                    + "2. Dữ liệu: hạn mức của giảng viên trong học kỳ không đổi.",
            precondition = PRE_TBM + "; có GVHD ngành Kỹ thuật phần mềm đang hướng dẫn từ 2 sinh viên trở lên")
    void ITC142_reduceQuotaBelowAssigned() throws Exception {
        Long teacherId = firstLong("SELECT t.lecturer_id FROM thesis_topic t JOIN teacher te ON te.id = t.lecturer_id "
                + "JOIN major m ON m.id = te.major_id WHERE t.semester_id = " + semesterId + " AND m.name = '" + KTPM + "' "
                + "GROUP BY t.lecturer_id HAVING COUNT(*) >= 2 ORDER BY t.lecturer_id LIMIT 1");
        Integer before = maxStudents(teacherId);
        JsonNode res = expect(mockMvc.perform(put("/semesters/" + semesterPublicId + "/advisors/" + teacherId + "/quota").cookie(hom)
                .contentType(MediaType.APPLICATION_JSON).content("{\"maxStudents\":1}")).andReturn(), 400, 4000);
        assertThat(res.path("message").asText())
                .matches("Không thể giảm hạn mức xuống 1 vì giảng viên .+ hiện đang hướng dẫn \\d+ sinh viên");
        assertThat(maxStudents(teacherId)).isEqualTo(before);
    }

    // ================================================================ Loại bỏ GVHD

    @Test
    @IntegrationTestCase(id = "ITC143", function = FN_REMOVE,
            description = "Kiểm tra không cho loại bỏ GVHD đang có sinh viên hướng dẫn",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi DELETE /semesters/{mã học kỳ}/advisors/{mã giảng viên} với một GVHD đang hướng dẫn sinh viên.",
            expected = "1. HTTP 400, code = 4007, message \"Không thể loại bỏ giảng viên <tên giảng viên> khỏi học kỳ vì đã có sinh viên được phân công hướng dẫn\".\n"
                    + "2. Dữ liệu: giảng viên vẫn thuộc danh sách GVHD của học kỳ.",
            precondition = PRE_TBM + "; có GVHD ngành Kỹ thuật phần mềm đang hướng dẫn sinh viên")
    void ITC143_removeAdvisorWithStudents() throws Exception {
        Long teacherId = firstLong("SELECT t.lecturer_id FROM thesis_topic t WHERE t.semester_id = " + semesterId
                + " AND t.lecturer_id IS NOT NULL ORDER BY t.lecturer_id LIMIT 1");
        JsonNode res = expect(mockMvc.perform(delete("/semesters/" + semesterPublicId + "/advisors/" + teacherId).cookie(hom)).andReturn(), 400, 4007);
        assertThat(res.path("message").asText())
                .matches("Không thể loại bỏ giảng viên .+ khỏi học kỳ vì đã có sinh viên được phân công hướng dẫn");
        assertThat(count("SELECT COUNT(*) FROM semester_advisor WHERE semester_id = ? AND teacher_id = ?", semesterId, teacherId)).isEqualTo(1);
    }

    @Test
    @IntegrationTestCase(id = "ITC144", function = FN_REMOVE,
            description = "Kiểm tra GVHD chưa nhận sinh viên vẫn còn trong danh sách khi không thực hiện loại bỏ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /semesters/{mã học kỳ}/advisors (không gọi API loại bỏ).",
            expected = "1. HTTP 200, code = 1000; GVHD chưa nhận sinh viên có số sinh viên đang nhận = 0 và không còn đơn chờ duyệt (đủ điều kiện loại bỏ).\n"
                    + "2. Dữ liệu: giảng viên vẫn thuộc danh sách GVHD của học kỳ.",
            precondition = PRE_TBM + "; có ít nhất 1 GVHD ngành Kỹ thuật phần mềm chưa nhận sinh viên nào")
    void ITC144_idleAdvisorStaysWhenNotRemoved() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/semesters/" + semesterPublicId + "/advisors").cookie(hom)).andReturn(), 200, 1000).path("data");
        JsonNode idle = null;
        for (JsonNode a : data) {
            if (KTPM.equals(a.path("majorName").asText()) && a.path("currentStudents").asInt() == 0
                    && a.path("pendingRegistrations").asInt() == 0) {
                idle = a;
                break;
            }
        }
        assertThat(idle).as("Cần GVHD bộ môn chưa nhận sinh viên").isNotNull();
        assertThat(count("SELECT COUNT(*) FROM semester_advisor WHERE semester_id = ? AND teacher_id = ?",
                semesterId, idle.path("teacherId").asLong())).isEqualTo(1);
    }

    // ================================================================ Màn phân công

    @Test
    @IntegrationTestCase(id = "ITC145", function = FN_WORKSPACE,
            description = "Kiểm tra lấy dữ liệu màn phân công GVHD với số lượng theo từng nhóm sinh viên",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /semesters/{mã học kỳ}/advisor-assignments.",
            expected = "1. HTTP 200, code = 1000, message \"Lấy dữ liệu phân công GVHD thành công\".\n"
                    + "2. Số lượng \"Đã nhận giảng viên\", \"Chưa nhận giảng viên\", \"Đã phân công\" khớp với số sinh viên theo từng trạng thái trong danh sách trả về.\n"
                    + "3. Mỗi sinh viên đã phân công có GVHD 1.",
            precondition = PRE_TBM)
    void ITC145_workspaceCounts() throws Exception {
        JsonNode res = expect(mockMvc.perform(get("/semesters/" + semesterPublicId + "/advisor-assignments").cookie(hom)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy dữ liệu phân công GVHD thành công");
        JsonNode data = res.path("data");
        int received = 0, unassigned = 0, approved = 0;
        for (JsonNode s : data.path("students")) {
            switch (s.path("status").asText()) {
                case "RECEIVED" -> received++;
                case "UNASSIGNED" -> unassigned++;
                case "APPROVED" -> {
                    approved++;
                    assertThat(s.path("supervisor").isObject()).as("SV %s phải có GVHD 1", s.path("studentCode").asText()).isTrue();
                }
                default -> { }
            }
        }
        assertThat(data.path("counts").path("received").asInt()).isEqualTo(received);
        assertThat(data.path("counts").path("unassigned").asInt()).isEqualTo(unassigned);
        assertThat(data.path("counts").path("approved").asInt()).isEqualTo(approved).isPositive();
    }

    @Test
    @IntegrationTestCase(id = "ITC146", function = FN_WORKSPACE,
            description = "Kiểm tra thông tin một sinh viên đã phân công trong dữ liệu màn phân công",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /semesters/{mã học kỳ}/advisor-assignments, tìm sinh viên theo MSSV.",
            expected = "1. HTTP 200, code = 1000; có đúng 1 sinh viên với MSSV đã tìm.\n2. GVHD 1 của sinh viên trùng với giảng viên hướng dẫn đang lưu trong đề tài.",
            precondition = PRE_TBM)
    void ITC146_findStudentByCode() throws Exception {
        Map<String, Object> topic = jdbcTemplate.queryForMap("SELECT s.student_code, te.public_id AS tp FROM thesis_topic t "
                + "JOIN student s ON s.id = t.student_id JOIN teacher te ON te.id = t.lecturer_id "
                + "WHERE t.semester_id = ? ORDER BY t.id LIMIT 1", semesterId);
        String code = (String) topic.get("student_code");
        JsonNode students = expect(mockMvc.perform(get("/semesters/" + semesterPublicId + "/advisor-assignments").cookie(hom)).andReturn(), 200, 1000)
                .path("data").path("students");
        int found = 0;
        for (JsonNode s : students) {
            if (!code.equals(s.path("studentCode").asText())) continue;
            found++;
            String teacherPublicId = s.path("supervisor").path("teacherPublicId").asText();
            assertThat(count("SELECT COUNT(*) FROM thesis_topic t JOIN student st ON st.id = t.student_id JOIN teacher te ON te.id = t.lecturer_id "
                    + "WHERE st.student_code = ? AND t.semester_id = ? AND te.public_id = UUID_TO_BIN(?)", code, semesterId, teacherPublicId)).isEqualTo(1);
        }
        assertThat(found).isEqualTo(1);
    }

    // ================================================================ Đổi GVHD 1

    @Test
    @IntegrationTestCase(id = "ITC301", function = FN_CHANGE,
            description = "Kiểm tra đổi GVHD 1 khi mốc \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\" chưa được thiết lập",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /semesters/{mã học kỳ}/advisor-assignments/students/{mã sinh viên}/supervisor với một giảng viên khác GVHD 1 hiện tại.",
            expected = "1. HTTP 400, code = 3064, message \"" + DEADLINE_MSG + "\".\n"
                    + "2. Dữ liệu: GVHD 1 và số đơn đăng ký GVHD của sinh viên không đổi.",
            precondition = PRE_DEADLINE)
    void ITC301_changeSupervisor_deadlineNotConfigured() throws Exception {
        Pick p = pickStudentAndOtherLecturer();
        long regsBefore = regCount(p.studentCode);
        JsonNode res = expect(mockMvc.perform(put("/semesters/" + semesterPublicId + "/advisor-assignments/students/" + p.studentPublicId + "/supervisor")
                .cookie(hom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"newTeacherPublicId\":\"" + p.otherTeacherPublicId + "\"}")).andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(DEADLINE_MSG);
        assertThat(lecturerOf(p.studentCode)).isEqualTo(p.currentTeacherId);
        assertThat(regCount(p.studentCode)).isEqualTo(regsBefore);
    }

    @Test
    @IntegrationTestCase(id = "ITC302", function = FN_CHANGE,
            description = "Kiểm tra đổi GVHD 1 sang chính giảng viên đang hướng dẫn sinh viên",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /semesters/{mã học kỳ}/advisor-assignments/students/{mã sinh viên}/supervisor với đúng giảng viên đang là GVHD 1.",
            expected = "1. HTTP 400, code = 3064, message \"" + DEADLINE_MSG + "\" (kiểm tra thời hạn trước khi so sánh giảng viên).\n"
                    + "2. Dữ liệu: GVHD 1 và số đơn đăng ký GVHD của sinh viên không đổi.",
            precondition = PRE_DEADLINE)
    void ITC302_changeSupervisor_sameLecturer() throws Exception {
        Pick p = pickStudentAndOtherLecturer();
        long regsBefore = regCount(p.studentCode);
        JsonNode res = expect(mockMvc.perform(put("/semesters/" + semesterPublicId + "/advisor-assignments/students/" + p.studentPublicId + "/supervisor")
                .cookie(hom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"newTeacherPublicId\":\"" + p.currentTeacherPublicId + "\"}")).andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(DEADLINE_MSG);
        assertThat(lecturerOf(p.studentCode)).isEqualTo(p.currentTeacherId);
        assertThat(regCount(p.studentCode)).isEqualTo(regsBefore);
    }

    // ================================================================ GVHD 2

    @Test
    @IntegrationTestCase(id = "ITC303", function = FN_CO,
            description = "Kiểm tra gán GVHD 2 khi mốc \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\" chưa được thiết lập",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /semesters/{mã học kỳ}/advisor-assignments/students/{mã sinh viên}/co-supervisor với một giảng viên khác GVHD 1.",
            expected = "1. HTTP 400, code = 3064, message \"" + DEADLINE_MSG + "\".\n2. Dữ liệu: sinh viên vẫn chưa có GVHD 2.",
            precondition = PRE_DEADLINE)
    void ITC303_assignCoSupervisor_deadlineNotConfigured() throws Exception {
        Pick p = pickStudentAndOtherLecturer();
        JsonNode res = expect(mockMvc.perform(put("/semesters/" + semesterPublicId + "/advisor-assignments/students/" + p.studentPublicId + "/co-supervisor")
                .cookie(hom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"coTeacherPublicId\":\"" + p.otherTeacherPublicId + "\"}")).andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(DEADLINE_MSG);
        assertThat(coLecturerOf(p.studentCode)).isNull();
    }

    @Test
    @IntegrationTestCase(id = "ITC304", function = FN_CO,
            description = "Kiểm tra gán GVHD 2 trùng với GVHD 1 của sinh viên",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /semesters/{mã học kỳ}/advisor-assignments/students/{mã sinh viên}/co-supervisor với đúng giảng viên đang là GVHD 1.",
            expected = "1. HTTP 400, code = 3064, message \"" + DEADLINE_MSG + "\" (kiểm tra thời hạn trước khi so sánh giảng viên).\n"
                    + "2. Dữ liệu: sinh viên vẫn chưa có GVHD 2.",
            precondition = PRE_DEADLINE)
    void ITC304_assignCoSupervisor_sameAsMain() throws Exception {
        Pick p = pickStudentAndOtherLecturer();
        JsonNode res = expect(mockMvc.perform(put("/semesters/" + semesterPublicId + "/advisor-assignments/students/" + p.studentPublicId + "/co-supervisor")
                .cookie(hom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"coTeacherPublicId\":\"" + p.currentTeacherPublicId + "\"}")).andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(DEADLINE_MSG);
        assertThat(coLecturerOf(p.studentCode)).isNull();
    }

    // ================================================================ Chốt danh sách

    @Test
    @IntegrationTestCase(id = "ITC305", function = FN_LOCK,
            description = "Kiểm tra chốt danh sách GVHD khi mốc \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\" chưa được thiết lập",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi POST /api/advisors/finalize với học kỳ hiện tại.",
            expected = "1. HTTP 400, code = 3064, message \"" + DEADLINE_MSG + "\".\n2. Dữ liệu: danh sách phân công GVHD của học kỳ vẫn chưa khóa.",
            precondition = PRE_DEADLINE + "; 100% sinh viên đã có GVHD, không còn đơn chờ duyệt")
    void ITC305_finalize_deadlineNotConfigured() throws Exception {
        JsonNode res = expect(mockMvc.perform(post("/api/advisors/finalize").cookie(hom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"semesterId\":\"" + semesterPublicId + "\"}")).andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(DEADLINE_MSG);
        assertThat(locked()).isZero();
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-064", scenario = "Sinh viên gọi API phân công GVHD",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập", technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản Sinh viên",
            when = "POST /semesters/{mã học kỳ}/advisor-assignments/assign (gán 1 sinh viên cho 1 giảng viên)",
            then = "HTTP 403, code = 2001; số đơn đăng ký GVHD của sinh viên không đổi")
    void TC_SEC_064_student_assignAdvisor() throws Exception {
        Cookie student = cookieOf(firstLong("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        Pick p = pickStudentAndOtherLecturer();
        long regsBefore = regCount(p.studentCode);
        expect(mockMvc.perform(post("/semesters/" + semesterPublicId + "/advisor-assignments/assign").cookie(student)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studentPublicIds\":[\"" + p.studentPublicId + "\"],\"teacherPublicId\":\"" + p.otherTeacherPublicId + "\"}"))
                .andReturn(), 403, 2001);
        assertThat(regCount(p.studentCode)).isEqualTo(regsBefore);
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-101", scenario = "Chưa đăng nhập gọi API khóa danh sách phân công GVHD",
            roleSession = "Chưa đăng nhập (không có cookie phiên)", technique = Technique.EP,
            given = "Không gửi cookie đăng nhập; danh sách phân công GVHD của học kỳ chưa khóa",
            when = "PUT /semesters/{mã học kỳ}/advisor-assignments/lock-status (khóa)",
            then = "HTTP 401, code = 2000; danh sách phân công vẫn chưa khóa")
    void TC_SEC_101_anonymous_lockAssignment() throws Exception {
        expect(mockMvc.perform(put("/semesters/" + semesterPublicId + "/advisor-assignments/lock-status")
                .contentType(MediaType.APPLICATION_JSON).content("{\"isLocked\":true}")).andReturn(), 401, 2000);
        assertThat(locked()).isZero();
    }

    // ================================================================ helpers

    private record Pick(String studentCode, String studentPublicId, Long currentTeacherId, String currentTeacherPublicId, String otherTeacherPublicId) { }

    /** Sinh viên đã có GVHD 1 thuộc bộ môn, chưa có GVHD 2; giảng viên khác cùng bộ môn đang trong danh sách GVHD của kỳ */
    private Pick pickStudentAndOtherLecturer() {
        Map<String, Object> s = jdbcTemplate.queryForMap("SELECT st.student_code, BIN_TO_UUID(st.public_id) AS sp, t.lecturer_id, "
                + "BIN_TO_UUID(te.public_id) AS tp FROM thesis_topic t JOIN student st ON st.id = t.student_id "
                + "JOIN teacher te ON te.id = t.lecturer_id JOIN major m ON m.id = te.major_id "
                + "WHERE t.semester_id = ? AND t.co_lecturer_id IS NULL AND m.name = ? ORDER BY t.id LIMIT 1", semesterId, KTPM);
        String other = jdbcTemplate.queryForObject("SELECT BIN_TO_UUID(te.public_id) FROM semester_advisor sa JOIN teacher te ON te.id = sa.teacher_id "
                + "JOIN major m ON m.id = te.major_id WHERE sa.semester_id = ? AND m.name = ? AND te.id <> ? ORDER BY te.id LIMIT 1",
                String.class, semesterId, KTPM, ((Number) s.get("lecturer_id")).longValue());
        return new Pick((String) s.get("student_code"), (String) s.get("sp"), ((Number) s.get("lecturer_id")).longValue(),
                (String) s.get("tp"), other);
    }

    private Long lecturerOf(String studentCode) {
        flush();
        return jdbcTemplate.queryForObject("SELECT t.lecturer_id FROM thesis_topic t JOIN student s ON s.id = t.student_id "
                + "WHERE s.student_code = ? AND t.semester_id = ?", Long.class, studentCode, semesterId);
    }

    private Long coLecturerOf(String studentCode) {
        flush();
        return jdbcTemplate.queryForObject("SELECT t.co_lecturer_id FROM thesis_topic t JOIN student s ON s.id = t.student_id "
                + "WHERE s.student_code = ? AND t.semester_id = ?", Long.class, studentCode, semesterId);
    }

    private long regCount(String studentCode) {
        return count("SELECT COUNT(*) FROM advisor_registration r JOIN student s ON s.id = r.student_id "
                + "WHERE s.student_code = ? AND r.semester_id = ?", studentCode, semesterId);
    }

    private Integer maxStudents(Long teacherId) {
        flush();
        return jdbcTemplate.queryForObject("SELECT max_students FROM semester_advisor WHERE semester_id = ? AND teacher_id = ?",
                Integer.class, semesterId, teacherId);
    }

    private long locked() {
        return count("SELECT CAST(is_advisor_assignment_locked AS UNSIGNED) FROM semester WHERE id = ?", semesterId);
    }

    private void flush() {
        entityManager.flush();
    }

    private long count(String sql, Object... args) {
        flush();
        Long n = jdbcTemplate.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private Long firstLong(String sql) {
        List<Long> ids = jdbcTemplate.queryForList(sql, Long.class);
        assertThat(ids).as("Không tìm thấy dữ liệu phù hợp cho test: %s", sql).isNotEmpty();
        return ids.get(0);
    }

    private Cookie cookieOf(Long accountId) {
        Account account = accountRepository.findByIdAndStatus(accountId).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    private JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode expect(MvcResult result, int httpStatus, int code) throws Exception {
        JsonNode json = body(result);
        assertThat(result.getResponse().getStatus()).as("HTTP status, body = %s", json).isEqualTo(httpStatus);
        assertThat(json.path("code").asInt()).as("code, body = %s", json).isEqualTo(code);
        return json;
    }
}
