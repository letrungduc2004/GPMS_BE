package com.example.tlu_gpms_system.features.deadline.controller;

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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình Kế hoạch & Tiến độ của Trưởng bộ môn (/department/schedule).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/deadline/QuanLyDeadline.lecturer.spec.ts.
 * ITC182 (thiết lập mốc chưa có → tạo bản ghi mới) CHỈ chạy ở đây vì BE không có API xóa mốc, MockMvc tự rollback.
 * Chạy trên DB local thật; mỗi test nằm trong 1 transaction và tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Quản lý kế hoạch & mốc thời hạn (deadline)",
        sheet = "QuanLyDeadline",
        requirement = "Trưởng bộ môn xem và thiết lập thời gian bắt đầu / kết thúc các mốc tiến độ đồ án của học kỳ",
        description = "Màn hình Kế hoạch & Tiến độ (/department/schedule)",
        precondition = "Học kỳ 1 năm học 2026-2027 đang diễn ra đã thiết lập 2 mốc; Học kỳ 2 năm học 2026-2027 chưa thiết lập mốc nào")
class QuanLyDeadlineIntegrationTest {

    private static final String FN_VIEW = "Xem kế hoạch mốc thời hạn";
    private static final String FN_UPDATE = "Thiết lập thời gian mốc";

    private static final String HK1 = "Học kỳ 1 năm học 2026-2027";
    private static final String HK2 = "Học kỳ 2 năm học 2026-2027";

    private static final String PRE_BASE = "Trưởng bộ môn đã đăng nhập. \"Học kỳ 1 năm học 2026-2027\" (01/08/2026 – 31/01/2027, đang diễn ra) "
            + "đã thiết lập 2 mốc: \"Đăng kí giáo viên hướng dẫn\" (17h48 08/10/2026 – 17h48 02/11/2026, đã kết thúc) và "
            + "\"Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN\" (17h49 23/11/2026 – 17h49 25/11/2026); các mốc khác chưa thiết lập";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie tbm;
    private String hk1Id;
    private String hk2Id;
    private JsonNode dangKy;   // mốc "Đăng kí giáo viên hướng dẫn" của HK1
    private JsonNode tbmChot;  // mốc "Hạn TBM chốt & gửi danh sách GVHD dự kiến" của HK2 (chưa thiết lập)

    @BeforeEach
    void setUp() throws Exception {
        tbm = cookieOf("HEAD_OF_MAJOR");
        hk1Id = body(mockMvc.perform(get("/semester/current").cookie(tbm)).andReturn()).path("data").path("publicId").asText();
        for (JsonNode s : body(mockMvc.perform(get("/semester").param("size", "50").cookie(tbm)).andReturn()).path("data").path("content")) {
            if (HK2.equals(s.path("name").asText())) hk2Id = s.path("publicId").asText();
        }
        dangKy = find(getDeadlines(hk1Id).path("data").path("giaoNhanDeadlines"), "DANG_KY_GVHD");
        tbmChot = find(getDeadlines(hk2Id).path("data").path("giaoNhanDeadlines"), "TBM_CHOT_DS_GVHD_DU_KIEN");
        assertThat(dangKy.path("startDate").asText()).startsWith("2026-10-08T17:48");
        assertThat(dangKy.path("endDate").asText()).startsWith("2026-11-02T17:48");
        assertThat(deadlineCount(HK1)).isEqualTo(2);
        assertThat(deadlineCount(HK2)).isZero();
    }

    // ================================================================ Xem

