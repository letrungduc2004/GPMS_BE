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
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Integration test (MockMvc) chức năng Xem lịch phản biện và bảo vệ của sinh viên (/student/schedule, menu "Lịch bảo vệ").
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/defense/XemLichSinhVien.spec.ts
 * (ITC203–ITC206, TC-SEC-077–TC-SEC-078). Ở đây gọi thẳng GET /student-schedule/my thay cho thao tác bấm menu.
 * Chỉ đọc dữ liệu có sẵn của "HD KTPM 01"; @Transactional tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Xem lịch phản biện và bảo vệ",
        sheet = "XemLichSinhVien",
        requirement = "Sinh viên xem lịch chung gồm lịch phản biện với từng GVPB và ca bảo vệ trước Hội đồng của chính mình",
        description = "Cổng sinh viên → menu Lịch bảo vệ (/student/schedule)",
        precondition = "\"HD KTPM 01\" đã công bố, có 5 thành viên và 7 sinh viên")
class XemLichSinhVienIntegrationTest {

    private static final String FN_VIEW = "Xem lịch phản biện và bảo vệ";

    private static final String PRE_COUNCIL = "\"HD KTPM 01\" (Học kỳ 1 năm học 2026-2027) đã công bố, gồm Chủ tịch \"TS. Lê Hoàng Nam\", "
            + "Thư ký \"Nguyễn Kỹ thuật phần mềm\", Ủy viên \"Lê Văn Khoa\", \"ThS. Hoàng Thị Yến\", \"ThS. Lý Thị Thanh Thảo\"";

    private static final String CHAIR = "TS. Lê Hoàng Nam";
    private static final String SECRETARY = "Nguyễn Kỹ thuật phần mềm";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;

    // ================================================================ Chức năng

    @Test
    @IntegrationTestCase(id = "ITC203", function = FN_VIEW,
            description = "Kiểm tra xem lịch khi đã có lịch phản biện với GVPB 1, GVPB 2 và ca bảo vệ chưa xếp",
            procedure = "1. Đăng nhập vai trò Sinh viên \"Nguyễn Hoàng An\" (2251190001).\n"
                    + "2. Gọi GET /student-schedule/my kèm mã học kỳ hiện tại.",
            expected = "1. HTTP 200, code = 1000; trả 3 lịch theo thứ tự: Phản biện 1, Phản biện 2, Bảo vệ đồ án.\n"
                    + "2. \"Phản biện 1\": đã xếp, ngày 20/11/2026, 08:00 – 08:45, địa điểm 302, Giảng viên phản biện 1 \"Nguyễn Kỹ thuật phần mềm\".\n"
                    + "3. \"Phản biện 2\": chưa xếp lịch, Giảng viên phản biện 2 \"TS. Lê Hoàng Nam\".\n"
                    + "4. \"Bảo vệ đồ án\": chưa xếp lịch, có đủ 5 thành viên hội đồng (Chủ tịch, Thư ký, 3 Ủy viên).",
            precondition = PRE_COUNCIL + "; sinh viên \"Nguyễn Hoàng An\" (2251190001) thuộc hội đồng, GVPB 1 \"Nguyễn Kỹ thuật phần mềm\" "
                    + "đã xếp lịch phản biện ngày 20/11/2026 08:00 – 08:45 tại 302, GVPB 2 \"Lê Hoàng Nam\" chưa xếp lịch; chưa có ca bảo vệ")
    void ITC203_reviewScheduledAndUnscheduled() throws Exception {
        Cookie an = cookieOfStudent("2251190001");
        JsonNode data = expect(mySchedule(an, currentSemesterId(an)), 200, 1000).path("data");

        assertThat(titles(data)).containsExactly("Phản biện 1", "Phản biện 2", "Bảo vệ đồ án");

        JsonNode r1 = data.get(0);
        assertThat(r1.path("type").asText()).isEqualTo("REVIEW");
        assertThat(r1.path("scheduled").asBoolean()).isTrue();
        assertThat(r1.path("date").asText()).isEqualTo("2026-11-20");
        assertThat(r1.path("startTime").asText()).isEqualTo("08:00");
        assertThat(r1.path("endTime").asText()).isEqualTo("08:45");
        assertThat(r1.path("location").asText()).isEqualTo("302");
        assertThat(participants(r1)).containsExactly("Giảng viên phản biện 1: " + SECRETARY);

        JsonNode r2 = data.get(1);
        assertThat(r2.path("scheduled").asBoolean()).isFalse();
        assertThat(r2.path("date").isNull()).isTrue();
        assertThat(participants(r2)).containsExactly("Giảng viên phản biện 2: " + CHAIR);

        JsonNode defense = data.get(2);
        assertThat(defense.path("type").asText()).isEqualTo("DEFENSE");
        assertThat(defense.path("scheduled").asBoolean()).isFalse();
        assertCouncilMembers(defense);
    }

