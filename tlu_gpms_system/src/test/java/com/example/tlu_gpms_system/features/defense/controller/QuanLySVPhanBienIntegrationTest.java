package com.example.tlu_gpms_system.features.defense.controller;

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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình Phản biện của Giảng viên phản biện (/lecturer/defense/reviews).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/defense/QuanLySVPhanBien.lecturer.spec.ts.
 * Các case mà bộ Playwright kiểm tra ở giao diện (lọc, tìm kiếm, giao diện khóa chấm / xếp lịch)
 * ở đây kiểm tra API / dữ liệu tương ứng.
 * Tài khoản GVPB: Trưởng bộ môn ngành Kỹ thuật phần mềm (đồng thời có role EXAMINER, đang được phân công phản biện).
 * Chạy trên DB local thật với các suất phản biện đang có; mỗi test nằm trong 1 transaction và tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Quản lý sinh viên phản biện (Giảng viên phản biện)",
        sheet = "QuanLySVPhanBien",
        requirement = "Giảng viên phản biện xem danh sách sinh viên được phân công, xem / chấm phiếu phản biện, quyết định, xếp lịch và xuất phiếu chấm",
        description = "Màn hình Phản biện (/lecturer/defense/reviews)",
        precondition = "Có tài khoản GVPB đang được phân công phản biện sinh viên trong học kỳ hiện tại và tài khoản Sinh viên đang hoạt động")
class QuanLySVPhanBienIntegrationTest {

    private static final String FN_LIST = "Xem danh sách sinh viên phản biện";
    private static final String FN_SHEET = "Xem phiếu chấm phản biện";
    private static final String FN_SCHEDULE = "Xếp lịch phản biện";
    private static final String FN_EXPORT = "Xuất phiếu chấm phản biện";

    private static final String PRE_GVPB = "Giảng viên phản biện đã đăng nhập (tài khoản Trưởng bộ môn đồng thời là GVPB); giảng viên được phân công phản biện sinh viên trong học kỳ hiện tại, có sinh viên đã nộp phiếu và sinh viên chưa chấm";
    private static final String PRE_CLOSED = PRE_GVPB + "; mốc \"Hạn nộp phiếu chấm phản biện\" của học kỳ chưa được thiết lập";
    private static final String GRADING_MSG = "Chưa thiết lập mốc 'Hạn nộp phiếu chấm phản biện' hoặc 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN' cho học kỳ của Hội đồng";
    private static final String SCHEDULE_MSG = "Thời hạn 'Hạn nộp phiếu chấm phản biện' chưa được thiết lập cho học kỳ này";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie examiner;
    private Long examinerTeacherId;
    private String semesterPublicId;

    @BeforeEach
    void setUp() throws Exception {
        Long accountId = firstLong("SELECT m.head_account_id FROM major m JOIN account a ON a.id = m.head_account_id "
                + "JOIN user_role ur ON ur.user_id = a.id WHERE m.name = 'Kỹ thuật phần mềm' AND a.status = 1 AND ur.role_name = 'EXAMINER'");
        examiner = cookieOf(accountId);
        examinerTeacherId = firstLong("SELECT id FROM teacher WHERE account_id = " + accountId);
        JsonNode cur = expect(mockMvc.perform(get("/semester/current").cookie(examiner)).andReturn(), 200, 1000).path("data");
        semesterPublicId = cur.has("publicId") ? cur.path("publicId").asText() : cur.path("id").asText();
    }

    // ================================================================ Danh sách

    @Test
    @IntegrationTestCase(id = "ITC313", function = FN_LIST,
            description = "Kiểm tra lấy danh sách sinh viên được phân công phản biện",
            procedure = "1. Đăng nhập vai trò Giảng viên phản biện.\n2. Gọi GET /examiner-assignment/my với học kỳ hiện tại.",
            expected = "1. HTTP 200, code = 1000.\n"
                    + "2. Số suất phản biện trả về bằng số suất phản biện của giảng viên đang lưu; mỗi suất có MSSV, họ tên sinh viên và mã hội đồng.",
            precondition = PRE_GVPB)
    void ITC313_listMyAssignments() throws Exception {
        JsonNode data = myAssignments();
        assertThat((long) data.size()).isEqualTo(count("SELECT COUNT(*) FROM examiner_assignment ea "
                + "JOIN defense_council_member m ON m.id = ea.council_member_id WHERE m.teacher_id = ?", examinerTeacherId)).isPositive();
        for (JsonNode a : data) {
            assertThat(a.path("studentCode").asText()).isNotBlank();
            assertThat(a.path("studentName").asText()).isNotBlank();
            assertThat(a.path("councilCode").asText()).isNotBlank();
        }
    }