    @Test
    @IntegrationTestCase(id = "ITC174", function = FN_VIEW,
            description = "Kiểm tra lấy kế hoạch mốc thời hạn của học kỳ hiện tại",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /api/v1/deadlines với học kỳ \"Học kỳ 1 năm học 2026-2027\".",
            expected = "1. HTTP 200, code = 1000; dữ liệu có 3 mốc Giao nhận, 1 mốc Thực hiện, 5 mốc Đánh giá.\n"
                    + "2. \"Đăng kí giáo viên hướng dẫn\" có thời gian 08/10/2026 17:48 – 02/11/2026 17:48; \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\" chưa có thời gian.\n"
                    + "3. Học kỳ có đúng 2 mốc đã lưu.",
            precondition = PRE_BASE)
    void ITC174_getDeadlinesCurrentSemester() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/api/v1/deadlines").param("semesterId", hk1Id).cookie(tbm)).andReturn(), 200, 1000).path("data");
        assertThat(data.path("giaoNhanDeadlines")).hasSize(3);
        assertThat(data.path("thucHienDeadlines")).hasSize(1);
        assertThat(data.path("danhGiaDeadlines")).hasSize(5);
        JsonNode dk = find(data.path("giaoNhanDeadlines"), "DANG_KY_GVHD");
        assertThat(dk.path("name").asText()).isEqualTo("Đăng kí giáo viên hướng dẫn");
        assertThat(dk.path("startDate").asText()).startsWith("2026-10-08T17:48");
        assertThat(dk.path("endDate").asText()).startsWith("2026-11-02T17:48");
        JsonNode chot = find(data.path("giaoNhanDeadlines"), "TBM_CHOT_DS_GVHD_DU_KIEN");
        assertThat(chot.path("startDate").isNull()).isTrue();
        assertThat(chot.path("endDate").isNull()).isTrue();
        assertThat(deadlineCount(HK1)).isEqualTo(2);
    }

    @Test
    @IntegrationTestCase(id = "ITC175", function = FN_VIEW,
            description = "Kiểm tra các mốc giai đoạn Đánh giá đồ án của học kỳ hiện tại",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /api/v1/deadlines với học kỳ \"Học kỳ 1 năm học 2026-2027\", xét các mốc giai đoạn Đánh giá.",
            expected = "1. HTTP 200, code = 1000.\n"
                    + "2. Có 5 mốc giai đoạn Đánh giá; \"Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN\" có thời gian 23/11/2026 17:49 – 25/11/2026 17:49.",
            precondition = PRE_BASE)
    void ITC175_evaluationStage() throws Exception {
        JsonNode list = expect(mockMvc.perform(get("/api/v1/deadlines").param("semesterId", hk1Id).cookie(tbm)).andReturn(), 200, 1000)
                .path("data").path("danhGiaDeadlines");
        assertThat(list).hasSize(5);
        JsonNode toChuc = find(list, "TO_CHUC_HOI_DONG_BAO_VE");
        assertThat(toChuc.path("name").asText()).isEqualTo("Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN");
        assertThat(toChuc.path("startDate").asText()).startsWith("2026-11-23T17:49");
        assertThat(toChuc.path("endDate").asText()).startsWith("2026-11-25T17:49");
    }

    @Test
    @IntegrationTestCase(id = "ITC176", function = FN_VIEW,
            description = "Kiểm tra xem kế hoạch của học kỳ chưa thiết lập mốc nào",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /api/v1/deadlines với học kỳ \"Học kỳ 2 năm học 2026-2027\".",
            expected = "1. HTTP 200, code = 1000; trả đủ 9 mốc theo mẫu, mọi mốc đều chưa có thời gian.\n2. Học kỳ 2 chưa có mốc nào được lưu.",
            precondition = PRE_BASE + "; \"Học kỳ 2 năm học 2026-2027\" (01/02/2027 – 31/07/2027) chưa thiết lập mốc nào")
    void ITC176_semesterWithoutDeadlines() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/api/v1/deadlines").param("semesterId", hk2Id).cookie(tbm)).andReturn(), 200, 1000).path("data");
        int total = 0;
        for (String key : List.of("giaoNhanDeadlines", "thucHienDeadlines", "danhGiaDeadlines")) {
            for (JsonNode d : data.path(key)) {
                total++;
                assertThat(d.path("startDate").isNull()).as(d.path("code").asText()).isTrue();
                assertThat(d.path("endDate").isNull()).as(d.path("code").asText()).isTrue();
            }
        }
        assertThat(total).isEqualTo(9);
        assertThat(deadlineCount(HK2)).isZero();
    }

    // ================================================================ Thiết lập

    @Test
    @IntegrationTestCase(id = "ITC177", function = FN_UPDATE,
            description = "Kiểm tra sửa thời gian kết thúc của mốc đã thiết lập",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /api/v1/deadlines/batch-update với học kỳ \"Học kỳ 1 năm học 2026-2027\", 1 mốc \"Đăng kí giáo viên hướng dẫn\": bắt đầu giữ nguyên, kết thúc 2026-11-01T17:48:00.",
            expected = "1. HTTP 200, code = 1000, message \"Cập nhật kế hoạch mốc thời hạn thành công\".\n"
                    + "2. Mốc có thời gian kết thúc 2026-11-01 17:48, trạng thái Đã kết thúc; học kỳ vẫn có đúng 2 mốc đã lưu.",
            precondition = PRE_BASE)
    void ITC177_updateExistingDeadline() throws Exception {
        JsonNode res = expect(batchUpdate(tbm, hk1Id, item(dangKy, dangKy.path("startDate").asText(), "2026-11-01T17:48:00")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật kế hoạch mốc thời hạn thành công");
        Map<String, Object> row = deadlineRow(HK1, "DANG_KY_GVHD");
        assertThat(row.get("end_date").toString()).startsWith("2026-11-01 17:48:00");
        assertThat(row.get("status")).isEqualTo("COMPLETED");
        assertThat(deadlineCount(HK1)).isEqualTo(2);
    }

    @Test
    @IntegrationTestCase(id = "ITC178", function = FN_UPDATE,
            description = "Kiểm tra không lưu thì mốc giữ nguyên thời gian",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Không gọi API cập nhật; gọi lại GET /api/v1/deadlines với học kỳ \"Học kỳ 1 năm học 2026-2027\".",
            expected = "1. HTTP 200, code = 1000.\n2. \"Đăng kí giáo viên hướng dẫn\" vẫn kết thúc 02/11/2026 17:48.",
            precondition = PRE_BASE)
    void ITC178_noSaveKeepsDeadline() throws Exception {
        JsonNode dk = find(expect(mockMvc.perform(get("/api/v1/deadlines").param("semesterId", hk1Id).cookie(tbm)).andReturn(), 200, 1000)
                .path("data").path("giaoNhanDeadlines"), "DANG_KY_GVHD");
        assertThat(dk.path("endDate").asText()).startsWith("2026-11-02T17:48");
    }

    @Test
    @IntegrationTestCase(id = "ITC179", function = FN_UPDATE,
            description = "Kiểm tra lưu mốc có thời gian kết thúc trước thời gian bắt đầu",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /api/v1/deadlines/batch-update với mốc \"Đăng kí giáo viên hướng dẫn\": bắt đầu giữ nguyên (08/10/2026 17:48), kết thúc 2026-10-01T08:00:00.",
            expected = "1. HTTP 400, code = 3062, message \"Thời gian bắt đầu phải trước hoặc bằng thời gian kết thúc\".\n2. Mốc không đổi.",
            precondition = PRE_BASE)
    void ITC179_endBeforeStart() throws Exception {
        JsonNode res = expect(batchUpdate(tbm, hk1Id, item(dangKy, dangKy.path("startDate").asText(), "2026-10-01T08:00:00")), 400, 3062);
        assertThat(res.path("message").asText()).isEqualTo("Thời gian bắt đầu phải trước hoặc bằng thời gian kết thúc");
        assertUnchanged();
    }

    @Test
    @IntegrationTestCase(id = "ITC180", function = FN_UPDATE,
            description = "Kiểm tra lưu mốc nằm ngoài thời gian học kỳ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /api/v1/deadlines/batch-update với mốc \"Đăng kí giáo viên hướng dẫn\": bắt đầu giữ nguyên, kết thúc 2027-02-05T08:00:00 (sau ngày kết thúc học kỳ 31/01/2027).",
            expected = "1. HTTP 400, code = 3183, message \"Thời gian của mốc phải nằm trong khoảng thời gian của học kỳ\".\n2. Mốc không đổi.",
            precondition = PRE_BASE)
    void ITC180_outOfSemester() throws Exception {
        JsonNode res = expect(batchUpdate(tbm, hk1Id, item(dangKy, dangKy.path("startDate").asText(), "2027-02-05T08:00:00")), 400, 3183);
        assertThat(res.path("message").asText()).isEqualTo("Thời gian của mốc phải nằm trong khoảng thời gian của học kỳ");
        assertUnchanged();
    }

    @Test
    @IntegrationTestCase(id = "ITC181", function = FN_UPDATE,
            description = "Kiểm tra lưu mốc khi để trống thời gian bắt đầu",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /api/v1/deadlines/batch-update với mốc \"Đăng kí giáo viên hướng dẫn\": không có thời gian bắt đầu, kết thúc giữ nguyên.",
            expected = "1. HTTP 400, code = 4000, message \"Thời gian bắt đầu không được để trống\".\n2. Mốc không đổi.",
            precondition = PRE_BASE)
    void ITC181_missingStartDate() throws Exception {
        JsonNode res = expect(batchUpdate(tbm, hk1Id, item(dangKy, null, dangKy.path("endDate").asText())), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("Thời gian bắt đầu không được để trống");
        assertUnchanged();
    }

    @Test
    @IntegrationTestCase(id = "ITC182", function = FN_UPDATE,
            description = "Kiểm tra thiết lập thời gian cho mốc chưa có của học kỳ (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /api/v1/deadlines/batch-update với học kỳ \"Học kỳ 2 năm học 2026-2027\", mốc \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\": 2027-02-10T08:00:00 – 2027-02-20T17:00:00.",
            expected = "1. HTTP 200, code = 1000, message \"Cập nhật kế hoạch mốc thời hạn thành công\".\n"
                    + "2. Học kỳ 2 có 1 mốc đã lưu: \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\" 10/02/2027 08:00 – 20/02/2027 17:00, trạng thái Chưa bắt đầu.",
            precondition = PRE_BASE + "; \"Học kỳ 2 năm học 2026-2027\" (01/02/2027 – 31/07/2027) chưa thiết lập mốc nào")
    void ITC182_createNewDeadline() throws Exception {
        JsonNode res = expect(batchUpdate(tbm, hk2Id, item(tbmChot, "2027-02-10T08:00:00", "2027-02-20T17:00:00")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật kế hoạch mốc thời hạn thành công");
        assertThat(deadlineCount(HK2)).isEqualTo(1);
        Map<String, Object> row = deadlineRow(HK2, "TBM_CHOT_DS_GVHD_DU_KIEN");
        assertThat(row.get("start_date").toString()).startsWith("2027-02-10 08:00:00");
        assertThat(row.get("end_date").toString()).startsWith("2027-02-20 17:00:00");
        assertThat(row.get("status")).isEqualTo("NOT_STARTED");
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-071", scenario = "Sinh viên gọi API sửa mốc thời hạn",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập", technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản Sinh viên",
            when = "PUT /api/v1/deadlines/batch-update (mốc \"Đăng kí giáo viên hướng dẫn\", giữ nguyên thời gian) bằng phiên Sinh viên",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; mốc không đổi")
    void TC_SEC_071_student_updateDeadline() throws Exception {
        JsonNode res = expect(batchUpdate(cookieOf("STUDENT"), hk1Id,
                item(dangKy, dangKy.path("startDate").asText(), "2026-11-01T17:48:00")), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertUnchanged();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-072", scenario = "Chưa đăng nhập gọi API sửa mốc thời hạn",
            roleSession = "Chưa đăng nhập (không có cookie phiên)", technique = Technique.EP,
            given = "Không gửi cookie đăng nhập",
            when = "PUT /api/v1/deadlines/batch-update",
            then = "HTTP 401, code = 2000; mốc không đổi")
    void TC_SEC_072_anonymous_updateDeadline() throws Exception {
        expect(batchUpdate(null, hk1Id, item(dangKy, dangKy.path("startDate").asText(), "2026-11-01T17:48:00")), 401, 2000);
        assertUnchanged();
    }

    // ================================================================ helpers

    private Cookie cookieOf(String role) {
        String sql = "HEAD_OF_MAJOR".equals(role)
                ? "SELECT a.id FROM account a JOIN major m ON m.head_account_id = a.id JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'HEAD_OF_MAJOR' AND a.status = 1 AND m.code = 'KTPM01' ORDER BY a.id LIMIT 1"
                : "SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id WHERE ur.role_name = ? AND a.status = 1 ORDER BY a.id LIMIT 1";
        List<Long> ids = "HEAD_OF_MAJOR".equals(role)
                ? jdbcTemplate.queryForList(sql, Long.class)
                : jdbcTemplate.queryForList(sql, Long.class, role);
        assertThat(ids).as("Không có tài khoản " + role).isNotEmpty();
        Account account = accountRepository.findByIdAndStatus(ids.get(0)).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    private JsonNode getDeadlines(String semesterId) throws Exception {
        return body(mockMvc.perform(get("/api/v1/deadlines").param("semesterId", semesterId).cookie(tbm)).andReturn());
    }

    private static Map<String, Object> item(JsonNode deadline, String start, String end) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("deadlineId", deadline.path("deadlineId").isNull() ? null : deadline.path("deadlineId").asText());
        m.put("templateId", deadline.path("templateId").asText());
        m.put("startDate", start);
        m.put("endDate", end);
        return m;
    }

    private MvcResult batchUpdate(Cookie cookie, String semesterId, Map<String, Object> item) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("semesterId", semesterId);
        payload.put("deadlines", List.of(item));
        var req = put("/api/v1/deadlines/batch-update").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload));
        if (cookie != null) req = req.cookie(cookie);
        return mockMvc.perform(req).andReturn();
    }

    private int deadlineCount(String semesterName) {
        entityManager.flush();
        Integer n = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM semester_deadlines d JOIN semester s ON s.id = d.semester_id "
                + "WHERE s.name = ?", Integer.class, semesterName);
        return n == null ? 0 : n;
    }

    private Map<String, Object> deadlineRow(String semesterName, String code) {
        // Đẩy thay đổi JPA xuống DB trước khi đọc bằng JDBC (cùng transaction, vẫn rollback)
        entityManager.flush();
        return jdbcTemplate.queryForMap("SELECT DATE_FORMAT(d.start_date, '%Y-%m-%d %H:%i:%s') AS start_date, "
                + "DATE_FORMAT(d.end_date, '%Y-%m-%d %H:%i:%s') AS end_date, d.status FROM semester_deadlines d "
                + "JOIN semester s ON s.id = d.semester_id JOIN deadline_templates t ON t.id = d.template_id "
                + "WHERE s.name = ? AND t.code = ?", semesterName, code);
    }

    private void assertUnchanged() {
        Map<String, Object> row = deadlineRow(HK1, "DANG_KY_GVHD");
        assertThat(row.get("start_date").toString()).startsWith("2026-10-08 17:48");
        assertThat(row.get("end_date").toString()).startsWith("2026-11-02 17:48");
    }

    private static JsonNode find(JsonNode list, String code) {
        for (JsonNode d : list) if (code.equals(d.path("code").asText())) return d;
        throw new AssertionError("Không có mốc " + code);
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
