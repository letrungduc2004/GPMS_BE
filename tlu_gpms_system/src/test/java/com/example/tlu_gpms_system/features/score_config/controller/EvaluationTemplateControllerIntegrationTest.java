package com.example.tlu_gpms_system.features.score_config.controller;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaGroupRepository;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaRepository;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test A1 (danh sách), A2 (chi tiết), A3 (tạo), A4 (nhân bản), A5 (lưu cây), A6 (xóa),
 * A7 (xem trước), A8 (áp dụng), A9 (đổi ngày), A10 (hủy áp dụng) của /evaluation-template.
 * Mỗi test tự tạo tài khoản, rubric, học kỳ trong transaction của test và rollback khi xong.
 * Danh sách A1 có thể lẫn rubric có sẵn trong DB nên chỉ kiểm tra các rubric do test tạo (lọc theo publicId).
 */
@SpringBootTest
@AutoConfigureMockMvc
class EvaluationTemplateControllerIntegrationTest {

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
    private EvaluationCriteriaGroupRepository groupRepository;
    @Autowired
    private EvaluationCriteriaRepository criteriaRepository;
    @Autowired
    private SemesterRepository semesterRepository;

    // ===================== Dữ liệu test =====================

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

    private EvaluationTemplate createTemplate(String name, LocalDate effectiveFrom, Account updatedBy) {
        return templateRepository.save(EvaluationTemplate.builder()
                .name(name)
                .type(TYPE)
                .effectiveFrom(effectiveFrom)
                .createdBy(updatedBy)
                .updatedBy(updatedBy)
                .build());
    }

    private EvaluationCriteriaGroup createGroup(EvaluationTemplate template, int order, String name) {
        return groupRepository.save(EvaluationCriteriaGroup.builder()
                .template(template)
                .displayOrder(order)
                .name(name)
                .build());
    }

    private EvaluationCriteria createCriteria(EvaluationCriteriaGroup group, int order, String name, String weight) {
        return criteriaRepository.save(EvaluationCriteria.builder()
                .criteriaGroup(group)
                .displayOrder(order)
                .name(name)
                .weight(new BigDecimal(weight))
                .build());
    }

    // Nháp hợp lệ: 2 nhóm, 60% + 25% + 15% = 100%
    private EvaluationTemplate createValidDraft(Account head) {
        EvaluationTemplate template = createTemplate("IT Nháp hợp lệ", null, head);
        EvaluationCriteriaGroup g1 = createGroup(template, 1, "Nội dung");
        createCriteria(g1, 1, "Kết quả thực hiện", "60.00");
        EvaluationCriteriaGroup g2 = createGroup(template, 2, "Trình bày");
        createCriteria(g2, 1, "Báo cáo", "25.00");
        createCriteria(g2, 2, "Thuyết trình", "15.00");
        return template;
    }

    // Nháp chưa hợp lệ: nhóm 1 có 90%, nhóm 2 chưa có tiêu chí
    private EvaluationTemplate createInvalidDraft(Account head) {
        EvaluationTemplate template = createTemplate("IT Nháp thiếu", null, head);
        EvaluationCriteriaGroup g1 = createGroup(template, 1, "Nội dung");
        createCriteria(g1, 1, "Kết quả thực hiện", "90.00");
        createGroup(template, 2, "Nhóm trống");
        return template;
    }

    // Rubric đang áp dụng (từ 30 ngày trước), có 1 học kỳ trỏ tới
    private EvaluationTemplate createActiveWithSemester(Account head) {
        EvaluationTemplate template = createTemplate("IT Đang áp dụng", LocalDate.now().minusDays(30), head);
        EvaluationCriteriaGroup g1 = createGroup(template, 1, "Toàn bộ");
        createCriteria(g1, 1, "Tổng hợp", "100.00");
        semesterRepository.save(Semester.builder()
                .name("IT-SEMESTER-" + UUID.randomUUID())
                .startDate(LocalDate.now().minusDays(20))
                .endDate(LocalDate.now().plusDays(100))
                .examinerTemplate(template)
                .build());
        return template;
    }

    private JsonNode findByPublicId(JsonNode array, UUID publicId) {
        for (JsonNode node : array) {
            if (publicId.toString().equals(node.get("publicId").asText())) {
                return node;
            }
        }
        return null;
    }

    private int indexOf(JsonNode array, UUID publicId) {
        for (int i = 0; i < array.size(); i++) {
            if (publicId.toString().equals(array.get(i).get("publicId").asText())) {
                return i;
            }
        }
        return -1;
    }