    @Test
    @IntegrationTestCase(id = "ITC314", function = FN_LIST,
            description = "Kiểm tra số sinh viên \"Chưa chấm\" khớp với phiếu phản biện chưa nộp",
            procedure = "1. Đăng nhập vai trò Giảng viên phản biện.\n2. Gọi GET /examiner-assignment/my, lấy các suất có phiếu chưa nộp.",
            expected = "1. HTTP 200, code = 1000; có ít nhất 1 sinh viên chưa chấm và 1 sinh viên đã chấm.\n"
                    + "2. Dữ liệu: số sinh viên đã chấm bằng số phiếu phản biện đã nộp của giảng viên; còn lại là chưa chấm.",
            precondition = PRE_GVPB)
    void ITC314_unsubmittedCount() throws Exception {
        JsonNode data = myAssignments();
        long submitted = 0;
        for (JsonNode a : data) if ("SUBMITTED".equals(a.path("sheetStatus").asText())) submitted++;
        assertThat(submitted).isPositive().isLessThan(data.size());
        assertThat(submitted).isEqualTo(count("SELECT COUNT(*) FROM evaluation_sheet WHERE evaluator_id = ? AND type = 'EXAMINER' AND status = 'SUBMITTED'",
                examinerTeacherId));
    }

    @Test
    @IntegrationTestCase(id = "ITC315", function = FN_LIST,
            description = "Kiểm tra tìm sinh viên phản biện theo MSSV trong danh sách",
            procedure = "1. Đăng nhập vai trò Giảng viên phản biện.\n2. Gọi GET /examiner-assignment/my, tìm theo MSSV của một sinh viên được phân công.",
            expected = "1. HTTP 200, code = 1000; có đúng 1 suất phản biện với MSSV đã tìm, họ tên sinh viên đúng với dữ liệu đang lưu.",
            precondition = PRE_GVPB)
    void ITC315_findByStudentCode() throws Exception {
        JsonNode data = myAssignments();
        String code = data.get(0).path("studentCode").asText();
        int found = 0;
        for (JsonNode a : data) if (code.equals(a.path("studentCode").asText())) found++;
        assertThat(found).isEqualTo(1);
        Map<String, Object> acc = jdbcTemplate.queryForMap("SELECT a.first_name, a.last_name FROM student s JOIN account a ON a.id = s.account_id "
                + "WHERE s.student_code = ?", code);
        assertThat(data.get(0).path("studentName").asText()).isEqualTo((acc.get("first_name") + " " + acc.get("last_name")).trim());
    }

    @Test
    @IntegrationTestCase(id = "ITC316", function = FN_LIST,
            description = "Kiểm tra không có sinh viên phản biện nào khớp từ khóa không tồn tại",
            procedure = "1. Đăng nhập vai trò Giảng viên phản biện.\n2. Gọi GET /examiner-assignment/my, đối chiếu từ khóa \"KHONGTONTAI9999\".",
            expected = "1. HTTP 200, code = 1000.\n2. Không có suất nào có MSSV, họ tên hoặc đề tài chứa \"KHONGTONTAI9999\".",
            precondition = PRE_GVPB)
    void ITC316_noMatch() throws Exception {
        for (JsonNode a : myAssignments()) {
            String text = (a.path("studentCode").asText() + " " + a.path("studentName").asText() + " " + a.path("topicName").asText()).toLowerCase();
            assertThat(text).doesNotContain("khongtontai9999");
        }
    }

    // ================================================================ Phiếu chấm