    @Test
    @IntegrationTestCase(id = "ITC204", function = FN_VIEW,
            description = "Kiểm tra xem lịch khi đã được xếp ca bảo vệ trước hội đồng",
            procedure = "1. Đăng nhập vai trò Sinh viên \"SV3 Test Mới\" (99B14003).\n"
                    + "2. Gọi GET /student-schedule/my kèm mã học kỳ hiện tại.",
            expected = "1. HTTP 200, code = 1000; lịch đầu tiên là \"Bảo vệ đồ án\" (đã xếp).\n"
                    + "2. \"Bảo vệ đồ án\": ngày 21/11/2026, 09:30 – 10:15, địa điểm \"P.302 – Nhà C1\"; Chủ tịch hội đồng \"TS. Lê Hoàng Nam\", "
                    + "Thư ký hội đồng \"Nguyễn Kỹ thuật phần mềm\", 3 Ủy viên.\n"
                    + "3. \"Phản biện 1\" (GVPB \"ThS. Hoàng Thị Yến\") và \"Phản biện 2\" (GVPB \"Lê Văn Khoa\") chưa xếp lịch.",
            precondition = PRE_COUNCIL + "; sinh viên \"SV3 Test Mới\" (99B14003) đã được xếp ca bảo vệ ngày 21/11/2026 09:30 – 10:15 "
                    + "tại \"P.302 – Nhà C1\", 2 GVPB \"Hoàng Thị Yến\", \"Lê Văn Khoa\" chưa xếp lịch phản biện")
    void ITC204_defenseScheduled() throws Exception {
        Cookie sv3 = cookieOfStudent("99B14003");
        JsonNode data = expect(mySchedule(sv3, currentSemesterId(sv3)), 200, 1000).path("data");

        assertThat(titles(data)).containsExactly("Bảo vệ đồ án", "Phản biện 1", "Phản biện 2");
        JsonNode defense = data.get(0);
        assertThat(defense.path("scheduled").asBoolean()).isTrue();
        assertThat(defense.path("date").asText()).isEqualTo("2026-11-21");
        assertThat(defense.path("startTime").asText()).isEqualTo("09:30");
        assertThat(defense.path("endTime").asText()).isEqualTo("10:15");
        assertThat(defense.path("location").asText()).isEqualTo("P.302 – Nhà C1");
        assertCouncilMembers(defense);

        assertThat(data.get(1).path("scheduled").asBoolean()).isFalse();
        assertThat(participants(data.get(1))).containsExactly("Giảng viên phản biện 1: ThS. Hoàng Thị Yến");
        assertThat(data.get(2).path("scheduled").asBoolean()).isFalse();
        assertThat(participants(data.get(2))).containsExactly("Giảng viên phản biện 2: Lê Văn Khoa");
    }

    @Test
    @IntegrationTestCase(id = "ITC205", function = FN_VIEW,
            description = "Kiểm tra xem lịch khi chưa có lịch nào được xếp và không thấy lịch của sinh viên khác",
            procedure = "1. Đăng nhập vai trò Sinh viên \"Trần Minh Bảo\" (2251190002).\n"
                    + "2. Gọi GET /student-schedule/my kèm mã học kỳ hiện tại.",
            expected = "1. HTTP 200, code = 1000; trả 3 lịch \"Phản biện 1\" (GVPB \"Nguyễn Kỹ thuật phần mềm\"), "
                    + "\"Phản biện 2\" (GVPB \"TS. Lê Hoàng Nam\"), \"Bảo vệ đồ án\", cả 3 đều chưa xếp lịch.\n"
                    + "2. Không có lịch phản biện ngày 20/11/2026 tại 302 của sinh viên \"Nguyễn Hoàng An\".",
            precondition = PRE_COUNCIL + "; sinh viên \"Trần Minh Bảo\" (2251190002) thuộc hội đồng, GVPB 1 \"Nguyễn Kỹ thuật phần mềm\", "
                    + "GVPB 2 \"Lê Hoàng Nam\" chưa xếp lịch phản biện, chưa có ca bảo vệ")
    void ITC205_nothingScheduled_noOtherStudentData() throws Exception {
        Cookie bao = cookieOfStudent("2251190002");
        JsonNode data = expect(mySchedule(bao, currentSemesterId(bao)), 200, 1000).path("data");

        assertThat(titles(data)).containsExactly("Phản biện 1", "Phản biện 2", "Bảo vệ đồ án");
        for (JsonNode item : data) {
            assertThat(item.path("scheduled").asBoolean()).isFalse();
            assertThat(item.path("date").isNull()).isTrue();
            assertThat(item.path("location").isNull()).isTrue();
        }
        assertThat(participants(data.get(0))).containsExactly("Giảng viên phản biện 1: " + SECRETARY);
        assertThat(participants(data.get(1))).containsExactly("Giảng viên phản biện 2: " + CHAIR);
        assertThat(data.toString()).doesNotContain("2026-11-20");
    }

