package com.example.tlu_gpms_system.features.semester.controller;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.EvaluationSheetService;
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
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test B1 (xem rubric của học kỳ) và B2 (đổi tay rubric của học kỳ) của /semester/{id}/evaluation-template.
 * Mỗi test tự tạo tài khoản, rubric, học kỳ trong transaction của test và rollback khi xong.
 * Tình huống "học kỳ đã có phiếu chấm" giả lập bằng cách stub EvaluationSheetService.existsBySemesterAndType
 * (tạo phiếu chấm thật cần đề tài, giảng viên... không thuộc phạm vi test này).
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

    @SpyBean
    private EvaluationSheetService evaluationSheetService;

    // ===================== Dữ liệu test =====================

    // Ngày rất xa trong tương lai để không đụng rubric có sẵn trong DB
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

    private EvaluationTemplate createTemplate(String name, EvaluationType type, LocalDate effectiveFrom, Account head) {
        return templateRepository.save(EvaluationTemplate.builder()
                .name(name)
                .type(type)
                .effectiveFrom(effectiveFrom)
                .createdBy(head)
                .updatedBy(head)
                .build());
    }

    // Học kỳ chỉ có rubric phản biện, 2 loại còn lại chưa có
    private Semester createSemester(EvaluationTemplate examinerTemplate) {
        return semesterRepository.save(Semester.builder()
                .name("IT-SEMESTER-" + UUID.randomUUID())
                .startDate(baseDate().plusDays(10))
                .endDate(baseDate().plusDays(150))
                .examinerTemplate(examinerTemplate)
                .build());
    }

    private String body(EvaluationType type, UUID templatePublicId) throws Exception {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("evaluationType", type);
        map.put("templatePublicId", templatePublicId);
        return objectMapper.writeValueAsString(map);
    }

    private String url(Semester semester) {
        return "/semester/" + semester.getPublicId() + "/evaluation-template";
    }

    // ===================== B1 - Xem rubric của học kỳ =====================

    @Test
    @Transactional
    @DisplayName("B1 - Trưởng ngành xem: 200, đủ 3 loại phiếu theo thứ tự, loại chưa có rubric để null, canChange = true")
    void getEvaluationTemplates_headOfMajor_return3Rows() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate examiner = createTemplate("IT Phản biện", TYPE, baseDate(), head);
        Semester semester = createSemester(examiner);

        String json = mockMvc.perform(get(url(semester)).cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode data = objectMapper.readTree(json).get("data");
        assertThat(data).hasSize(3);
        assertThat(data.get(0).get("evaluationType").asText()).isEqualTo("ADVISOR");
        assertThat(data.get(1).get("evaluationType").asText()).isEqualTo("EXAMINER");
        assertThat(data.get(2).get("evaluationType").asText()).isEqualTo("COUNCIL");

        JsonNode row = data.get(1);
        assertThat(row.get("templatePublicId").asText()).isEqualTo(examiner.getPublicId().toString());
        assertThat(row.get("templateName").asText()).isEqualTo("IT Phản biện");
        assertThat(row.get("displayStatus").asText()).isEqualTo("SCHEDULED");
        assertThat(row.get("displayStatusName").asText()).isEqualTo("Sắp áp dụng");
        assertThat(row.get("canChange").asBoolean()).isTrue();

        assertThat(data.get(0).get("templatePublicId").isNull()).isTrue();
        assertThat(data.get(0).get("displayStatus").isNull()).isTrue();
        assertThat(data.get(0).get("canChange").asBoolean()).isTrue();
    }

    @Test
    @Transactional
    @DisplayName("B1 - Học kỳ đã có phiếu phản biện: canChange của EXAMINER = false, loại khác vẫn true")
    void getEvaluationTemplates_hasSheets_canChangeFalse() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Semester semester = createSemester(createTemplate("IT Phản biện", TYPE, baseDate(), head));
        doReturn(true).when(evaluationSheetService).existsBySemesterAndType(eq(semester.getId()), eq(TYPE));

        String json = mockMvc.perform(get(url(semester)).cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode data = objectMapper.readTree(json).get("data");
        assertThat(data.get(1).get("canChange").asBoolean()).isFalse();
        assertThat(data.get(0).get("canChange").asBoolean()).isTrue();
        assertThat(data.get(2).get("canChange").asBoolean()).isTrue();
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
        Semester semester = createSemester(null);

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

    // ===================== B2 - Đổi tay rubric của học kỳ =====================

    @Test
    @Transactional
    @DisplayName("B2 - Đổi sang rubric đã áp dụng cùng loại: 200, học kỳ trỏ tới rubric mới")
    void changeEvaluationTemplate_valid_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate oldTemplate = createTemplate("IT Phản biện cũ", TYPE, baseDate(), head);
        EvaluationTemplate newTemplate = createTemplate("IT Phản biện mới", TYPE, baseDate().plusDays(30), head);
        Semester semester = createSemester(oldTemplate);

        mockMvc.perform(put(url(semester)).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(TYPE, newTemplate.getPublicId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật thành công"));

        Semester reloaded = semesterRepository.findById(semester.getId()).orElseThrow();
        assertThat(reloaded.getExaminerTemplate().getId()).isEqualTo(newTemplate.getId());
    }

    @Test
    @Transactional
    @DisplayName("B2 - Gán rubric cho loại học kỳ chưa có (Hội đồng): 200")
    void changeEvaluationTemplate_emptyType_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate council = createTemplate("IT Hội đồng", EvaluationType.COUNCIL, baseDate(), head);
        Semester semester = createSemester(null);

        mockMvc.perform(put(url(semester)).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(EvaluationType.COUNCIL, council.getPublicId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        Semester reloaded = semesterRepository.findById(semester.getId()).orElseThrow();
        assertThat(reloaded.getCouncilTemplate().getId()).isEqualTo(council.getId());
    }

    @Test
    @Transactional
    @DisplayName("B2 - Học kỳ đã có phiếu loại này: 409 SEMESTER_TEMPLATE_LOCKED, rubric giữ nguyên")
    void changeEvaluationTemplate_hasSheets_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate oldTemplate = createTemplate("IT Phản biện cũ", TYPE, baseDate(), head);
        EvaluationTemplate newTemplate = createTemplate("IT Phản biện mới", TYPE, baseDate().plusDays(30), head);
        Semester semester = createSemester(oldTemplate);
        doReturn(true).when(evaluationSheetService).existsBySemesterAndType(eq(semester.getId()), eq(TYPE));

        mockMvc.perform(put(url(semester)).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(TYPE, newTemplate.getPublicId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3111));

        Semester reloaded = semesterRepository.findById(semester.getId()).orElseThrow();
        assertThat(reloaded.getExaminerTemplate().getId()).isEqualTo(oldTemplate.getId());
    }

    @Test
    @Transactional
    @DisplayName("B2 - Rubric khác loại phiếu: 400 EVALUATION_TEMPLATE_TYPE_MISMATCH")
    void changeEvaluationTemplate_typeMismatch_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate advisor = createTemplate("IT Hướng dẫn", EvaluationType.ADVISOR, baseDate(), head);
        Semester semester = createSemester(null);

        mockMvc.perform(put(url(semester)).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(TYPE, advisor.getPublicId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3112));
    }

    @Test
    @Transactional
    @DisplayName("B2 - Rubric Nháp: 400 EVALUATION_TEMPLATE_NOT_APPLIED")
    void changeEvaluationTemplate_draft_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate draft = createTemplate("IT Nháp", TYPE, null, head);
        Semester semester = createSemester(null);

        mockMvc.perform(put(url(semester)).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(TYPE, draft.getPublicId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3114));
    }

    @Test
    @Transactional
    @DisplayName("B2 - Rubric không tồn tại: 404 EVALUATION_TEMPLATE_NOT_FOUND")
    void changeEvaluationTemplate_templateNotFound_return404() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Semester semester = createSemester(null);

        mockMvc.perform(put(url(semester)).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(TYPE, UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3101));
    }

    @Test
    @Transactional
    @DisplayName("B2 - Học kỳ không tồn tại: 404 SEMESTER_NOT_FOUND")
    void changeEvaluationTemplate_semesterNotFound_return404() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate template = createTemplate("IT Phản biện", TYPE, baseDate(), head);

        mockMvc.perform(put("/semester/" + UUID.randomUUID() + "/evaluation-template").cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(TYPE, template.getPublicId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(4041));
    }

    @Test
    @Transactional
    @DisplayName("B2 - Thiếu loại phiếu và rubric: 400 mã 4000")
    void changeEvaluationTemplate_missingFields_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Semester semester = createSemester(null);

        mockMvc.perform(put(url(semester)).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000));
    }

    @Test
    @Transactional
    @DisplayName("B2 - Sinh viên đổi rubric: 403, rubric giữ nguyên")
    void changeEvaluationTemplate_student_return403() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Account student = createAccount("STUDENT", "Sinh Viên");
        EvaluationTemplate oldTemplate = createTemplate("IT Phản biện cũ", TYPE, baseDate(), head);
        EvaluationTemplate newTemplate = createTemplate("IT Phản biện mới", TYPE, baseDate().plusDays(30), head);
        Semester semester = createSemester(oldTemplate);

        mockMvc.perform(put(url(semester)).cookie(loginAs(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(TYPE, newTemplate.getPublicId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        Semester reloaded = semesterRepository.findById(semester.getId()).orElseThrow();
        assertThat(reloaded.getExaminerTemplate().getId()).isEqualTo(oldTemplate.getId());
    }
}