    @Test
    @IntegrationTestCase(id = "ITC317", function = FN_SHEET,
            description = "Kiểm tra xem phiếu chấm phản biện đã nộp của một sinh viên",
            procedure = "1. Đăng nhập vai trò Giảng viên phản biện.\n2. Gọi GET /examiner-assignment/{mã suất phản biện của sinh viên đã nộp phiếu}/evaluation.",
            expected = "1. HTTP 200, code = 1000; đúng MSSV của sinh viên.\n"
                    + "2. Phiếu ở trạng thái đã nộp; nhận xét, câu hỏi 1, câu hỏi 2 và điểm từng tiêu chí đúng như dữ liệu đang lưu.",
            precondition = PRE_GVPB)
    void ITC317_viewSubmittedSheet() throws Exception {
        JsonNode a = pick(true);
        JsonNode ev = expect(mockMvc.perform(get("/examiner-assignment/" + a.path("examinerAssignmentPublicId").asText() + "/evaluation")
                .cookie(examiner)).andReturn(), 200, 1000).path("data");
        assertThat(ev.path("studentCode").asText()).isEqualTo(a.path("studentCode").asText());
        assertThat(ev.path("sheet").path("status").asText()).isEqualTo("SUBMITTED");
        Map<String, Object> ea = eaRow(a.path("examinerAssignmentPublicId").asText());
        assertThat(ev.path("question1").asText(null)).isEqualTo(ea.get("question_1"));
        assertThat(ev.path("question2").asText(null)).isEqualTo(ea.get("question_2"));
        String comment = jdbcTemplate.queryForObject("SELECT general_comment FROM evaluation_sheet WHERE public_id = UUID_TO_BIN(?)",
                String.class, ev.path("sheet").path("sheetPublicId").asText());
        assertThat(ev.path("sheet").path("generalComment").asText(null)).isEqualTo(comment);
        int criteria = 0;
        for (JsonNode g : ev.path("sheet").path("groups")) for (JsonNode c : g.path("criteria")) {
            assertThat(c.path("score").isNull()).isFalse();
            criteria++;
        }
        assertThat(criteria).isPositive();
    }

    @Test
    @IntegrationTestCase(id = "ITC318", function = FN_SHEET,
            description = "Kiểm tra quyết định phản biện khi chưa thiết lập mốc \"Hạn nộp phiếu chấm phản biện\"",
            procedure = "1. Đăng nhập vai trò Giảng viên phản biện.\n"
                    + "2. Gọi PATCH /examiner-assignment/{mã suất phản biện của sinh viên chưa chấm}/decision với quyết định Đồng ý.",
            expected = "1. HTTP 400, code = 3064, message \"" + GRADING_MSG + "\".\n"
                    + "2. Dữ liệu: quyết định phản biện của sinh viên vẫn là \"Chờ quyết định\".",
            precondition = PRE_CLOSED)
    void ITC318_decide_gradingNotConfigured() throws Exception {
        JsonNode a = pick(false);
        String id = a.path("examinerAssignmentPublicId").asText();
        JsonNode res = expect(mockMvc.perform(patch("/examiner-assignment/" + id + "/decision").cookie(examiner)
                .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVED\"}")).andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(GRADING_MSG);
        assertThat(eaRow(id).get("review_decision")).isEqualTo("PENDING");
    }

    // ================================================================ Lịch phản biện

