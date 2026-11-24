package com.example.tlu_gpms_system.features.outline.controller;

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
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Integration test (MockMvc) màn hình Phân công GV nhận xét của Trưởng bộ môn (/department/reviewers).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/outline/PhanCongGVNX.lecturer.spec.ts.
 * Các case mà bộ Playwright kiểm tra ở giao diện (tìm kiếm, giao diện chặn trước khi gọi API)
 * ở đây kiểm tra API / dữ liệu tương ứng.
 * Chạy trên DB local thật với dữ liệu phân công đang có của học kỳ hiện tại; mỗi test nằm trong 1 transaction và tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Phân công GV nhận xét (Trưởng bộ môn)",
        sheet = "PhanCongGVNX",
        requirement = "Trưởng bộ môn xem danh sách sinh viên, giảng viên nhận xét và phân công GV nhận xét cho đề tài (GV nhận xét khác GVHD)",
        description = "Màn hình Phân công GV nhận xét (/department/reviewers)",
        precondition = "Có tài khoản Trưởng bộ môn ngành Kỹ thuật phần mềm và Sinh viên đang hoạt động; học kỳ hiện tại có sinh viên đã được phân công GVHD và GV nhận xét")
class PhanCongGVNXIntegrationTest {

    private static final String FN_VIEW = "Xem danh sách phân công GVNX";
    private static final String FN_MANUAL = "Phân công GVNX thủ công";
    private static final String BASE = "/api/v1/assignments/commenting-lecturers";
    private static final Set<String> ELIGIBLE_STAGES = Set.of("STAGE_2_TOPIC_CONFIRMED", "STAGE_3_OUTLINE_APPROVED",
            "STAGE_4_REPORT_APPROVED", "STAGE_5_REVIEW_PASSED", "STAGE_6_DEFENSE_COMPLETED");
    private static final String PRE_TBM = "Trưởng bộ môn ngành Kỹ thuật phần mềm đã đăng nhập; học kỳ hiện tại có sinh viên đã được phân công GVHD và GV nhận xét";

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

    // ================================================================ Xem danh sách

    @Test
    @IntegrationTestCase(id = "ITC306", function = FN_VIEW,
            description = "Kiểm tra lấy danh sách sinh viên và giảng viên nhận xét của học kỳ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi GET /api/v1/assignments/commenting-lecturers/students với học kỳ hiện tại, trạng thái ALL.\n"
                    + "3. Gọi GET /api/v1/assignments/commenting-lecturers với học kỳ hiện tại.",
            expected = "1. Danh sách sinh viên: HTTP 200, code = 1000, message \"Lấy danh sách sinh viên phân công thành công\"; số sinh viên đã có GV nhận xét bằng số đề cương có GV nhận xét trong học kỳ.\n"
                    + "2. Danh sách giảng viên: HTTP 200, code = 1000, message \"Lấy danh sách giảng viên nhận xét thành công\"; chỉ gồm GVHD đang hướng dẫn sinh viên trong học kỳ.",
            precondition = PRE_TBM)
    void ITC306_listStudentsAndLecturers() throws Exception {
        JsonNode st = expect(mockMvc.perform(get(BASE + "/students").param("semesterId", semesterPublicId).param("status", "ALL")
                .cookie(hom)).andReturn(), 200, 1000);
        assertThat(st.path("message").asText()).isEqualTo("Lấy danh sách sinh viên phân công thành công");
        int assigned = 0;
        for (JsonNode s : st.path("data")) if (!s.path("commentingLecturerId").isNull() && s.path("commentingLecturerId").asLong() != 0) assigned++;
        assertThat((long) assigned).isEqualTo(count("SELECT COUNT(*) FROM thesis_outline o JOIN thesis_topic t ON t.id = o.thesis_topic_id "
                + "WHERE t.semester_id = ? AND o.commenting_lecture_id IS NOT NULL", semesterId));

        JsonNode cl = expect(mockMvc.perform(get(BASE).param("semesterId", semesterPublicId).cookie(hom)).andReturn(), 200, 1000);
        assertThat(cl.path("message").asText()).isEqualTo("Lấy danh sách giảng viên nhận xét thành công");
        assertThat(cl.path("data")).isNotEmpty();
        for (JsonNode l : cl.path("data")) {
            assertThat(count("SELECT COUNT(*) FROM thesis_topic WHERE semester_id = ? AND (lecturer_id = ? OR co_lecturer_id = ?)",
                    semesterId, l.path("id").asLong(), l.path("id").asLong())).isPositive();
        }
    }

