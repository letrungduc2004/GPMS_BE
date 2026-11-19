package com.example.tlu_gpms_system.features.semester.controller;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationTemplateRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test B1 (xem rubric của học kỳ) của GET /semester/{id}/evaluation-template.
 * Rubric gán cho học kỳ theo khoảng học kỳ áp dụng (fromSemester / toSemester), không còn API đổi tay rubric (B2).
 * Mỗi test tự tạo tài khoản, rubric, học kỳ trong transaction của test và rollback khi xong.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SemesterEvaluationTemplateIntegrationTest {

    private static final EvaluationType TYPE = EvaluationType.EXAMINER;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private AuthenticationService authenticationService;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private EvaluationTemplateRepository templateRepository;
    @Autowired
    private SemesterRepository semesterRepository;

    // ===================== Dữ liệu test =====================

    // Ngày rất xa trong tương lai để không đụng học kỳ có sẵn trong DB
    private LocalDate baseDate() {
        return LocalDate.now().plusYears(60);
    }

    private Account createAccount(String roleName, String lastName) {
        Role role = roleRepository.findById(roleName).orElseThrow();
        Set<Role> roles = new HashSet<>();
        roles.add(role);
        return accountRepository.save(Account.builder()
                .email("it-" + UUID.randomUUID() + "@test.local")
                .firstName("Kiểm Thử")
                .lastName(lastName)
                .status(true)
                .roles(roles)
                .build());
    }

    private Cookie loginAs(Account account) {
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    // Học kỳ tương lai, chưa gán rubric nào
    private Semester createSemester(LocalDate start) {
        return semesterRepository.save(Semester.builder()
                .name("IT-SEMESTER-" + UUID.randomUUID())
                .startDate(start)
                .endDate(start.plusDays(120))
                .build());
    }

    // Rubric phản biện áp dụng từ fromSemester đến toSemester (toSemester null = chưa xác định kỳ kết thúc),
    // đồng thời gán rubric cho học kỳ fromSemester
    private EvaluationTemplate createExaminerTemplate(String name, Semester fromSemester, Semester toSemester, Account head) {
        EvaluationTemplate template = templateRepository.save(EvaluationTemplate.builder()
                .name(name)
                .type(TYPE)
                .fromSemester(fromSemester)
                .toSemester(toSemester)
                .createdBy(head)
                .updatedBy(head)
                .build());
        fromSemester.setExaminerTemplate(template);
        semesterRepository.save(fromSemester);
        return template;
    }

    private String url(Semester semester) {
        return "/semester/" + semester.getPublicId() + "/evaluation-template";
    }

    private JsonNode getData(Semester semester, Account account) throws Exception {
        String json = mockMvc.perform(get(url(semester)).cookie(loginAs(account)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(json).get("data");
    }

    // Field null có thể bị ẩn khỏi JSON hoặc trả null, cả 2 đều coi là "không có"
    private boolean isAbsent(JsonNode node, String field) {
        return node.path(field).isMissingNode() || node.get(field).isNull();
    }

    // ===================== B1 - Xem rubric của học kỳ =====================

    @Test
    @Transactional
    @DisplayName("B1 - Trưởng ngành xem: 200, đủ 3 loại phiếu theo thứ tự, có khoảng học kỳ, loại chưa có rubric để null")
    void getEvaluationTemplates_headOfMajor_return3Rows() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Semester semester = createSemester(baseDate());
        Semester toSemester = createSemester(baseDate().plusDays(200));
        EvaluationTemplate examiner = createExaminerTemplate("IT Phản biện", semester, toSemester, head);

        JsonNode data = getData(semester, head);
        assertThat(data).hasSize(3);
        assertThat(data.get(0).get("evaluationType").asText()).isEqualTo("ADVISOR");
        assertThat(data.get(1).get("evaluationType").asText()).isEqualTo("EXAMINER");
        assertThat(data.get(2).get("evaluationType").asText()).isEqualTo("COUNCIL");

        JsonNode row = data.get(1);
        assertThat(row.get("evaluationTypeName").asText()).isNotBlank();
        assertThat(row.get("templatePublicId").asText()).isEqualTo(examiner.getPublicId().toString());
        assertThat(row.get("templateName").asText()).isEqualTo("IT Phản biện");
        assertThat(row.get("fromSemester").get("publicId").asText()).isEqualTo(semester.getPublicId().toString());
        assertThat(row.get("fromSemester").get("name").asText()).isEqualTo(semester.getName());
        assertThat(row.get("toSemester").get("publicId").asText()).isEqualTo(toSemester.getPublicId().toString());
        assertThat(row.get("displayStatus").asText()).isEqualTo("SCHEDULED");
        assertThat(row.get("displayStatusName").asText()).isEqualTo("Sắp áp dụng");
        assertThat(row.has("canChange")).isFalse();

        // Loại chưa có rubric: các field rubric không có giá trị
        JsonNode empty = data.get(0);
        assertThat(isAbsent(empty, "templatePublicId")).isTrue();
        assertThat(isAbsent(empty, "fromSemester")).isTrue();
        assertThat(isAbsent(empty, "displayStatus")).isTrue();
    }

    @Test
    @Transactional
    @DisplayName("B1 - Rubric chưa xác định kỳ kết thúc: toSemester = null")
    void getEvaluationTemplates_openEnded_toSemesterNull() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Semester semester = createSemester(baseDate());
        createExaminerTemplate("IT Phản biện", semester, null, head);

        JsonNode row = getData(semester, head).get(1);
        assertThat(row.get("fromSemester").get("publicId").asText()).isEqualTo(semester.getPublicId().toString());
        assertThat(isAbsent(row, "toSemester")).isTrue();
    }

    @Test
    @Transactional
    @DisplayName("B1 - Học kỳ không có rubric nào: 200, cả 3 dòng đều không có rubric")
    void getEvaluationTemplates_noTemplate_return3EmptyRows() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Semester semester = createSemester(baseDate());

        JsonNode data = getData(semester, head);
        assertThat(data).hasSize(3);
        for (JsonNode row : data) {
            assertThat(isAbsent(row, "templatePublicId")).isTrue();
        }
    }

    @Test
    @Transactional
    @DisplayName("B1 - Học kỳ không tồn tại: 404 SEMESTER_NOT_FOUND")
    void getEvaluationTemplates_semesterNotFound_return404() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");

        mockMvc.perform(get("/semester/" + UUID.randomUUID() + "/evaluation-template").cookie(loginAs(head)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(4041));
    }

    @Test
    @Transactional
    @DisplayName("B1 - Sinh viên xem: 403")
    void getEvaluationTemplates_student_return403() throws Exception {
        Account student = createAccount("STUDENT", "Sinh Viên");
        Semester semester = createSemester(baseDate());

        mockMvc.perform(get(url(semester)).cookie(loginAs(student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
    }

    @Test
    @DisplayName("B1 - Chưa đăng nhập: 401")
    void getEvaluationTemplates_noToken_return401() throws Exception {
        mockMvc.perform(get("/semester/" + UUID.randomUUID() + "/evaluation-template"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }
}