    @Test
    @IntegrationTestCase(id = "ITC206", function = FN_VIEW,
            description = "Kiểm tra xem lịch khi sinh viên chưa được gán vào hội đồng nào",
            procedure = "1. Đăng nhập vai trò Sinh viên chưa được gán vào hội đồng.\n"
                    + "2. Gọi GET /student-schedule/my kèm mã học kỳ hiện tại.",
            expected = "1. HTTP 200, code = 1000; danh sách lịch rỗng.",
            precondition = "Sinh viên \"Hà Dương\" (1026000001) đang hoạt động, chưa được gán vào hội đồng bảo vệ nào")
    void ITC206_notInCouncil_empty() throws Exception {
        Integer assigned = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM defense_assignment da "
                + "JOIN thesis_topic tp ON tp.id = da.thesis_topic_id JOIN student s ON s.id = tp.student_id "
                + "WHERE s.student_code = '1026000001'", Integer.class);
        assertThat(assigned).isZero();

        Cookie haDuong = cookieOfStudent("1026000001");
        JsonNode data = expect(mySchedule(haDuong, currentSemesterId(haDuong)), 200, 1000).path("data");
        assertThat(data.isArray()).isTrue();
        assertThat(data).isEmpty();
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-077", scenario = "Chưa đăng nhập gọi API lịch của sinh viên",
            roleSession = "Chưa đăng nhập (không có cookie phiên)", technique = Technique.EP,
            given = "Không gửi cookie đăng nhập",
            when = "GET /student-schedule/my",
            then = "HTTP 401, code = 2000, không có dữ liệu lịch")
    void TC_SEC_077_anonymous() throws Exception {
        JsonNode res = expect(mySchedule(null, null), 401, 2000);
        assertThat(res.has("data")).isFalse();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-078", scenario = "Giảng viên gọi API lịch của sinh viên",
            roleSession = "Giảng viên hướng dẫn (SUPERVISOR), đã đăng nhập", technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản Giảng viên hướng dẫn (không có role Sinh viên)",
            when = "GET /student-schedule/my bằng phiên Giảng viên",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\", không có dữ liệu lịch")
    void TC_SEC_078_supervisor_forbidden() throws Exception {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'SUPERVISOR' AND a.status = 1 AND NOT EXISTS (SELECT 1 FROM user_role s "
                + "WHERE s.user_id = a.id AND s.role_name = 'STUDENT') ORDER BY a.id LIMIT 1", Long.class);
        assertThat(ids).isNotEmpty();
        JsonNode res = expect(mySchedule(cookieOf(ids.get(0)), null), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(res.has("data")).isFalse();
    }

    // ================================================================ helpers

    private void assertCouncilMembers(JsonNode defense) {
        List<String> people = participants(defense);
        assertThat(people).hasSize(5);
        assertThat(people.get(0)).isEqualTo("Chủ tịch hội đồng: " + CHAIR);
        assertThat(people.get(1)).isEqualTo("Thư ký hội đồng: " + SECRETARY);
        assertThat(people.subList(2, 5)).allMatch(p -> p.startsWith("Ủy viên: "));
    }

    private List<String> titles(JsonNode data) {
        List<String> out = new ArrayList<>();
        data.forEach(i -> out.add(i.path("title").asText()));
        return out;
    }

    private List<String> participants(JsonNode item) {
        List<String> out = new ArrayList<>();
        item.path("participants").forEach(p -> out.add(p.path("role").asText() + ": " + p.path("fullName").asText()));
        return out;
    }

    private String currentSemesterId(Cookie cookie) throws Exception {
        JsonNode sem = expect(mockMvc.perform(get("/semester/current").cookie(cookie)).andReturn(), 200, 1000).path("data");
        String id = sem.path("publicId").asText();
        assertThat(id).isNotBlank();
        return id;
    }

    private MvcResult mySchedule(Cookie cookie, String semesterId) throws Exception {
        var req = get("/student-schedule/my");
        if (semesterId != null) req = req.param("semesterId", semesterId);
        if (cookie != null) req = req.cookie(cookie);
        return mockMvc.perform(req).andReturn();
    }

    private Cookie cookieOfStudent(String studentCode) {
        List<Long> ids = jdbcTemplate.queryForList("SELECT s.account_id FROM student s WHERE s.student_code = ?",
                Long.class, studentCode);
        assertThat(ids).as("Không có sinh viên " + studentCode).hasSize(1);
        return cookieOf(ids.get(0));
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