    // ===================== A1 - Danh sách =====================

    @Test
    @Transactional
    @DisplayName("A1 - Trưởng ngành lấy danh sách: 200, Nháp đứng trước, đủ số liệu tổng hợp")
    void getAll_headOfMajor_return200WithSummary() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate valid = createValidDraft(head);
        EvaluationTemplate invalid = createInvalidDraft(head);
        EvaluationTemplate active = createActiveWithSemester(head);

        String body = mockMvc.perform(get("/evaluation-template").param("type", TYPE.name()).cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data").isArray())
                // Đọc body theo UTF-8: mặc định MockMvc dùng ISO-8859-1 khi header không ghi charset
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        JsonNode data = objectMapper.readTree(body).get("data");

        JsonNode validNode = findByPublicId(data, valid.getPublicId());
        assertThat(validNode).isNotNull();
        assertThat(validNode.get("displayStatus").asText()).isEqualTo("DRAFT");
        assertThat(validNode.get("totalWeight").decimalValue()).isEqualByComparingTo("100");
        assertThat(validNode.get("criteriaCount").asInt()).isEqualTo(3);
        assertThat(validNode.get("isValid").asBoolean()).isTrue();
        assertThat(validNode.get("canDelete").asBoolean()).isTrue();
        assertThat(validNode.get("semesterCount").asLong()).isZero();
        assertThat(validNode.get("sheetCount").asLong()).isZero();
        assertThat(validNode.get("updatedByName").asText()).isEqualTo("Kiểm Thử Trưởng Ngành");

        JsonNode invalidNode = findByPublicId(data, invalid.getPublicId());
        assertThat(invalidNode).isNotNull();
        assertThat(invalidNode.get("totalWeight").decimalValue()).isEqualByComparingTo("90");
        assertThat(invalidNode.get("isValid").asBoolean()).isFalse();

        JsonNode activeNode = findByPublicId(data, active.getPublicId());
        assertThat(activeNode).isNotNull();
        assertThat(activeNode.get("displayStatus").asText()).isEqualTo("ACTIVE");
        assertThat(activeNode.get("displayStatusName").asText()).isEqualTo("Đang áp dụng");
        assertThat(activeNode.get("semesterCount").asLong()).isEqualTo(1);
        assertThat(activeNode.get("canDelete").asBoolean()).isFalse();

        // Nháp luôn đứng trước rubric đã áp dụng
        assertThat(indexOf(data, valid.getPublicId())).isLessThan(indexOf(data, active.getPublicId()));
        assertThat(indexOf(data, invalid.getPublicId())).isLessThan(indexOf(data, active.getPublicId()));
    }

    @Test
    @Transactional
    @DisplayName("A1 - type không hợp lệ: 400, code 1006")
    void getAll_invalidType_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");

