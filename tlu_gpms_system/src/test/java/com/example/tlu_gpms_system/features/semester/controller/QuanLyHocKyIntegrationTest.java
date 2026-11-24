package com.example.tlu_gpms_system.features.semester.controller;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.entity.SemesterConfig;
import com.example.tlu_gpms_system.features.semester.repository.SemesterConfigRepository;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình Quản lý học kỳ của Quản trị viên (/admin/semesters).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/semester/QuanLyHocKy.lecturer.spec.ts.
 * Chạy trên DB local thật; mỗi test nằm trong 1 transaction và tự rollback nên học kỳ / khung chuẩn không bị đổi thật.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Quản lý học kỳ",
        sheet = "QuanLyHocKy",
        requirement = "Quản trị viên xem, tìm kiếm, lọc học kỳ, sửa thời gian học kỳ và cấu hình khung thời gian chuẩn",
        description = "Màn hình Quản lý học kỳ (/admin/semesters)",
        precondition = "Hệ thống có Học kỳ 1 năm học 2026-2027 (đang diễn ra) và Học kỳ 2 năm học 2026-2027 (chưa bắt đầu)")
class QuanLyHocKyIntegrationTest {

    private static final String FN_LIST = "Xem danh sách học kỳ";
    private static final String FN_UPDATE = "Sửa thời gian học kỳ";
    private static final String FN_CONFIG = "Cấu hình khung thời gian chuẩn";

    private static final String HK1 = "Học kỳ 1 năm học 2026-2027";
    private static final String HK2 = "Học kỳ 2 năm học 2026-2027";

    private static final String PRE_BASE = "Quản trị viên (ADMIN) đã đăng nhập. Hệ thống có 2 học kỳ: \"Học kỳ 1 năm học 2026-2027\" "
            + "(01/08/2026 – 31/01/2027, Đang diễn ra) và \"Học kỳ 2 năm học 2026-2027\" (01/02/2027 – 31/07/2027, Chưa bắt đầu)";
    private static final String PRE_CONFIG = PRE_BASE + "; khung thời gian chuẩn: Học kỳ 1 từ 01/08 đến 31/01, Học kỳ 2 từ 01/02 đến 31/07";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private SemesterConfigRepository semesterConfigRepository;

    private Cookie admin;
    private String hk2Id;

    @BeforeEach
    void setUp() {
        admin = cookieOf("ADMIN");
        Semester hk1 = semester(HK1);
        Semester hk2 = semester(HK2);
        // Tiền điều kiện: dữ liệu đúng như mô tả trong annotation
        assertThat(hk1.getStartDate()).isEqualTo(LocalDate.of(2026, 8, 1));
        assertThat(hk1.getEndDate()).isEqualTo(LocalDate.of(2027, 1, 31));
        assertThat(hk2.getStartDate()).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(hk2.getEndDate()).isEqualTo(LocalDate.of(2027, 7, 31));
        assertThat(semesterRepository.count()).isEqualTo(2);
        hk2Id = hk2.getPublicId().toString();
    }

    // ================================================================ Danh sách

