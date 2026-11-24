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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình Hội đồng bảo vệ của Trưởng bộ môn (/department/councils).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/defense/QuanLyHoiDong.lecturer.spec.ts.
 * ITC189–ITC193 (tạo / sửa phòng / phân công thành viên / xóa hội đồng / sửa ngày chung) CHỈ chạy ở đây:
 * cần mở mốc "Thành lập hội đồng" (tạo bản ghi mốc không xóa được bằng API); MockMvc mở mốc trong transaction và tự rollback.
 * Chạy trên DB local thật; mỗi test nằm trong 1 transaction và tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Quản lý hội đồng bảo vệ",
        sheet = "QuanLyHoiDong",
        requirement = "Trưởng bộ môn tạo, sửa, xóa hội đồng bảo vệ, phân công giảng viên và gán sinh viên vào hội đồng",
        description = "Màn hình Hội đồng bảo vệ (/department/councils)",
        precondition = "Học kỳ 1 năm học 2026-2027 có 8 hội đồng ngành Kỹ thuật phần mềm; mốc \"Thành lập hội đồng\" chưa thiết lập")
class QuanLyHoiDongIntegrationTest {

    private static final String FN_LIST = "Xem danh sách hội đồng";
    private static final String FN_MEMBERS = "Gán giảng viên vào hội đồng";
    private static final String FN_STUDENTS = "Gán sinh viên vào hội đồng";
    private static final String FN_WRITE = "Tạo / sửa / xóa hội đồng";

    private static final String BE_BLOCK_MESSAGE = "Thời hạn 'Thành lập hội đồng' chưa được thiết lập cho học kỳ này";

    private static final String PRE_BASE = "Trưởng bộ môn ngành Kỹ thuật phần mềm đã đăng nhập; \"Học kỳ 1 năm học 2026-2027\" có 8 hội đồng của ngành: "
            + "\"HD KTPM 01\" (đã công bố, 5 thành viên, 7 sinh viên) và \"HD KTPM 02\" – \"HD KTPM 08\" (nháp, chưa có thành viên); "
            + "mốc \"Thành lập hội đồng\" của học kỳ CHƯA được thiết lập; không còn sinh viên nào chờ gán hội đồng";
    private static final String PRE_OPEN = PRE_BASE + ". Trong test, mốc \"Thành lập hội đồng\" được mở từ 01/11/2026 00:00 đến 31/01/2027 23:00";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie tbm;
    private String semesterId;
    private String majorId;
    private Map<String, String> councilIds; // tên hội đồng → publicId

    @BeforeEach
    void setUp() throws Exception {
        tbm = cookieOf("HEAD_OF_MAJOR");
        semesterId = body(mockMvc.perform(get("/semester/current").cookie(tbm)).andReturn()).path("data").path("publicId").asText();
        majorId = body(mockMvc.perform(get("/teacher/managed-major").cookie(tbm)).andReturn()).path("data").path("publicId").asText();
        councilIds = new LinkedHashMap<>();
        for (JsonNode c : overview().path("data").path("councils")) councilIds.put(c.path("name").asText(), c.path("publicId").asText());
        assertThat(councilIds).hasSize(8);
        assertThat(memberCount("KTPM202602")).isZero();
    }

    // ================================================================ Danh sách