    @Test
    @IntegrationTestCase(id = "ITC307", function = FN_VIEW,
            description = "Kiểm tra thông tin GVHD và GV nhận xét của một sinh viên trong danh sách",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /api/v1/assignments/commenting-lecturers/students với học kỳ hiện tại, tìm sinh viên theo MSSV.",
            expected = "1. HTTP 200, code = 1000; có đúng 1 sinh viên với MSSV đã tìm.\n2. GVHD và GV nhận xét của sinh viên trùng với dữ liệu đang lưu trong đề tài và đề cương.",
            precondition = PRE_TBM)
    void ITC307_studentLecturerInfo() throws Exception {
        JsonNode data = expect(mockMvc.perform(get(BASE + "/students").param("semesterId", semesterPublicId).param("status", "ALL")
                .cookie(hom)).andReturn(), 200, 1000).path("data");
        JsonNode s = null;
        for (JsonNode x : data) if (!x.path("commentingLecturerId").isNull()) { s = x; break; }
        assertThat(s).isNotNull();
        String code = s.path("studentCode").asText();
        int found = 0;
        for (JsonNode x : data) if (code.equals(x.path("studentCode").asText())) found++;
        assertThat(found).isEqualTo(1);
        assertThat(s.path("supervisorId").asLong()).isEqualTo(
                firstLong("SELECT lecturer_id FROM thesis_topic WHERE id = " + s.path("topicId").asLong()));
        assertThat(s.path("commentingLecturerId").asLong()).isEqualTo(reviewerOf(s.path("topicId").asLong()));
    }

    @Test
    @IntegrationTestCase(id = "ITC308", function = FN_VIEW,
            description = "Kiểm tra không có sinh viên nào khớp từ khóa không tồn tại",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /api/v1/assignments/commenting-lecturers/students với học kỳ hiện tại, đối chiếu từ khóa \"KHONGTONTAI9999\".",
            expected = "1. HTTP 200, code = 1000.\n2. Không có sinh viên nào có MSSV, tên hoặc đề tài chứa \"KHONGTONTAI9999\".",
            precondition = PRE_TBM)
    void ITC308_noStudentMatchesKeyword() throws Exception {
        JsonNode data = expect(mockMvc.perform(get(BASE + "/students").param("semesterId", semesterPublicId).param("status", "ALL")
                .cookie(hom)).andReturn(), 200, 1000).path("data");
        for (JsonNode x : data) {
            String text = (x.path("studentCode").asText() + " " + x.path("studentName").asText() + " " + x.path("topicTitle").asText()).toLowerCase();
            assertThat(text).doesNotContain("khongtontai9999");
        }
    }

    // ================================================================ Phân công thủ công