    @Test
    @IntegrationTestCase(id = "ITC162", function = FN_LIST,
            description = "Kiểm tra lấy danh sách học kỳ",
            procedure = "1. Đăng nhập vai trò Quản trị viên.\n2. Gọi GET /semester.",
            expected = "1. HTTP 200, code = 1000, tổng số học kỳ = 2.\n"
                    + "2. Dữ liệu có \"Học kỳ 2 năm học 2026-2027\" (01-02-2027 – 31-07-2027, Chưa bắt đầu) và \"Học kỳ 1 năm học 2026-2027\" (01-08-2026 – 31-01-2027, Đang diễn ra).",
            precondition = PRE_BASE)
    void ITC162_listSemesters() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/semester").cookie(admin)).andReturn(), 200, 1000).path("data");
        assertThat(data.path("totalElements").asInt()).isEqualTo(2);
        Map<String, JsonNode> byName = byName(data.path("content"));
        assertThat(byName.get(HK2).path("startDate").asText()).isEqualTo("01-02-2027");
        assertThat(byName.get(HK2).path("endDate").asText()).isEqualTo("31-07-2027");
        assertThat(byName.get(HK2).path("statusCode").asText()).isEqualTo("UPCOMING");
        assertThat(byName.get(HK1).path("startDate").asText()).isEqualTo("01-08-2026");
        assertThat(byName.get(HK1).path("endDate").asText()).isEqualTo("31-01-2027");
        assertThat(byName.get(HK1).path("statusCode").asText()).isEqualTo("ONGOING");
    }

    @Test
    @IntegrationTestCase(id = "ITC163", function = FN_LIST,
            description = "Kiểm tra tìm kiếm học kỳ theo tên",
            procedure = "1. Đăng nhập vai trò Quản trị viên.\n2. Gọi GET /semester với keyword = \"Học kỳ 2\".",
            expected = "1. HTTP 200, code = 1000.\n2. Trả về đúng 1 học kỳ \"Học kỳ 2 năm học 2026-2027\".",
            precondition = PRE_BASE)
    void ITC163_searchByName() throws Exception {
        JsonNode content = expect(mockMvc.perform(get("/semester").param("keyword", "Học kỳ 2").cookie(admin)).andReturn(), 200, 1000)
                .path("data").path("content");
        assertThat(names(content)).containsExactly(HK2);
    }

    @Test
    @IntegrationTestCase(id = "ITC164", function = FN_LIST,
            description = "Kiểm tra lọc học kỳ theo trạng thái \"Đang diễn ra\"",
            procedure = "1. Đăng nhập vai trò Quản trị viên.\n2. Gọi GET /semester với status = ONGOING.",
            expected = "1. HTTP 200, code = 1000.\n2. Chỉ trả về \"Học kỳ 1 năm học 2026-2027\" với trạng thái Đang diễn ra.",
            precondition = PRE_BASE)
    void ITC164_filterOngoing() throws Exception {
        JsonNode content = expect(mockMvc.perform(get("/semester").param("status", "ONGOING").cookie(admin)).andReturn(), 200, 1000)
                .path("data").path("content");
        assertThat(names(content)).containsExactly(HK1);
        assertThat(content.get(0).path("statusCode").asText()).isEqualTo("ONGOING");
    }

    @Test
    @IntegrationTestCase(id = "ITC165", function = FN_LIST,
            description = "Kiểm tra tìm kiếm với từ khóa không khớp học kỳ nào",
            procedure = "1. Đăng nhập vai trò Quản trị viên.\n2. Gọi GET /semester với keyword = \"Học kỳ 9\".",
            expected = "1. HTTP 200, code = 1000.\n2. Danh sách rỗng, tổng số học kỳ = 0.",
            precondition = PRE_BASE)
    void ITC165_searchNoMatch() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/semester").param("keyword", "Học kỳ 9").cookie(admin)).andReturn(), 200, 1000).path("data");
        assertThat(data.path("content")).isEmpty();
        assertThat(data.path("totalElements").asInt()).isZero();
    }

    // ================================================================ Sửa thời gian

    @Test
    @IntegrationTestCase(id = "ITC166", function = FN_UPDATE,
            description = "Kiểm tra sửa ngày kết thúc học kỳ chưa bắt đầu, không áp dụng cho các năm sau",
            procedure = "1. Đăng nhập vai trò Quản trị viên.\n"
                    + "2. Gọi PUT /semester/{mã định danh \"Học kỳ 2 năm học 2026-2027\"} với ngày bắt đầu 2027-02-01, ngày kết thúc 2027-07-30, không áp dụng cho các năm sau.",
            expected = "1. HTTP 200, code = 1000, message \"Cập nhật thời gian học kỳ thành công\".\n"
                    + "2. Học kỳ có ngày kết thúc 2027-07-30, vẫn ở trạng thái Chưa bắt đầu; khung thời gian chuẩn không đổi (Học kỳ 2 kết thúc 31/07).",
            precondition = PRE_CONFIG)
    void ITC166_updateEndDate_notApplyFuture() throws Exception {
        JsonNode res = expect(putSemester(admin, "2027-02-01", "2027-07-30", false), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật thời gian học kỳ thành công");
        Semester hk2 = semester(HK2);
        assertThat(hk2.getEndDate()).isEqualTo(LocalDate.of(2027, 7, 30));
        assertThat(hk2.getStatus()).isEqualTo(SemesterStatus.UPCOMING);
        assertThat(config().getTerm2EndDay()).isEqualTo(31);
    }

    @Test
    @IntegrationTestCase(id = "ITC167", function = FN_UPDATE,
            description = "Kiểm tra sửa ngày kết thúc học kỳ và áp dụng làm khung chuẩn cho các năm sau",
            procedure = "1. Đăng nhập vai trò Quản trị viên.\n"
                    + "2. Gọi PUT /semester/{mã định danh \"Học kỳ 2 năm học 2026-2027\"} với ngày bắt đầu 2027-02-01, ngày kết thúc 2027-07-30, áp dụng cho các năm sau.",
            expected = "1. HTTP 200, code = 1000, message \"Cập nhật thời gian học kỳ thành công\".\n"
                    + "2. Học kỳ có ngày kết thúc 2027-07-30; khung thời gian chuẩn của Học kỳ 2 đổi thành 01/02 đến 30/07.",
            precondition = PRE_CONFIG)
    void ITC167_updateEndDate_applyFuture() throws Exception {
        JsonNode res = expect(putSemester(admin, "2027-02-01", "2027-07-30", true), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật thời gian học kỳ thành công");
        assertThat(semester(HK2).getEndDate()).isEqualTo(LocalDate.of(2027, 7, 30));
        SemesterConfig cfg = config();
        assertThat(List.of(cfg.getTerm2StartDay(), cfg.getTerm2StartMonth(), cfg.getTerm2EndDay(), cfg.getTerm2EndMonth()))
                .containsExactly(1, 2, 30, 7);
    }

    @Test
    @IntegrationTestCase(id = "ITC168", function = FN_UPDATE,
            description = "Kiểm tra sửa học kỳ có thời gian kết thúc trước thời gian bắt đầu",
            procedure = "1. Đăng nhập vai trò Quản trị viên.\n"
                    + "2. Gọi PUT /semester/{mã định danh \"Học kỳ 2 năm học 2026-2027\"} với ngày bắt đầu 2027-02-01, ngày kết thúc 2027-01-15.",
            expected = "1. HTTP 400, code = 3006, message \"Ngày bắt đầu phải đứng trước ngày kết thúc\".\n"
                    + "2. Học kỳ vẫn là 01/02/2027 – 31/07/2027.",
            precondition = PRE_BASE)
    void ITC168_updateEndBeforeStart() throws Exception {
        JsonNode res = expect(putSemester(admin, "2027-02-01", "2027-01-15", false), 400, 3006);
        assertThat(res.path("message").asText()).isEqualTo("Ngày bắt đầu phải đứng trước ngày kết thúc");
        assertUnchanged();
    }

    @Test
    @IntegrationTestCase(id = "ITC169", function = FN_UPDATE,
            description = "Kiểm tra sửa học kỳ có ngày kết thúc trùng ngày bắt đầu (giá trị biên)",
            procedure = "1. Đăng nhập vai trò Quản trị viên.\n"
                    + "2. Gọi PUT /semester/{mã định danh \"Học kỳ 2 năm học 2026-2027\"} với ngày bắt đầu 2027-02-01, ngày kết thúc 2027-02-01.",
            expected = "1. HTTP 400, code = 3006, message \"Ngày bắt đầu phải đứng trước ngày kết thúc\".\n"
                    + "2. Học kỳ vẫn là 01/02/2027 – 31/07/2027.",
            precondition = PRE_BASE)
    void ITC169_updateEndEqualsStart() throws Exception {
        JsonNode res = expect(putSemester(admin, "2027-02-01", "2027-02-01", false), 400, 3006);
        assertThat(res.path("message").asText()).isEqualTo("Ngày bắt đầu phải đứng trước ngày kết thúc");
        assertUnchanged();
    }

    @Test
    @IntegrationTestCase(id = "ITC170", function = FN_UPDATE,
            description = "Kiểm tra sửa học kỳ có khoảng thời gian trùng với học kỳ khác",
            procedure = "1. Đăng nhập vai trò Quản trị viên.\n"
                    + "2. Gọi PUT /semester/{mã định danh \"Học kỳ 2 năm học 2026-2027\"} với ngày bắt đầu 2027-01-15 (trùng Học kỳ 1 kết thúc 31/01/2027), ngày kết thúc 2027-07-31.",
            expected = "1. HTTP 409, code = 3020, message \"Khoảng thời gian học kỳ bị trùng lặp với học kỳ khác\".\n"
                    + "2. Học kỳ vẫn là 01/02/2027 – 31/07/2027.",
            precondition = PRE_BASE)
    void ITC170_updateOverlap() throws Exception {
        JsonNode res = expect(putSemester(admin, "2027-01-15", "2027-07-31", false), 409, 3020);
        assertThat(res.path("message").asText()).isEqualTo("Khoảng thời gian học kỳ bị trùng lặp với học kỳ khác");
        assertUnchanged();
    }

    @Test
    @IntegrationTestCase(id = "ITC171", function = FN_UPDATE,
            description = "Kiểm tra sửa học kỳ khi để trống thời gian bắt đầu",
            procedure = "1. Đăng nhập vai trò Quản trị viên.\n"
                    + "2. Gọi PUT /semester/{mã định danh \"Học kỳ 2 năm học 2026-2027\"} không có ngày bắt đầu, ngày kết thúc 2027-07-31.",
            expected = "1. HTTP 400, code = 4000, message \"Ngày bắt đầu không được để trống\".\n2. Học kỳ không đổi.",
            precondition = PRE_BASE)
    void ITC171_updateMissingStartDate() throws Exception {
        JsonNode res = expect(putSemester(admin, null, "2027-07-31", false), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("Ngày bắt đầu không được để trống");
        assertUnchanged();
    }

    // ================================================================ Khung thời gian chuẩn

    @Test
    @IntegrationTestCase(id = "ITC172", function = FN_CONFIG,
            description = "Kiểm tra xem khung thời gian chuẩn hiện tại",
            procedure = "1. Đăng nhập vai trò Quản trị viên.\n2. Gọi GET /semester/config.",
            expected = "1. HTTP 200, code = 1000.\n2. Dữ liệu: Học kỳ 1 từ 01/08 đến 31/01, Học kỳ 2 từ 01/02 đến 31/07.",
            precondition = PRE_CONFIG)
    void ITC172_getConfig() throws Exception {
        JsonNode d = expect(mockMvc.perform(get("/semester/config").cookie(admin)).andReturn(), 200, 1000).path("data");
        Map<String, Object> expected = defaultConfig();
        expected.forEach((k, v) -> assertThat(d.path(k).asInt()).as(k).isEqualTo(v));
    }

    @Test
    @IntegrationTestCase(id = "ITC173", function = FN_CONFIG,
            description = "Kiểm tra cập nhật khung thời gian chuẩn của Học kỳ 2",
            procedure = "1. Đăng nhập vai trò Quản trị viên.\n2. Gọi PUT /semester/config với Học kỳ 2 kết thúc ngày 30 tháng 7, các mốc khác giữ nguyên.",
            expected = "1. HTTP 200, code = 1000, message \"Cập nhật khung thời gian học kỳ thành công, các năm học tiếp theo sẽ tự động áp dụng\".\n"
                    + "2. Khung chuẩn Học kỳ 2 kết thúc 30/07; số học kỳ trong hệ thống không đổi (2); ngày của các học kỳ hiện có không đổi.",
            precondition = PRE_CONFIG)
    void ITC173_updateConfig() throws Exception {
        Map<String, Object> body = defaultConfig();
        body.put("term2EndDay", 30);
        JsonNode res = expect(mockMvc.perform(put("/semester/config").cookie(admin).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn(), 200, 1000);
        assertThat(res.path("message").asText())
                .isEqualTo("Cập nhật khung thời gian học kỳ thành công, các năm học tiếp theo sẽ tự động áp dụng");
        assertThat(config().getTerm2EndDay()).isEqualTo(30);
        assertThat(semesterRepository.count()).isEqualTo(2);
        assertThat(semester(HK1).getEndDate()).isEqualTo(LocalDate.of(2027, 1, 31));
        assertUnchanged();
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-068", scenario = "Trưởng bộ môn gọi API sửa học kỳ",
            roleSession = "Trưởng bộ môn (HEAD_OF_MAJOR), đã đăng nhập", technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản Trưởng bộ môn (không có vai trò ADMIN)",
            when = "PUT /semester/{mã định danh \"Học kỳ 2 năm học 2026-2027\"} với 01/02/2027 – 30/07/2027",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; học kỳ vẫn kết thúc 31/07/2027")
    void TC_SEC_068_headOfMajor_updateSemester() throws Exception {
        JsonNode res = expect(putSemester(cookieOf("HEAD_OF_MAJOR"), "2027-02-01", "2027-07-30", false), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertUnchanged();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-069", scenario = "Sinh viên gọi API đổi khung thời gian chuẩn",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập", technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản Sinh viên",
            when = "PUT /semester/config với Học kỳ 2 kết thúc 30/07",
            then = "HTTP 403, code = 2001; khung chuẩn Học kỳ 2 vẫn kết thúc 31/07")
    void TC_SEC_069_student_updateConfig() throws Exception {
        Map<String, Object> body = defaultConfig();
        body.put("term2EndDay", 30);
        expect(mockMvc.perform(put("/semester/config").cookie(cookieOf("STUDENT")).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn(), 403, 2001);
        assertThat(config().getTerm2EndDay()).isEqualTo(31);
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-070", scenario = "Chưa đăng nhập gọi API sửa học kỳ",
            roleSession = "Chưa đăng nhập (không có cookie phiên)", technique = Technique.EP,
            given = "Không gửi cookie đăng nhập",
            when = "PUT /semester/{mã định danh \"Học kỳ 2 năm học 2026-2027\"} với 01/02/2027 – 30/07/2027",
            then = "HTTP 401, code = 2000; học kỳ không đổi")
    void TC_SEC_070_anonymous_updateSemester() throws Exception {
        expect(putSemester(null, "2027-02-01", "2027-07-30", false), 401, 2000);
        assertUnchanged();
    }

    // ================================================================ helpers

    private Cookie cookieOf(String role) {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = ? AND a.status = 1 ORDER BY a.id LIMIT 1", Long.class, role);
        assertThat(ids).as("Không có tài khoản " + role).isNotEmpty();
        Account account = accountRepository.findByIdAndStatus(ids.get(0)).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    private MvcResult putSemester(Cookie cookie, String start, String end, boolean applyFuture) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", HK2);
        body.put("startDate", start);
        body.put("endDate", end);
        body.put("applyToFutureSemesters", applyFuture);
        var req = put("/semester/" + hk2Id).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        if (cookie != null) req = req.cookie(cookie);
        return mockMvc.perform(req).andReturn();
    }

    private static Map<String, Object> defaultConfig() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("term1StartMonth", 8);
        m.put("term1StartDay", 1);
        m.put("term1EndMonth", 1);
        m.put("term1EndDay", 31);
        m.put("term2StartMonth", 2);
        m.put("term2StartDay", 1);
        m.put("term2EndMonth", 7);
        m.put("term2EndDay", 31);
        return m;
    }

    private Semester semester(String name) {
        return semesterRepository.findByName(name).orElseThrow(() -> new AssertionError("Không có học kỳ " + name));
    }

    private SemesterConfig config() {
        return semesterConfigRepository.findFirstByOrderByIdAsc().orElseThrow();
    }

    private void assertUnchanged() {
        Semester hk2 = semester(HK2);
        assertThat(hk2.getStartDate()).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(hk2.getEndDate()).isEqualTo(LocalDate.of(2027, 7, 31));
    }

    private JsonNode expect(MvcResult result, int httpStatus, int code) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(result.getResponse().getStatus()).as("HTTP status, body = %s", json).isEqualTo(httpStatus);
        assertThat(json.path("code").asInt()).as("code, body = %s", json).isEqualTo(code);
        return json;
    }

    private static Map<String, JsonNode> byName(JsonNode list) {
        Map<String, JsonNode> m = new LinkedHashMap<>();
        for (JsonNode s : list) m.put(s.path("name").asText(), s);
        return m;
    }

    private static List<String> names(JsonNode list) {
        List<String> out = new ArrayList<>();
        for (JsonNode s : list) out.add(s.path("name").asText());
        return out;
    }
}