    @Test
    @IntegrationTestCase(id = "ITC183", function = FN_LIST,
            description = "Kiểm tra lấy tổng quan hội đồng của ngành trong học kỳ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /defense-council với học kỳ hiện tại và ngành Kỹ thuật phần mềm.",
            expected = "1. HTTP 200, code = 1000, message \"Lấy tổng quan hội đồng bảo vệ thành công\".\n"
                    + "2. 8 hội đồng từ \"HD KTPM 01\" đến \"HD KTPM 08\"; 7 hội đồng chưa đủ thành viên; 0 sinh viên chờ.",
            precondition = PRE_BASE)
    void ITC183_overview() throws Exception {
        JsonNode res = expect(mockMvc.perform(get("/defense-council").param("semesterId", semesterId).param("majorId", majorId)
                .cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy tổng quan hội đồng bảo vệ thành công");
        JsonNode d = res.path("data");
        List<String> names = new ArrayList<>();
        for (JsonNode c : d.path("councils")) names.add(c.path("name").asText());
        assertThat(names).containsExactly("HD KTPM 01", "HD KTPM 02", "HD KTPM 03", "HD KTPM 04",
                "HD KTPM 05", "HD KTPM 06", "HD KTPM 07", "HD KTPM 08");
        assertThat(d.path("incompleteCouncilCount").asInt()).isEqualTo(7);
        assertThat(d.path("waitingStudentCount").asInt()).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC184", function = FN_LIST,
            description = "Kiểm tra tạo hội đồng khi mốc \"Thành lập hội đồng\" chưa thiết lập",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi POST /defense-council/batch với số lượng 9, thời gian bảo vệ 25/11/2026 08:00 – 25/11/2026 17:00.",
            expected = "1. HTTP 400, code = 3064, message \"Thời hạn 'Thành lập hội đồng' chưa được thiết lập cho học kỳ này\".\n2. Ngành vẫn có 8 hội đồng.",
            precondition = PRE_BASE)
    void ITC184_createBlockedWithoutMilestone() throws Exception {
        JsonNode res = expect(send(post("/defense-council/batch"), batchBody(9)), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(BE_BLOCK_MESSAGE);
        assertThat(councilCount()).isEqualTo(8);
    }

    @Test
    @IntegrationTestCase(id = "ITC185", function = FN_LIST,
            description = "Kiểm tra thành viên của hội đồng đã công bố",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /defense-council, xét hội đồng \"HD KTPM 01\".",
            expected = "1. HTTP 200, code = 1000.\n"
                    + "2. \"HD KTPM 01\" đã công bố, 7 sinh viên, 5 thành viên: Chủ tịch \"Lê Hoàng Nam\", Thư ký \"Nguyễn Kỹ thuật phần mềm\", Ủy viên \"Lê Văn Khoa\", \"Hoàng Thị Yến\", \"Lý Thị Thanh Thảo\".",
            precondition = PRE_BASE)
    void ITC185_publishedCouncilMembers() throws Exception {
        JsonNode c01 = null;
        for (JsonNode c : expect(mockMvc.perform(get("/defense-council").param("semesterId", semesterId).param("majorId", majorId)
                .cookie(tbm)).andReturn(), 200, 1000).path("data").path("councils")) {
            if ("HD KTPM 01".equals(c.path("name").asText())) c01 = c;
        }
        assertThat(c01).isNotNull();
        assertThat(c01.path("status").asText()).isEqualTo("PUBLISHED");
        assertThat(c01.path("studentCount").asInt()).isEqualTo(7);
        Map<String, String> roles = new LinkedHashMap<>();
        for (JsonNode m : c01.path("members")) roles.put(m.path("fullName").asText(), m.path("role").asText());
        assertThat(roles).containsExactlyInAnyOrderEntriesOf(Map.of(
                "Lê Hoàng Nam", "CHAIRPERSON", "Nguyễn Kỹ thuật phần mềm", "SECRETARY",
                "Lê Văn Khoa", "COUNCIL_MEMBER", "Hoàng Thị Yến", "COUNCIL_MEMBER", "Lý Thị Thanh Thảo", "COUNCIL_MEMBER"));
    }

    // ================================================================ Thành viên

    @Test
    @IntegrationTestCase(id = "ITC186", function = FN_MEMBERS,
            description = "Kiểm tra lấy danh sách giảng viên ứng viên cho hội đồng",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /defense-council/teacher với học kỳ và ngành.",
            expected = "1. HTTP 200, code = 1000, message \"Lấy danh sách giảng viên thành công\", trả về 25 giảng viên.\n"
                    + "2. \"Lê Hoàng Nam\" được đánh dấu đã thuộc hội đồng KTPM202601.",
            precondition = PRE_BASE)
    void ITC186_candidateTeachers() throws Exception {
        JsonNode res = expect(mockMvc.perform(get("/defense-council/teacher").param("semesterId", semesterId).param("majorId", majorId)
                .cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy danh sách giảng viên thành công");
        assertThat(res.path("data")).hasSize(25);
        JsonNode nam = null;
        for (JsonNode t : res.path("data")) if ("Lê Hoàng Nam".equals(t.path("fullName").asText())) nam = t;
        assertThat(nam).isNotNull();
        assertThat(nam.path("isAssigned").asBoolean()).isTrue();
        assertThat(nam.path("assignedCouncilCodes").toString()).contains("KTPM202601");
    }

    @Test
    @IntegrationTestCase(id = "ITC187", function = FN_MEMBERS,
            description = "Kiểm tra lưu thành viên cho hội đồng nháp khi mốc \"Thành lập hội đồng\" chưa thiết lập",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /defense-council/{mã hội đồng HD KTPM 02}/member với 1 thành viên: giảng viên \"Đỗ Đức Long\", vai trò Chủ tịch.",
            expected = "1. HTTP 400, code = 3064, message \"Thời hạn 'Thành lập hội đồng' chưa được thiết lập cho học kỳ này\".\n"
                    + "2. \"HD KTPM 02\" vẫn chưa có thành viên nào.",
            precondition = PRE_BASE)
    void ITC187_assignMembersBlocked() throws Exception {
        long teacherId = teacherIdByName("Đỗ Đức Long");
        JsonNode res = expect(send(put("/defense-council/" + councilIds.get("HD KTPM 02") + "/member"),
                Map.of("members", List.of(Map.of("teacherId", teacherId, "role", "CHAIRPERSON")))), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(BE_BLOCK_MESSAGE);
        assertThat(memberCount("KTPM202602")).isZero();
    }

    // ================================================================ Sinh viên

    @Test
    @IntegrationTestCase(id = "ITC188", function = FN_STUDENTS,
            description = "Kiểm tra lấy sinh viên đủ điều kiện chưa gán và đã gán hội đồng",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi GET /defense-council/student với assigned = false.\n3. Gọi GET /defense-council/student với assigned = true.",
            expected = "1. assigned = false: HTTP 200, code = 1000, danh sách rỗng.\n"
                    + "2. assigned = true: HTTP 200, code = 1000; có sinh viên \"SV1 Test Đạt\" (99B14001) thuộc hội đồng \"HD KTPM 01\".",
            precondition = PRE_BASE + "; sinh viên \"SV1 Test Đạt\" (99B14001) đã được gán vào \"HD KTPM 01\"")
    void ITC188_eligibleStudents() throws Exception {
        JsonNode unassigned = expect(students(false), 200, 1000).path("data").path("content");
        assertThat(unassigned).isEmpty();
        JsonNode assigned = expect(students(true), 200, 1000).path("data").path("content");
        JsonNode dat = null;
        for (JsonNode s : assigned) if ("99B14001".equals(s.path("studentCode").asText())) dat = s;
        assertThat(dat).isNotNull();
        assertThat(dat.path("studentName").asText()).isEqualTo("SV1 Test Đạt");
        assertThat(dat.path("councilName").asText()).isEqualTo("HD KTPM 01");
    }

    // ================================================================ Ghi (chỉ MockMvc)

    @Test
    @IntegrationTestCase(id = "ITC189", function = FN_WRITE,
            description = "Kiểm tra tạo thêm hội đồng khi mốc \"Thành lập hội đồng\" đang mở (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi POST /defense-council/batch với số lượng 9, thời gian bảo vệ 25/11/2026 08:00 – 25/11/2026 17:00.",
            expected = "1. HTTP 200, code = 1000, message \"Tạo danh sách hội đồng bảo vệ thành công\".\n"
                    + "2. Tạo thêm 1 hội đồng \"HD KTPM 09\" (mã KTPM202609, trạng thái nháp); ngành có 9 hội đồng.",
            precondition = PRE_OPEN)
    void ITC189_batchCreate() throws Exception {
        openFormationMilestone();
        JsonNode res = expect(send(post("/defense-council/batch"), batchBody(9)), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Tạo danh sách hội đồng bảo vệ thành công");
        assertThat(res.path("data")).hasSize(1);
        assertThat(res.path("data").get(0).path("name").asText()).isEqualTo("HD KTPM 09");
        assertThat(res.path("data").get(0).path("code").asText()).isEqualTo("KTPM202609");
        assertThat(res.path("data").get(0).path("status").asText()).isEqualTo("DRAFT");
        assertThat(councilCount()).isEqualTo(9);
    }

    @Test
    @IntegrationTestCase(id = "ITC190", function = FN_WRITE,
            description = "Kiểm tra cập nhật phòng bảo vệ của hội đồng (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi PATCH /defense-council/{mã hội đồng HD KTPM 02} với phòng \"P.301 – Nhà A1\".",
            expected = "1. HTTP 200, code = 1000, message \"Cập nhật hội đồng bảo vệ thành công\", dữ liệu trả về phòng \"P.301 – Nhà A1\".\n"
                    + "2. \"HD KTPM 02\" có phòng bảo vệ \"P.301 – Nhà A1\".",
            precondition = PRE_OPEN)
    void ITC190_updateLocation() throws Exception {
        openFormationMilestone();
        JsonNode res = expect(send(patch("/defense-council/" + councilIds.get("HD KTPM 02")), Map.of("location", "P.301 – Nhà A1")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật hội đồng bảo vệ thành công");
        assertThat(res.path("data").path("location").asText()).isEqualTo("P.301 – Nhà A1");
        entityManager.flush();
        assertThat(jdbcTemplate.queryForObject("SELECT location FROM defense_council WHERE code = 'KTPM202602'", String.class))
                .isEqualTo("P.301 – Nhà A1");
    }

    @Test
    @IntegrationTestCase(id = "ITC191", function = FN_WRITE,
            description = "Kiểm tra phân công đủ 5 thành viên cho hội đồng nháp (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /defense-council/{mã hội đồng HD KTPM 02}/member với 5 giảng viên trong trường chưa thuộc hội đồng nào: 1 Chủ tịch, 1 Thư ký, 3 Ủy viên.",
            expected = "1. HTTP 200, code = 1000, message \"Phân công thành viên hội đồng thành công\".\n"
                    + "2. \"HD KTPM 02\" có 5 thành viên và chuyển sang trạng thái đã công bố.",
            precondition = PRE_OPEN)
    void ITC191_assignFullMembers() throws Exception {
        openFormationMilestone();
        List<Long> ids = freeInternalTeacherIds(5);
        List<String> roles = List.of("CHAIRPERSON", "SECRETARY", "COUNCIL_MEMBER", "COUNCIL_MEMBER", "COUNCIL_MEMBER");
        List<Map<String, Object>> members = new ArrayList<>();
        for (int i = 0; i < 5; i++) members.add(Map.of("teacherId", ids.get(i), "role", roles.get(i)));
        JsonNode res = expect(send(put("/defense-council/" + councilIds.get("HD KTPM 02") + "/member"), Map.of("members", members)), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Phân công thành viên hội đồng thành công");
        assertThat(res.path("data").path("status").asText()).isEqualTo("PUBLISHED");
        assertThat(memberCount("KTPM202602")).isEqualTo(5);
    }

    @Test
    @IntegrationTestCase(id = "ITC192", function = FN_WRITE,
            description = "Kiểm tra xóa hội đồng nháp chưa có sinh viên (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi DELETE /defense-council/{mã hội đồng HD KTPM 08}.",
            expected = "1. HTTP 200, code = 1000, message \"Xóa hội đồng bảo vệ thành công\".\n2. Ngành còn 7 hội đồng, không còn \"HD KTPM 08\".",
            precondition = PRE_OPEN)
    void ITC192_deleteDraftCouncil() throws Exception {
        openFormationMilestone();
        JsonNode res = expect(mockMvc.perform(delete("/defense-council/" + councilIds.get("HD KTPM 08")).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Xóa hội đồng bảo vệ thành công");
        assertThat(councilCount()).isEqualTo(7);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM defense_council WHERE code = 'KTPM202608'", Integer.class)).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC193", function = FN_WRITE,
            description = "Kiểm tra sửa ngày bảo vệ chung cho các hội đồng của ngành (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PATCH /defense-council/defense-date với ngày bảo vệ 15/12/2026 08:00 – 15/12/2026 17:00.",
            expected = "1. HTTP 200, code = 1000, message \"Cập nhật ngày bảo vệ chung của các hội đồng thành công\", trả về 8 hội đồng.\n"
                    + "2. Mọi hội đồng của ngành có ngày bắt đầu bảo vệ là 15/12/2026, giữ nguyên giờ riêng của từng hội đồng (\"HD KTPM 02\" bắt đầu 08:00).",
            precondition = PRE_OPEN)
    void ITC193_updateCommonDefenseDate() throws Exception {
        openFormationMilestone();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("semesterId", semesterId);
        body.put("majorId", majorId);
        body.put("defenseStartTime", "2026-12-15T08:00:00");
        body.put("defenseEndTime", "2026-12-15T17:00:00");
        JsonNode res = expect(send(patch("/defense-council/defense-date"), body), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật ngày bảo vệ chung của các hội đồng thành công");
        assertThat(res.path("data")).hasSize(8);
        for (JsonNode c : res.path("data")) assertThat(c.path("defenseStartTime").asText()).startsWith("2026-12-15T");
        entityManager.flush();
        assertThat(jdbcTemplate.queryForObject("SELECT DATE_FORMAT(defense_start_time, '%Y-%m-%d %H:%i') FROM defense_council WHERE code = 'KTPM202602'",
                String.class)).isEqualTo("2026-12-15 08:00");
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-073", scenario = "Sinh viên gọi API xem tổng quan hội đồng",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập", technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản Sinh viên",
            when = "GET /defense-council (học kỳ hiện tại, ngành Kỹ thuật phần mềm) bằng phiên Sinh viên",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; không trả danh sách hội đồng")
    void TC_SEC_073_student_overview() throws Exception {
        JsonNode res = expect(mockMvc.perform(get("/defense-council").param("semesterId", semesterId).param("majorId", majorId)
                .cookie(cookieOf("STUDENT"))).andReturn(), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(res.path("data").isMissingNode() || res.path("data").isNull()).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-074", scenario = "Chưa đăng nhập gọi API xóa hội đồng",
            roleSession = "Chưa đăng nhập (không có cookie phiên)", technique = Technique.EP,
            given = "Không gửi cookie đăng nhập; hội đồng \"HD KTPM 02\" đang tồn tại",
            when = "DELETE /defense-council/{mã hội đồng HD KTPM 02}",
            then = "HTTP 401, code = 2000; \"HD KTPM 02\" vẫn tồn tại")
    void TC_SEC_074_anonymous_deleteCouncil() throws Exception {
        expect(mockMvc.perform(delete("/defense-council/" + councilIds.get("HD KTPM 02"))).andReturn(), 401, 2000);
        assertThat(councilCount()).isEqualTo(8);
    }

    // ================================================================ helpers

    private Cookie cookieOf(String role) {
        List<Long> ids = "HEAD_OF_MAJOR".equals(role)
                ? jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN major m ON m.head_account_id = a.id JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'HEAD_OF_MAJOR' AND a.status = 1 AND m.code = 'KTPM01' ORDER BY a.id LIMIT 1", Long.class)
                : jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = ? AND a.status = 1 ORDER BY a.id LIMIT 1", Long.class, role);
        assertThat(ids).as("Không có tài khoản " + role).isNotEmpty();
        Account account = accountRepository.findByIdAndStatus(ids.get(0)).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    // Mở mốc "Thành lập hội đồng" trong transaction của test (rollback sau test)
    private void openFormationMilestone() throws Exception {
        JsonNode data = body(mockMvc.perform(get("/api/v1/deadlines").param("semesterId", semesterId).cookie(tbm)).andReturn()).path("data");
        JsonNode thanhLap = null;
        for (JsonNode d : data.path("danhGiaDeadlines")) if ("THANH_LAP_HOI_DONG".equals(d.path("code").asText())) thanhLap = d;
        assertThat(thanhLap).isNotNull();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("templateId", thanhLap.path("templateId").asText());
        item.put("startDate", "2026-11-01T00:00:00");
        item.put("endDate", "2027-01-31T23:00:00");
        expect(send(put("/api/v1/deadlines/batch-update"), Map.of("semesterId", semesterId, "deadlines", List.of(item))), 200, 1000);
    }

    private Map<String, Object> batchBody(int quantity) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("semesterId", semesterId);
        m.put("majorId", majorId);
        m.put("quantity", quantity);
        m.put("defenseStartTime", "2026-11-25T08:00:00");
        m.put("defenseEndTime", "2026-11-25T17:00:00");
        return m;
    }

    private MvcResult send(MockHttpServletRequestBuilder req, Object body) throws Exception {
        return mockMvc.perform(req.cookie(tbm).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body))).andReturn();
    }

    private JsonNode overview() throws Exception {
        return body(mockMvc.perform(get("/defense-council").param("semesterId", semesterId).param("majorId", majorId).cookie(tbm)).andReturn());
    }

    private MvcResult students(boolean assigned) throws Exception {
        return mockMvc.perform(get("/defense-council/student").param("semesterId", semesterId).param("majorId", majorId)
                .param("assigned", String.valueOf(assigned)).param("size", "50").cookie(tbm)).andReturn();
    }

    private JsonNode candidates() throws Exception {
        return body(mockMvc.perform(get("/defense-council/teacher").param("semesterId", semesterId).param("majorId", majorId)
                .cookie(tbm)).andReturn()).path("data");
    }

    private long teacherIdByName(String name) throws Exception {
        for (JsonNode t : candidates()) if (name.equals(t.path("fullName").asText())) return t.path("teacherId").asLong();
        throw new AssertionError("Không có giảng viên " + name);
    }

    private List<Long> freeInternalTeacherIds(int n) throws Exception {
        List<Long> ids = new ArrayList<>();
        for (JsonNode t : candidates()) {
            if (!"EXTERNAL".equals(t.path("scope").asText()) && !t.path("isAssigned").asBoolean() && t.path("accountStatus").asBoolean()) {
                ids.add(t.path("teacherId").asLong());
            }
            if (ids.size() == n) break;
        }
        assertThat(ids).as("Cần %d giảng viên trong trường chưa thuộc hội đồng", n).hasSize(n);
        return ids;
    }

    private int councilCount() {
        entityManager.flush();
        Integer n = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM defense_council dc JOIN semester s ON s.id = dc.semester_id "
                + "JOIN major m ON m.id = dc.major_id WHERE s.status = 'ONGOING' AND m.code = 'KTPM01'", Integer.class);
        return n == null ? 0 : n;
    }

    private int memberCount(String code) {
        entityManager.flush();
        Integer n = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM defense_council_member x JOIN defense_council dc ON dc.id = x.council_id "
                + "WHERE dc.code = ?", Integer.class, code);
        return n == null ? 0 : n;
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