    @Test
    @IntegrationTestCase(id = "ITC309", function = FN_MANUAL,
            description = "Kiểm tra phân công GV nhận xét trùng với GVHD của sinh viên",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi POST /api/v1/assignments/commenting-lecturers/manual với giảng viên là GVHD của một sinh viên có đề tài đang thực hiện, đã chốt tên.",
            expected = "1. HTTP 400, code = 3067, message \"Giảng viên nhận xét không được trùng với giảng viên hướng dẫn của sinh viên\".\n"
                    + "2. Dữ liệu: GV nhận xét của sinh viên không đổi.",
            precondition = PRE_TBM + "; có sinh viên có đề tài đang thực hiện, đã chốt tên đề tài")
    void ITC309_assignSupervisorAsReviewer() throws Exception {
        JsonNode s = pickStudent(true, false);
        Long before = reviewerOf(s.path("topicId").asLong());
        JsonNode res = expect(manual(s.path("supervisorId").asLong(), s.path("topicId").asLong(), hom), 400, 3067);
        assertThat(res.path("message").asText()).isEqualTo("Giảng viên nhận xét không được trùng với giảng viên hướng dẫn của sinh viên");
        assertThat(reviewerOf(s.path("topicId").asLong())).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC310", function = FN_MANUAL,
            description = "Kiểm tra phân công lại đúng GV nhận xét hiện tại cho sinh viên",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi POST /api/v1/assignments/commenting-lecturers/manual với đúng GV nhận xét hiện tại và mã đề tài của một sinh viên có đề tài đang thực hiện.",
            expected = "1. HTTP 200, code = 1000, message \"Phân công giảng viên nhận xét thành công\".\n2. Dữ liệu: GV nhận xét của sinh viên không đổi.",
            precondition = PRE_TBM + "; có sinh viên có đề tài đang thực hiện, đã chốt tên đề tài và đã có GV nhận xét")
    void ITC310_reassignSameReviewer() throws Exception {
        JsonNode s = pickStudent(true, true);
        Long reviewer = s.path("commentingLecturerId").asLong();
        JsonNode res = expect(manual(reviewer, s.path("topicId").asLong(), hom), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Phân công giảng viên nhận xét thành công");
        assertThat(reviewerOf(s.path("topicId").asLong())).isEqualTo(reviewer);
    }

    @Test
    @IntegrationTestCase(id = "ITC311", function = FN_MANUAL,
            description = "Kiểm tra phân công GV nhận xét cho sinh viên có đề tài đã bị loại",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi POST /api/v1/assignments/commenting-lecturers/manual với một giảng viên khác GVHD, GV nhận xét hiện tại và mã đề tài đã bị loại.",
            expected = "1. HTTP 409, code = 3057, message \"Đề tài không ở trạng thái đang thực hiện\".\n2. Dữ liệu: GV nhận xét của sinh viên không đổi.",
            precondition = PRE_TBM + "; có sinh viên có đề tài đã bị loại nhưng đã có GV nhận xét")
    void ITC311_assignDisqualifiedTopic() throws Exception {
        JsonNode s = pickStudent(false, true);
        long topicId = s.path("topicId").asLong();
        Long before = reviewerOf(topicId);
        Long other = firstLong("SELECT sa.teacher_id FROM semester_advisor sa WHERE sa.semester_id = " + semesterId
                + " AND sa.teacher_id NOT IN (" + s.path("supervisorId").asLong() + ", " + before + ") ORDER BY sa.teacher_id LIMIT 1");
        JsonNode res = expect(manual(other, topicId, hom), 409, 3057);
        assertThat(res.path("message").asText()).isEqualTo("Đề tài không ở trạng thái đang thực hiện");
        assertThat(reviewerOf(topicId)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC312", function = FN_MANUAL,
            description = "Kiểm tra phân công GV nhận xét khi không chọn sinh viên nào",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi POST /api/v1/assignments/commenting-lecturers/manual với một giảng viên và danh sách sinh viên rỗng.",
            expected = "1. HTTP 400, code = 4000, message \"Danh sách sinh viên hoặc đề tài không được để trống\".\n"
                    + "2. Dữ liệu: số đề cương có GV nhận xét trong học kỳ không đổi.",
            precondition = PRE_TBM)
    void ITC312_assignWithoutStudents() throws Exception {
        long before = reviewedCount();
        Long lecturer = firstLong("SELECT teacher_id FROM semester_advisor WHERE semester_id = " + semesterId + " ORDER BY teacher_id LIMIT 1");
        JsonNode res = expect(mockMvc.perform(post(BASE + "/manual").cookie(hom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"commentingLecturerId\":" + lecturer + ",\"studentOrTopicIds\":[]}")).andReturn(), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("Danh sách sinh viên hoặc đề tài không được để trống");
        assertThat(reviewedCount()).isEqualTo(before);
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-065", scenario = "Sinh viên gọi API phân công GV nhận xét",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập", technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản Sinh viên",
            when = "POST /api/v1/assignments/commenting-lecturers/manual (đổi GV nhận xét của 1 sinh viên)",
            then = "HTTP 403, code = 2001; GV nhận xét của sinh viên không đổi")
    void TC_SEC_065_student_assignReviewer() throws Exception {
        Cookie student = cookieOf(firstLong("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        JsonNode s = pickStudent(true, true);
        long topicId = s.path("topicId").asLong();
        Long before = reviewerOf(topicId);
        Long other = firstLong("SELECT sa.teacher_id FROM semester_advisor sa WHERE sa.semester_id = " + semesterId
                + " AND sa.teacher_id NOT IN (" + s.path("supervisorId").asLong() + ", " + before + ") ORDER BY sa.teacher_id LIMIT 1");
        expect(manual(other, topicId, student), 403, 2001);
        assertThat(reviewerOf(topicId)).isEqualTo(before);
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-102", scenario = "Chưa đăng nhập gọi API phân công nhanh (chia đều) GV nhận xét",
            roleSession = "Chưa đăng nhập (không có cookie phiên)", technique = Technique.EP,
            given = "Không gửi cookie đăng nhập",
            when = "POST /api/v1/assignments/commenting-lecturers/auto-distribute (không xem trước)",
            then = "HTTP 401, code = 2000; số đề cương đã có GV nhận xét trong học kỳ không đổi")
    void TC_SEC_102_anonymous_autoDistribute() throws Exception {
        long before = reviewedCount();
        expect(mockMvc.perform(post(BASE + "/auto-distribute").contentType(MediaType.APPLICATION_JSON)
                .content("{\"semesterId\":\"" + semesterPublicId + "\",\"preview\":false}")).andReturn(), 401, 2000);
        assertThat(reviewedCount()).isEqualTo(before);
    }

    // ================================================================ helpers

    /** inProgress = true: đề tài đang thực hiện, đã chốt tên; false: đề tài đã bị loại. needReviewer: đã có GV nhận xét khác GVHD */
    private JsonNode pickStudent(boolean inProgress, boolean needReviewer) throws Exception {
        JsonNode data = expect(mockMvc.perform(get(BASE + "/students").param("semesterId", semesterPublicId).param("status", "ALL")
                .cookie(hom)).andReturn(), 200, 1000).path("data");
        for (JsonNode s : data) {
            boolean ip = "IN_PROGRESS".equals(s.path("topicStatus").asText()) && ELIGIBLE_STAGES.contains(s.path("currentStage").asText());
            boolean hasReviewer = !s.path("commentingLecturerId").isNull() && s.path("commentingLecturerId").asLong() != 0
                    && s.path("commentingLecturerId").asLong() != s.path("supervisorId").asLong();
            if (s.path("supervisorId").isNull()) continue;
            if (inProgress != ip) continue;
            if (!inProgress && !"IN_PROGRESS".equals(s.path("topicStatus").asText()) && hasReviewer) return s;
            if (inProgress && (!needReviewer || hasReviewer)) return s;
        }
        throw new AssertionError("Không tìm thấy sinh viên phù hợp cho test");
    }

    private MvcResult manual(Long lecturerId, Long topicId, Cookie cookie) throws Exception {
        return mockMvc.perform(post(BASE + "/manual").cookie(cookie).contentType(MediaType.APPLICATION_JSON)
                .content("{\"commentingLecturerId\":" + lecturerId + ",\"studentOrTopicIds\":[" + topicId + "]}")).andReturn();
    }

    private Long reviewerOf(long topicId) {
        entityManager.flush();
        List<Long> r = jdbcTemplate.queryForList("SELECT commenting_lecture_id FROM thesis_outline WHERE thesis_topic_id = ?", Long.class, topicId);
        return r.isEmpty() ? null : r.get(0);
    }

    private long reviewedCount() {
        return count("SELECT COUNT(*) FROM thesis_outline o JOIN thesis_topic t ON t.id = o.thesis_topic_id "
                + "WHERE t.semester_id = ? AND o.commenting_lecture_id IS NOT NULL", semesterId);
    }

    private long count(String sql, Object... args) {
        entityManager.flush();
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