        mockMvc.perform(get("/evaluation-template").param("type", "ABC").cookie(loginAs(head)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1006));
    }

    @Test
    @Transactional
    @DisplayName("A1 - Sinh viên gọi: 403, code 2001")
    void getAll_student_return403() throws Exception {
        Account student = createAccount("STUDENT", "Sinh Viên");

        mockMvc.perform(get("/evaluation-template").param("type", TYPE.name()).cookie(loginAs(student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
    }

    @Test
    @Transactional
    @DisplayName("A1 - Chưa đăng nhập: 401, code 2000")
    void getAll_noToken_return401() throws Exception {
        mockMvc.perform(get("/evaluation-template").param("type", TYPE.name()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    // ===================== A2 - Chi tiết =====================

    @Test
    @Transactional
    @DisplayName("A2 - Nháp hợp lệ: 200, cây nhóm / tiêu chí đúng thứ tự, áp dụng được")
    void getDetail_validDraft_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate valid = createValidDraft(head);

        mockMvc.perform(get("/evaluation-template/{publicId}", valid.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.publicId").value(valid.getPublicId().toString()))
                .andExpect(jsonPath("$.data.type").value(TYPE.name()))
                .andExpect(jsonPath("$.data.displayStatus").value("DRAFT"))
                .andExpect(jsonPath("$.data.version").value(0))
                .andExpect(jsonPath("$.data.totalWeight").value(100.0))
                .andExpect(jsonPath("$.data.criteriaCount").value(3))
                .andExpect(jsonPath("$.data.canEdit").value(true))
                .andExpect(jsonPath("$.data.canApply").value(true))
                .andExpect(jsonPath("$.data.applyBlockedReason").value(nullValue()))
                .andExpect(jsonPath("$.data.canChangeEffectiveFrom").value(false))
                .andExpect(jsonPath("$.data.canCancelApply").value(false))
                .andExpect(jsonPath("$.data.canDelete").value(true))
                .andExpect(jsonPath("$.data.createdByName").value("Kiểm Thử Trưởng Ngành"))
                .andExpect(jsonPath("$.data.groups.length()").value(2))
                .andExpect(jsonPath("$.data.groups[0].name").value("Nội dung"))
                .andExpect(jsonPath("$.data.groups[0].totalWeight").value(60.0))
                .andExpect(jsonPath("$.data.groups[0].maxScore").value(6.0))
                .andExpect(jsonPath("$.data.groups[1].name").value("Trình bày"))
                .andExpect(jsonPath("$.data.groups[1].totalWeight").value(40.0))
                .andExpect(jsonPath("$.data.groups[1].criteria.length()").value(2))
                .andExpect(jsonPath("$.data.groups[1].criteria[0].name").value("Báo cáo"))
                .andExpect(jsonPath("$.data.groups[1].criteria[0].maxScore").value(2.5))
                .andExpect(jsonPath("$.data.groups[1].criteria[1].name").value("Thuyết trình"))
                .andExpect(jsonPath("$.data.groups[1].criteria[1].maxScore").value(1.5));
    }

    @Test
    @Transactional
    @DisplayName("A2 - Nháp có nhóm trống: canApply = false, trả lý do")
    void getDetail_draftWithEmptyGroup_returnBlockedReason() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate invalid = createInvalidDraft(head);

        mockMvc.perform(get("/evaluation-template/{publicId}", invalid.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canEdit").value(true))
                .andExpect(jsonPath("$.data.canApply").value(false))
                .andExpect(jsonPath("$.data.applyBlockedReason").value("Nhóm \"Nhóm trống\" chưa có tiêu chí"))
                .andExpect(jsonPath("$.data.groups[1].criteria.length()").value(0))
                .andExpect(jsonPath("$.data.groups[1].totalWeight").value(0));
    }

    @Test
    @Transactional
    @DisplayName("A2 - Rubric đang áp dụng: chỉ đọc, đếm đúng số học kỳ")
    void getDetail_active_returnReadOnlyFlags() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate active = createActiveWithSemester(head);

        mockMvc.perform(get("/evaluation-template/{publicId}", active.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.effectiveFrom").value(
                        LocalDate.now().minusDays(30).format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy"))))
                .andExpect(jsonPath("$.data.semesterCount").value(1))
                .andExpect(jsonPath("$.data.sheetCount").value(0))
                .andExpect(jsonPath("$.data.canEdit").value(false))
                .andExpect(jsonPath("$.data.canApply").value(false))
                .andExpect(jsonPath("$.data.applyBlockedReason").value(nullValue()))
                .andExpect(jsonPath("$.data.canChangeEffectiveFrom").value(false))
                .andExpect(jsonPath("$.data.canCancelApply").value(false))
                .andExpect(jsonPath("$.data.canDelete").value(false));
    }

    @Test
    @Transactional
    @DisplayName("A2 - publicId không tồn tại: 404, code 3101")
    void getDetail_notFound_return404() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");

        mockMvc.perform(get("/evaluation-template/{publicId}", UUID.randomUUID()).cookie(loginAs(head)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3101));
    }

    @Test
    @Transactional
    @DisplayName("A2 - publicId sai định dạng UUID: 400, code 1006")
    void getDetail_invalidUuid_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");

        mockMvc.perform(get("/evaluation-template/{publicId}", "khong-phai-uuid").cookie(loginAs(head)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1006));
    }

    // ===================== Hàm phụ cho A3 - A6 =====================

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private Map<String, Object> groupBody(UUID publicId, String name, List<Map<String, Object>> criteria) {
        Map<String, Object> group = new LinkedHashMap<>();
        group.put("publicId", publicId);
        group.put("name", name);
        group.put("criteria", criteria);
        return group;
    }

    private Map<String, Object> criteriaBody(UUID publicId, String name, String weight) {
        Map<String, Object> criteria = new LinkedHashMap<>();
        criteria.put("publicId", publicId);
        criteria.put("name", name);
        criteria.put("weight", new BigDecimal(weight));
        return criteria;
    }

    private Map<String, Object> updateBody(String name, long version, List<Map<String, Object>> groups) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("version", version);
        body.put("groups", groups);
        return body;
    }

    // ===================== A3 - Tạo =====================

    @Test
    @Transactional
    @DisplayName("A3 - Tạo rubric: 200, trả publicId, rubric Nháp, tên đã chuẩn hóa")
    void create_headOfMajor_return200AndDraft() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");

        String body = mockMvc.perform(post("/evaluation-template").cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", TYPE.name(), "name", "  IT   Rubric mới  "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thêm mới thành công"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        UUID publicId = UUID.fromString(objectMapper.readTree(body).get("data").asText());
        EvaluationTemplate saved = templateRepository.findByPublicId(publicId).orElseThrow();
        assertThat(saved.getName()).isEqualTo("IT Rubric mới");
        assertThat(saved.getType()).isEqualTo(TYPE);
        assertThat(saved.getEffectiveFrom()).isNull();
        assertThat(saved.getCreatedBy().getId()).isEqualTo(head.getId());
        assertThat(saved.getUpdatedBy().getId()).isEqualTo(head.getId());
    }

    @Test
    @Transactional
    @DisplayName("A3 - Tên rỗng: 400, code 4000")
    void create_blankName_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");

        mockMvc.perform(post("/evaluation-template").cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", TYPE.name(), "name", "   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000));
    }

    @Test
    @Transactional
    @DisplayName("A3 - Sinh viên tạo rubric: 403, code 2001")
    void create_student_return403() throws Exception {
        Account student = createAccount("STUDENT", "Sinh Viên");

        mockMvc.perform(post("/evaluation-template").cookie(loginAs(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", TYPE.name(), "name", "IT Rubric"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
    }

    // ===================== A4 - Nhân bản =====================

    @Test
    @Transactional
    @DisplayName("A4 - Nhân bản rubric đang áp dụng: rubric Nháp mới, chép đủ cây, không kèm học kỳ")
    void clone_active_return200AndCopyTree() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate active = createActiveWithSemester(head);

        String body = mockMvc.perform(post("/evaluation-template/{publicId}/clone", active.getPublicId())
                        .cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        UUID copyId = UUID.fromString(objectMapper.readTree(body).get("data").asText());
        assertThat(copyId).isNotEqualTo(active.getPublicId());

        mockMvc.perform(get("/evaluation-template/{publicId}", copyId).cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("IT Đang áp dụng (bản sao)"))
                .andExpect(jsonPath("$.data.type").value(TYPE.name()))
                .andExpect(jsonPath("$.data.displayStatus").value("DRAFT"))
                .andExpect(jsonPath("$.data.semesterCount").value(0))
                .andExpect(jsonPath("$.data.groups.length()").value(1))
                .andExpect(jsonPath("$.data.groups[0].name").value("Toàn bộ"))
                .andExpect(jsonPath("$.data.groups[0].criteria.length()").value(1))
                .andExpect(jsonPath("$.data.groups[0].criteria[0].name").value("Tổng hợp"))
                .andExpect(jsonPath("$.data.groups[0].criteria[0].weight").value(100.0));
    }

    @Test
    @Transactional
    @DisplayName("A4 - Nhân bản rubric không tồn tại: 404, code 3101")
    void clone_notFound_return404() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");

        mockMvc.perform(post("/evaluation-template/{publicId}/clone", UUID.randomUUID()).cookie(loginAs(head)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3101));
    }

    // ===================== A5 - Lưu cây =====================

    @Test
    @Transactional
    @DisplayName("A5 - Đổi thứ tự, chuyển nhóm, thêm, xóa nhóm / tiêu chí: 200, cây đúng, version tăng")
    void update_reorderAddRemove_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate template = createTemplate("IT Nháp sửa", null, head);
        EvaluationCriteriaGroup g1 = createGroup(template, 1, "Nội dung");
        EvaluationCriteria c1 = createCriteria(g1, 1, "Kết quả thực hiện", "60.00");
        EvaluationCriteriaGroup g2 = createGroup(template, 2, "Trình bày");
        createCriteria(g2, 1, "Báo cáo", "25.00");
        EvaluationCriteria c3 = createCriteria(g2, 2, "Thuyết trình", "15.00");

        // Bỏ nhóm "Nội dung" và tiêu chí "Báo cáo"; "Kết quả thực hiện" chuyển sang nhóm "Trình bày"; thêm nhóm mới
        Map<String, Object> request = updateBody("  IT   Nháp đã sửa ", 0, List.of(
                groupBody(g2.getPublicId(), "Trình bày mới", List.of(
                        criteriaBody(c3.getPublicId(), "Thuyết trình", "15.00"),
                        criteriaBody(c1.getPublicId(), "Kết quả thực hiện", "60.00"))),
                groupBody(null, "Nhóm mới", List.of(
                        criteriaBody(null, "Tiêu chí mới", "25.00")))));

        mockMvc.perform(put("/evaluation-template/{publicId}", template.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật thành công"));

        mockMvc.perform(get("/evaluation-template/{publicId}", template.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("IT Nháp đã sửa"))
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.totalWeight").value(100.0))
                .andExpect(jsonPath("$.data.groups.length()").value(2))
                .andExpect(jsonPath("$.data.groups[0].publicId").value(g2.getPublicId().toString()))
                .andExpect(jsonPath("$.data.groups[0].name").value("Trình bày mới"))
                .andExpect(jsonPath("$.data.groups[0].criteria.length()").value(2))
                .andExpect(jsonPath("$.data.groups[0].criteria[0].publicId").value(c3.getPublicId().toString()))
                .andExpect(jsonPath("$.data.groups[0].criteria[1].publicId").value(c1.getPublicId().toString()))
                .andExpect(jsonPath("$.data.groups[1].name").value("Nhóm mới"))
                .andExpect(jsonPath("$.data.groups[1].criteria[0].name").value("Tiêu chí mới"));

        assertThat(groupRepository.findByTemplateIdOrderByDisplayOrderAsc(template.getId()))
                .extracting(EvaluationCriteriaGroup::getDisplayOrder)
                .containsExactly(1, 2);
        assertThat(criteriaRepository.findByTemplateId(template.getId())).hasSize(3);
    }

    @Test
    @Transactional
    @DisplayName("A5 - Được lưu khi tổng trọng số chưa đủ 100%: 200")
    void update_totalNot100_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate template = createTemplate("IT Nháp", null, head);

        mockMvc.perform(put("/evaluation-template/{publicId}", template.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateBody("IT Nháp", 0, List.of(
                                groupBody(null, "Nhóm 1", List.of(criteriaBody(null, "Tiêu chí 1", "30.00"))),
                                groupBody(null, "Nhóm trống", List.of()))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));
    }

    @Test
    @Transactional
    @DisplayName("A5 - version cũ (người khác đã lưu): 409, code 3109")
    void update_versionMismatch_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate template = createValidDraft(head);

        mockMvc.perform(put("/evaluation-template/{publicId}", template.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateBody("IT Nháp", 5, List.of()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3109));
    }

    @Test
    @Transactional
    @DisplayName("A5 - Sửa rubric đang áp dụng: 409, code 3102")
    void update_active_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate active = createActiveWithSemester(head);

        mockMvc.perform(put("/evaluation-template/{publicId}", active.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateBody("IT Đang áp dụng", 0, List.of()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3102));
    }

    @Test
    @Transactional
    @DisplayName("A5 - Gửi publicId nhóm không thuộc rubric: 400, code 3113")
    void update_foreignGroup_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate template = createValidDraft(head);

        mockMvc.perform(put("/evaluation-template/{publicId}", template.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateBody("IT Nháp", 0, List.of(
                                groupBody(UUID.randomUUID(), "Nhóm lạ", List.of()))))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3113));
    }

    @Test
    @Transactional
    @DisplayName("A5 - Thiếu version: 400, code 4000")
    void update_missingVersion_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate template = createValidDraft(head);

        mockMvc.perform(put("/evaluation-template/{publicId}", template.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "IT Nháp", "groups", List.of()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000));
    }

    // ===================== A6 - Xóa =====================

    @Test
    @Transactional
    @DisplayName("A6 - Xóa rubric Nháp: 200, xóa cả nhóm / tiêu chí")
    void delete_draft_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate template = createValidDraft(head);
        Long templateId = template.getId();

        mockMvc.perform(delete("/evaluation-template/{publicId}", template.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xóa thành công"));

        assertThat(templateRepository.findByPublicId(template.getPublicId())).isEmpty();
        assertThat(groupRepository.findByTemplateIdOrderByDisplayOrderAsc(templateId)).isEmpty();
        assertThat(criteriaRepository.findByTemplateId(templateId)).isEmpty();
    }

    @Test
    @Transactional
    @DisplayName("A6 - Xóa rubric đang áp dụng: 409, code 3107")
    void delete_active_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate active = createActiveWithSemester(head);

        mockMvc.perform(delete("/evaluation-template/{publicId}", active.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3107));
    }

    @Test
    @Transactional
    @DisplayName("A6 - Sinh viên xóa rubric: 403, code 2001")
    void delete_student_return403() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Account student = createAccount("STUDENT", "Sinh Viên");
        EvaluationTemplate template = createValidDraft(head);

        mockMvc.perform(delete("/evaluation-template/{publicId}", template.getPublicId()).cookie(loginAs(student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
    }

    // ===================== Hàm phụ cho A7 - A10 =====================

    private static final java.time.format.DateTimeFormatter DMY = java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy");

    /**
     * Ngày gốc ở xa trong tương lai, sau mọi rubric cùng loại đã có trong DB,
     * để rubric do test tạo luôn là mới nhất và không có học kỳ thật nào bắt đầu sau ngày này.
     */
    private LocalDate baseDate() {
        LocalDate latest = templateRepository.findFirstByTypeAndEffectiveFromIsNotNullOrderByEffectiveFromDesc(TYPE)
                .map(EvaluationTemplate::getEffectiveFrom)
                .orElse(LocalDate.now());
        LocalDate from = latest.isAfter(LocalDate.now()) ? latest : LocalDate.now();
        return from.plusDays(1000);
    }

    // Rubric đã áp dụng hợp lệ (100%) từ ngày effectiveFrom
    private EvaluationTemplate createApplied(String name, LocalDate effectiveFrom, Account head) {
        EvaluationTemplate template = createTemplate(name, effectiveFrom, head);
        EvaluationCriteriaGroup group = createGroup(template, 1, "Toàn bộ");
        createCriteria(group, 1, "Tổng hợp", "100.00");
        return template;
    }

    private Semester createSemester(LocalDate startDate, EvaluationTemplate examinerTemplate) {
        return semesterRepository.save(Semester.builder()
                .name("IT-SEMESTER-" + UUID.randomUUID())
                .startDate(startDate)
                .endDate(startDate.plusDays(120))
                .examinerTemplate(examinerTemplate)
                .build());
    }

    private String effectiveFromBody(LocalDate date) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("effectiveFrom", date == null ? null : date.toString());
        return json(body);
    }

    // ===================== A7 - Xem trước =====================

    @Test
    @Transactional
    @DisplayName("A7 - Xem trước Áp dụng rubric Nháp: rubric liền trước đóng ở from - 1, đếm học kỳ chuyển sang")
    void previewApply_draft_return200WithCounts() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = baseDate();
        EvaluationTemplate previous = createApplied("IT Rubric trước", base.minusDays(500), head);
        EvaluationTemplate draft = createValidDraft(head);
        createSemester(base.plusDays(10), previous);

        mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", draft.getPublicId())
                        .param("effectiveFrom", base.toString())
                        .cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.effectiveFrom").value(base.format(DMY)))
                .andExpect(jsonPath("$.data.closingTemplatePublicId").value(previous.getPublicId().toString()))
                .andExpect(jsonPath("$.data.closingTemplateName").value("IT Rubric trước"))
                .andExpect(jsonPath("$.data.closingTemplateEffectiveFrom").value(base.minusDays(500).format(DMY)))
                .andExpect(jsonPath("$.data.closingTemplateEffectiveTo").value(base.minusDays(1).format(DMY)))
                .andExpect(jsonPath("$.data.assignedSemesterCount").value(1))
                .andExpect(jsonPath("$.data.keptSemesterCount").value(0));

        // Xem trước không được ghi dữ liệu
        assertThat(draft.getEffectiveFrom()).isNull();
        assertThat(previous.getEffectiveTo()).isNull();
    }

    @Test
    @Transactional
    @DisplayName("A7 - Thiếu effectiveFrom: 400, code 4000")
    void previewApply_missingDate_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate draft = createValidDraft(head);

        mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", draft.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000));
    }

    @Test
    @Transactional
    @DisplayName("A7 - Xem trước rubric đang áp dụng: 409, code 3110")
    void previewApply_active_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate active = createActiveWithSemester(head);

        mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", active.getPublicId())
                        .param("effectiveFrom", baseDate().toString())
                        .cookie(loginAs(head)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3110));
    }

    // ===================== A8 - Áp dụng =====================

    @Test
    @Transactional
    @DisplayName("A8 - Áp dụng rubric Nháp: thành Sắp áp dụng, đóng rubric liền trước, học kỳ chuyển sang rubric mới")
    void apply_validDraft_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = baseDate();
        EvaluationTemplate previous = createApplied("IT Rubric trước", base.minusDays(500), head);
        EvaluationTemplate draft = createValidDraft(head);
        Semester before = createSemester(base.minusDays(100), previous);
        Semester after = createSemester(base.plusDays(10), previous);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(effectiveFromBody(base)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Áp dụng thành công"));

        assertThat(templateRepository.findByPublicId(draft.getPublicId()).orElseThrow().getEffectiveFrom()).isEqualTo(base);
        assertThat(templateRepository.findByPublicId(previous.getPublicId()).orElseThrow().getEffectiveTo())
                .isEqualTo(base.minusDays(1));
        assertThat(semesterRepository.findById(after.getId()).orElseThrow().getExaminerTemplate().getId())
                .isEqualTo(draft.getId());
        assertThat(semesterRepository.findById(before.getId()).orElseThrow().getExaminerTemplate().getId())
                .isEqualTo(previous.getId());

        mockMvc.perform(get("/evaluation-template/{publicId}", draft.getPublicId()).cookie(loginAs(head)))
                .andExpect(jsonPath("$.data.displayStatus").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.canChangeEffectiveFrom").value(true))
                .andExpect(jsonPath("$.data.canCancelApply").value(true));
    }

    @Test
    @Transactional
    @DisplayName("A8 - Áp dụng rubric có nhóm trống / chưa đủ 100%: 400, code 3103")
    void apply_invalidTree_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate invalid = createInvalidDraft(head);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", invalid.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(effectiveFromBody(baseDate())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3103));
    }

    @Test
    @Transactional
    @DisplayName("A8 - Ngày áp dụng ở quá khứ: 400, code 3104")
    void apply_pastDate_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate draft = createValidDraft(head);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(effectiveFromBody(LocalDate.now().minusDays(1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3104));
    }

    @Test
    @Transactional
    @DisplayName("A8 - Ngày áp dụng không sau ngày của rubric mới nhất: 400, code 3104")
    void apply_notAfterLatest_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = baseDate();
        createApplied("IT Rubric mới nhất", base, head);
        EvaluationTemplate draft = createValidDraft(head);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(effectiveFromBody(base)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3104));
    }

    @Test
    @Transactional
    @DisplayName("A8 - Áp dụng rubric không phải Nháp: 409, code 3107")
    void apply_active_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate active = createActiveWithSemester(head);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", active.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(effectiveFromBody(baseDate())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3107));
    }

    @Test
    @Transactional
    @DisplayName("A8 - Thiếu effectiveFrom trong body: 400, code 4000")
    void apply_missingDate_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate draft = createValidDraft(head);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(effectiveFromBody(null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000));
    }

    @Test
    @Transactional
    @DisplayName("A8 - Sinh viên áp dụng rubric: 403, code 2001")
    void apply_student_return403() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Account student = createAccount("STUDENT", "Sinh Viên");
        EvaluationTemplate draft = createValidDraft(head);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId()).cookie(loginAs(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(effectiveFromBody(baseDate())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
    }

    // ===================== A9 - Đổi ngày áp dụng =====================

    @Test
    @Transactional
    @DisplayName("A9 - Dời ngày muộn hơn: rubric trước đóng ở ngày mới - 1, học kỳ ở giữa quay về rubric trước")
    void changeEffectiveFrom_later_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = baseDate();
        EvaluationTemplate previous = createApplied("IT Rubric trước", base.minusDays(500), head);
        previous.setEffectiveTo(base.minusDays(1));
        EvaluationTemplate scheduled = createApplied("IT Sắp áp dụng", base, head);
        Semester middle = createSemester(base.plusDays(10), scheduled);
        Semester late = createSemester(base.plusDays(30), scheduled);
        LocalDate newFrom = base.plusDays(20);

        mockMvc.perform(patch("/evaluation-template/{publicId}/effective-from", scheduled.getPublicId())
                        .cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(effectiveFromBody(newFrom)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật thành công"));

        assertThat(templateRepository.findByPublicId(scheduled.getPublicId()).orElseThrow().getEffectiveFrom())
                .isEqualTo(newFrom);
        assertThat(templateRepository.findByPublicId(previous.getPublicId()).orElseThrow().getEffectiveTo())
                .isEqualTo(newFrom.minusDays(1));
        assertThat(semesterRepository.findById(middle.getId()).orElseThrow().getExaminerTemplate().getId())
                .isEqualTo(previous.getId());
        assertThat(semesterRepository.findById(late.getId()).orElseThrow().getExaminerTemplate().getId())
                .isEqualTo(scheduled.getId());
    }

    @Test
    @Transactional
    @DisplayName("A9 - Đổi ngày rubric không phải mới nhất: 409, code 3105")
    void changeEffectiveFrom_notLatest_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = baseDate();
        EvaluationTemplate older = createApplied("IT Rubric cũ hơn", base.minusDays(500), head);
        older.setEffectiveTo(base.minusDays(1));
        createApplied("IT Rubric mới nhất", base, head);

        mockMvc.perform(patch("/evaluation-template/{publicId}/effective-from", older.getPublicId())
                        .cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(effectiveFromBody(base.minusDays(400))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3105));
    }

    @Test
    @Transactional
    @DisplayName("A9 - Đổi ngày rubric đang áp dụng: 409, code 3110")
    void changeEffectiveFrom_active_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate active = createActiveWithSemester(head);

        mockMvc.perform(patch("/evaluation-template/{publicId}/effective-from", active.getPublicId())
                        .cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(effectiveFromBody(baseDate())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3110));
    }

    @Test
    @Transactional
    @DisplayName("A9 - Ngày mới không sau ngày của rubric liền trước: 400, code 3104")
    void changeEffectiveFrom_notAfterPrevious_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = baseDate();
        EvaluationTemplate previous = createApplied("IT Rubric trước", base.minusDays(500), head);
        previous.setEffectiveTo(base.minusDays(1));
        EvaluationTemplate scheduled = createApplied("IT Sắp áp dụng", base, head);

        mockMvc.perform(patch("/evaluation-template/{publicId}/effective-from", scheduled.getPublicId())
                        .cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(effectiveFromBody(base.minusDays(500))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3104));
    }

    // ===================== A10 - Hủy áp dụng =====================

    @Test
    @Transactional
    @DisplayName("A10 - Hủy áp dụng: rubric về Nháp, mở lại rubric trước, học kỳ (kể cả gán tay trước ngày) về rubric trước")
    void cancelApply_scheduled_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = baseDate();
        EvaluationTemplate previous = createApplied("IT Rubric trước", base.minusDays(500), head);
        previous.setEffectiveTo(base.minusDays(1));
        EvaluationTemplate scheduled = createApplied("IT Sắp áp dụng", base, head);
        Semester after = createSemester(base.plusDays(10), scheduled);
        // Học kỳ bắt đầu trước ngày áp dụng nhưng được gán tay (B2) sang rubric này
        Semester manual = createSemester(base.minusDays(50), scheduled);

        mockMvc.perform(post("/evaluation-template/{publicId}/cancel-apply", scheduled.getPublicId())
                        .cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Hủy áp dụng thành công"));

        EvaluationTemplate cancelled = templateRepository.findByPublicId(scheduled.getPublicId()).orElseThrow();
        assertThat(cancelled.getEffectiveFrom()).isNull();
        assertThat(cancelled.getEffectiveTo()).isNull();
        assertThat(templateRepository.findByPublicId(previous.getPublicId()).orElseThrow().getEffectiveTo()).isNull();
        assertThat(semesterRepository.findById(after.getId()).orElseThrow().getExaminerTemplate().getId())
                .isEqualTo(previous.getId());
        assertThat(semesterRepository.findById(manual.getId()).orElseThrow().getExaminerTemplate().getId())
                .isEqualTo(previous.getId());
    }

    @Test
    @Transactional
    @DisplayName("A10 - Hủy áp dụng rubric Nháp: 409, code 3110")
    void cancelApply_draft_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate draft = createValidDraft(head);

        mockMvc.perform(post("/evaluation-template/{publicId}/cancel-apply", draft.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3110));
    }

    @Test
    @Transactional
    @DisplayName("A10 - Hủy áp dụng rubric không phải mới nhất: 409, code 3105")
    void cancelApply_notLatest_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = baseDate();
        EvaluationTemplate older = createApplied("IT Rubric cũ hơn", base.minusDays(500), head);
        older.setEffectiveTo(base.minusDays(1));
        createApplied("IT Rubric mới nhất", base, head);

        mockMvc.perform(post("/evaluation-template/{publicId}/cancel-apply", older.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3105));
    }
}