    @Test
    @IntegrationTestCase(id = "ITC319", function = FN_SCHEDULE,
            description = "Kiểm tra xếp lịch phản biện khi chưa thiết lập mốc \"Hạn nộp phiếu chấm phản biện\"",
            procedure = "1. Đăng nhập vai trò Giảng viên phản biện.\n"
                    + "2. Gọi PUT /examiner-assignment/{mã suất phản biện}/schedule với ngày 26/11/2026, 08:00 - 09:00, địa điểm \"P.301\".",
            expected = "1. HTTP 400, code = 3064, message \"" + SCHEDULE_MSG + "\".\n2. Dữ liệu: lịch phản biện không đổi.",
            precondition = PRE_CLOSED)
    void ITC319_schedule_deadlineNotConfigured() throws Exception {
        JsonNode a = pick(false);
        String id = a.path("examinerAssignmentPublicId").asText();
        Map<String, Object> before = eaRow(id);
        JsonNode res = expect(mockMvc.perform(put("/examiner-assignment/" + id + "/schedule").cookie(examiner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reviewDate\":\"2026-11-26\",\"reviewStartTime\":\"08:00\",\"reviewEndTime\":\"09:00\",\"reviewLocation\":\"P.301\"}"))
                .andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(SCHEDULE_MSG);
        assertThat(eaRow(id)).isEqualTo(before);
    }

    // ================================================================ Xuất phiếu

    @Test
    @IntegrationTestCase(id = "ITC320", function = FN_EXPORT,
            description = "Kiểm tra xuất phiếu chấm phản biện ra file .docx",
            procedure = "1. Đăng nhập vai trò Giảng viên phản biện.\n2. Gọi GET /examiner-assignment/{mã suất phản biện của sinh viên đã nộp phiếu}/evaluation/export.",
            expected = "1. HTTP 200, kiểu file Word (.docx), tên file tải về có đuôi \".docx\".\n2. Nội dung file không rỗng.",
            precondition = PRE_GVPB)
    void ITC320_exportDocx() throws Exception {
        JsonNode a = pick(true);
        MvcResult result = mockMvc.perform(get("/examiner-assignment/" + a.path("examinerAssignmentPublicId").asText() + "/evaluation/export")
                .cookie(examiner)).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(result.getResponse().getContentType())
                .contains("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        assertThat(result.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION)).containsIgnoringCase(".docx");
        assertThat(result.getResponse().getContentAsByteArray()).isNotEmpty();
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-103", scenario = "Sinh viên gọi API danh sách phản biện",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập", technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản Sinh viên",
            when = "GET /examiner-assignment/my",
            then = "HTTP 403, code = 2001, không trả danh sách")
    void TC_SEC_103_student_listAssignments() throws Exception {
        Cookie student = cookieOf(firstLong("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        JsonNode res = expect(mockMvc.perform(get("/examiner-assignment/my").cookie(student)).andReturn(), 403, 2001);
        assertThat(res.path("data").isMissingNode() || res.path("data").isNull()).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-104", scenario = "GVPB gọi API quyết định phản biện trên suất phản biện của giảng viên khác",
            roleSession = "Giảng viên phản biện (EXAMINER), đã đăng nhập", technique = Technique.ERROR_GUESSING,
            given = "Đăng nhập bằng tài khoản GVPB; sinh viên có 2 GVPB, suất còn lại thuộc giảng viên khác",
            when = "PATCH /examiner-assignment/{mã suất phản biện của GVPB còn lại}/decision với quyết định Không đồng ý",
            then = "HTTP 403, code = 3128, message \"Bạn không phải là Giảng viên phản biện được phân công cho sinh viên này\"; quyết định của suất phản biện đó không đổi")
    void TC_SEC_104_examiner_decideOthersSlot() throws Exception {
        String otherId = null;
        for (JsonNode a : myAssignments()) {
            if (a.path("coExaminer").isObject()) {
                otherId = a.path("coExaminer").path("examinerAssignmentPublicId").asText();
                break;
            }
        }
        assertThat(otherId).as("Cần sinh viên có 2 GVPB").isNotNull();
        Object before = eaRow(otherId).get("review_decision");
        JsonNode res = expect(mockMvc.perform(patch("/examiner-assignment/" + otherId + "/decision").cookie(examiner)
                .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"REJECTED\"}")).andReturn(), 403, 3128);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không phải là Giảng viên phản biện được phân công cho sinh viên này");
        assertThat(eaRow(otherId).get("review_decision")).isEqualTo(before);
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-105", scenario = "Chưa đăng nhập gọi API xếp lịch phản biện",
            roleSession = "Chưa đăng nhập (không có cookie phiên)", technique = Technique.EP,
            given = "Không gửi cookie đăng nhập",
            when = "PUT /examiner-assignment/{mã suất phản biện}/schedule",
            then = "HTTP 401, code = 2000; lịch phản biện không đổi")
    void TC_SEC_105_anonymous_schedule() throws Exception {
        String id = myAssignments().get(0).path("examinerAssignmentPublicId").asText();
        Map<String, Object> before = eaRow(id);
        expect(mockMvc.perform(put("/examiner-assignment/" + id + "/schedule").contentType(MediaType.APPLICATION_JSON)
                .content("{\"reviewDate\":\"2026-11-26\",\"reviewStartTime\":\"08:00\",\"reviewEndTime\":\"09:00\",\"reviewLocation\":\"P.301\"}"))
                .andReturn(), 401, 2000);
        assertThat(eaRow(id)).isEqualTo(before);
    }

    // ================================================================ helpers

    private JsonNode myAssignments() throws Exception {
        return expect(mockMvc.perform(get("/examiner-assignment/my").param("semesterId", semesterPublicId).cookie(examiner)).andReturn(), 200, 1000)
                .path("data");
    }

    /** submitted = true: suất đã nộp phiếu; false: suất chưa chấm, còn chờ quyết định */
    private JsonNode pick(boolean submitted) throws Exception {
        for (JsonNode a : myAssignments()) {
            boolean s = "SUBMITTED".equals(a.path("sheetStatus").asText());
            if (submitted && s) return a;
            if (!submitted && !s && "PENDING".equals(a.path("decision").asText())) return a;
        }
        throw new AssertionError("Không tìm thấy suất phản biện phù hợp cho test");
    }

    private Map<String, Object> eaRow(String publicId) {
        entityManager.flush();
        return jdbcTemplate.queryForMap("SELECT review_decision, review_date, review_start_time, review_end_time, review_location, "
                + "question_1, question_2 FROM examiner_assignment WHERE public_id = UUID_TO_BIN(?)", publicId);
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
