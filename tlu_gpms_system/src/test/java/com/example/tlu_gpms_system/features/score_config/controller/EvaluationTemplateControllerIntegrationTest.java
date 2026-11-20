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
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.hamcrest.Matchers.containsString;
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
 * A7 (xem trước), A8 (áp dụng), A9 (sửa khoảng học kỳ), A10 (hủy áp dụng) của /evaluation-template.
 * Mỗi test tự tạo tài khoản, rubric, học kỳ trong transaction của test và rollback khi xong.
 * Danh sách A1 có thể lẫn rubric có sẵn trong DB nên chỉ kiểm tra các rubric do test tạo (lọc theo publicId).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Cấu hình rubric chấm điểm",
        sheet = "RubricChamDiem",
        requirement = "Trưởng bộ môn xem, tạo, nhân bản, sửa, xóa rubric chấm điểm và áp dụng / sửa khoảng / hủy áp dụng rubric cho các học kỳ",
        description = "Kiểm tra các API /evaluation-template chạy qua Controller, Service, MySQL và phân quyền",
        precondition = "MySQL đang chạy; bảng role có HEAD_OF_MAJOR và STUDENT. Mỗi test tự tạo tài khoản, rubric phiếu phản biện, học kỳ và rollback khi xong")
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

    // fromSemester = null -> rubric Nháp
    private EvaluationTemplate createTemplate(String name, Semester fromSemester, Semester toSemester,
                                              Account updatedBy) {
        return templateRepository.save(EvaluationTemplate.builder()
                .name(name)
                .type(TYPE)
                .fromSemester(fromSemester)
                .toSemester(toSemester)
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
        EvaluationTemplate template = createTemplate("IT Nháp hợp lệ", null, null, head);
        EvaluationCriteriaGroup g1 = createGroup(template, 1, "Nội dung");
        createCriteria(g1, 1, "Kết quả thực hiện", "60.00");
        EvaluationCriteriaGroup g2 = createGroup(template, 2, "Trình bày");
        createCriteria(g2, 1, "Báo cáo", "25.00");
        createCriteria(g2, 2, "Thuyết trình", "15.00");
        return template;
    }

    // Nháp chưa hợp lệ: nhóm 1 có 90%, nhóm 2 chưa có tiêu chí
    private EvaluationTemplate createInvalidDraft(Account head) {
        EvaluationTemplate template = createTemplate("IT Nháp thiếu", null, null, head);
        EvaluationCriteriaGroup g1 = createGroup(template, 1, "Nội dung");
        createCriteria(g1, 1, "Kết quả thực hiện", "90.00");
        createGroup(template, 2, "Nhóm trống");
        return template;
    }

    // Rubric đang áp dụng: "Từ kỳ" = "Đến kỳ" = 1 học kỳ đang diễn ra, học kỳ đó trỏ tới rubric
    private EvaluationTemplate createActiveWithSemester(Account head) {
        Semester current = semesterRepository.save(Semester.builder()
                .name("IT-SEMESTER-" + UUID.randomUUID())
                .startDate(LocalDate.now().minusDays(20))
                .endDate(LocalDate.now().plusDays(100))
                .build());
        EvaluationTemplate template = createTemplate("IT Đang áp dụng", current, current, head);
        EvaluationCriteriaGroup g1 = createGroup(template, 1, "Toàn bộ");
        createCriteria(g1, 1, "Tổng hợp", "100.00");
        current.setExaminerTemplate(template);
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
    @IntegrationTestCase(
            id = "ITC001",
            function = "Xem danh sách rubric",
            description = "Kiểm tra lấy danh sách rubric phiếu phản biện khi Trưởng bộ môn đã đăng nhập",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi GET /evaluation-template với loại phiếu = phản biện (EXAMINER).",
            expected = "HTTP 200, code = 1000, trả về danh sách rubric.\n"
                + "Rubric \"IT Nháp hợp lệ\": trạng thái Nháp, tổng trọng số 100%, 3 tiêu chí, hợp lệ, được xóa, 0 học kỳ, 0 phiếu chấm, người cập nhật \"Kiểm Thử Trưởng Ngành\".\n"
                + "Rubric \"IT Nháp thiếu\": tổng trọng số 90%, chưa hợp lệ.\n"
                + "Rubric \"IT Đang áp dụng\": trạng thái \"Đang áp dụng\", 1 học kỳ, không được xóa.\n"
                + "Hai rubric Nháp đứng trước rubric đang áp dụng.",
            precondition = "Tài khoản Trưởng bộ môn; có 3 rubric phiếu phản biện: \"IT Nháp hợp lệ\" (2 nhóm, 60% + 25% + 15%), \"IT Nháp thiếu\" (90%, 1 nhóm chưa có tiêu chí), \"IT Đang áp dụng\" (áp dụng cho học kỳ đang diễn ra)")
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
    @IntegrationTestCase(
            id = "ITC002",
            function = "Xem danh sách rubric",
            description = "Kiểm tra lấy danh sách rubric khi loại phiếu không hợp lệ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi GET /evaluation-template với loại phiếu = \"ABC\".",
            expected = "HTTP 400, code = 1006",
            precondition = "Tài khoản Trưởng bộ môn")
    void getAll_invalidType_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");

        mockMvc.perform(get("/evaluation-template").param("type", "ABC").cookie(loginAs(head)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1006));
    }

    @Test
    @Transactional
    @DisplayName("A1 - Sinh viên gọi: 403, code 2001")
    @SecurityTestCase(
            id = "TC-SEC-002",
            scenario = "Sinh viên xem danh sách rubric chấm điểm",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập",
            technique = SecurityTestCase.Technique.EP,
            given = "Đăng nhập bằng tài khoản Sinh viên",
            when = "Gửi GET /evaluation-template với loại phiếu = phản biện (EXAMINER)",
            then = "HTTP 403, code = 2001")
    void getAll_student_return403() throws Exception {
        Account student = createAccount("STUDENT", "Sinh Viên");

        mockMvc.perform(get("/evaluation-template").param("type", TYPE.name()).cookie(loginAs(student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
    }

    @Test
    @Transactional
    @DisplayName("A1 - Chưa đăng nhập: 401, code 2000")
    @SecurityTestCase(
            id = "TC-SEC-001",
            scenario = "Chưa đăng nhập mà xem danh sách rubric chấm điểm",
            roleSession = "Chưa đăng nhập",
            technique = SecurityTestCase.Technique.EP,
            given = "Không có cookie đăng nhập (access_token)",
            when = "Gửi GET /evaluation-template với loại phiếu = phản biện (EXAMINER)",
            then = "HTTP 401, code = 2000")
    void getAll_noToken_return401() throws Exception {
        mockMvc.perform(get("/evaluation-template").param("type", TYPE.name()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    // ===================== A2 - Chi tiết =====================

    @Test
    @Transactional
    @DisplayName("A2 - Nháp hợp lệ: 200, cây nhóm / tiêu chí đúng thứ tự, áp dụng được")
    @IntegrationTestCase(
            id = "ITC003",
            function = "Xem chi tiết rubric",
            description = "Kiểm tra xem chi tiết rubric Nháp đã đủ điều kiện áp dụng",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi GET /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}.",
            expected = "HTTP 200, code = 1000.\n"
                + "Trả về đúng rubric, loại phiếu phản biện, trạng thái Nháp, phiên bản 0, tổng trọng số 100%, 3 tiêu chí, người tạo \"Kiểm Thử Trưởng Ngành\".\n"
                + "Được sửa, được áp dụng (không có lý do chặn), được xóa; không được đổi Từ kỳ / Đến kỳ, không được hủy áp dụng.\n"
                + "Có 2 nhóm theo thứ tự: \"Nội dung\" (60%, tối đa 6 điểm); \"Trình bày\" (40%) gồm \"Báo cáo\" (tối đa 2,5 điểm) rồi \"Thuyết trình\" (tối đa 1,5 điểm).",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp \"IT Nháp hợp lệ\": nhóm \"Nội dung\" (Kết quả thực hiện 60%), nhóm \"Trình bày\" (Báo cáo 25%, Thuyết trình 15%)")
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
                .andExpect(jsonPath("$.data.canChangeFromSemester").value(false))
                .andExpect(jsonPath("$.data.canChangeToSemester").value(false))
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
    @IntegrationTestCase(
            id = "ITC004",
            function = "Xem chi tiết rubric",
            description = "Kiểm tra xem chi tiết rubric Nháp có nhóm chưa có tiêu chí",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi GET /evaluation-template/{mã rubric \"IT Nháp thiếu\"}.",
            expected = "HTTP 200.\n"
                + "Được sửa nhưng không được áp dụng, lý do: Nhóm \"Nhóm trống\" chưa có tiêu chí.\n"
                + "Nhóm thứ 2 có 0 tiêu chí, tổng trọng số 0%.",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp \"IT Nháp thiếu\": nhóm \"Nội dung\" (Kết quả thực hiện 90%), nhóm \"Nhóm trống\" chưa có tiêu chí")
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
    @DisplayName("A2 - Rubric đang áp dụng chưa có phiếu: vẫn sửa / đổi kỳ / hủy áp dụng được, đếm đúng số học kỳ")
    @IntegrationTestCase(
            id = "ITC005",
            function = "Xem chi tiết rubric",
            description = "Kiểm tra xem chi tiết rubric đang áp dụng mà chưa có phiếu chấm",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi GET /evaluation-template/{mã rubric \"IT Đang áp dụng\"}.",
            expected = "HTTP 200.\n"
                + "Trạng thái Đang áp dụng; Từ kỳ là học kỳ đang diễn ra (đúng mã và tên), Đến kỳ cũng là học kỳ đó (đúng mã); 1 học kỳ, 0 phiếu chấm.\n"
                + "Được sửa, được đổi Từ kỳ / Đến kỳ, được hủy áp dụng; không được áp dụng (không có lý do chặn), không được xóa.",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Đang áp dụng\" áp dụng cho 1 học kỳ đang diễn ra, chưa có phiếu chấm")
    void getDetail_activeNoSheets_returnEditableFlags() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate active = createActiveWithSemester(head);
        Semester current = active.getFromSemester();

        mockMvc.perform(get("/evaluation-template/{publicId}", active.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.fromSemester.publicId").value(current.getPublicId().toString()))
                .andExpect(jsonPath("$.data.fromSemester.name").value(current.getName()))
                .andExpect(jsonPath("$.data.toSemester.publicId").value(current.getPublicId().toString()))
                .andExpect(jsonPath("$.data.semesterCount").value(1))
                .andExpect(jsonPath("$.data.sheetCount").value(0))
                .andExpect(jsonPath("$.data.canEdit").value(true))
                .andExpect(jsonPath("$.data.canApply").value(false))
                .andExpect(jsonPath("$.data.applyBlockedReason").value(nullValue()))
                .andExpect(jsonPath("$.data.canChangeFromSemester").value(true))
                .andExpect(jsonPath("$.data.canChangeToSemester").value(true))
                .andExpect(jsonPath("$.data.canCancelApply").value(true))
                .andExpect(jsonPath("$.data.canDelete").value(false));
    }

    @Test
    @Transactional
    @DisplayName("A2 - Rubric hết áp dụng: chỉ được xem")
    @IntegrationTestCase(
            id = "ITC006",
            function = "Xem chi tiết rubric",
            description = "Kiểm tra xem chi tiết rubric đã hết áp dụng",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi GET /evaluation-template/{mã rubric \"IT Hết áp dụng\"}.",
            expected = "HTTP 200.\n"
                + "Trạng thái Hết áp dụng; không được sửa, áp dụng, đổi Từ kỳ / Đến kỳ, hủy áp dụng hay xóa.",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Hết áp dụng\" áp dụng cho 1 học kỳ đã kết thúc")
    void getDetail_expired_returnReadOnlyFlags() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Semester ended = createEndedSemester();
        EvaluationTemplate expired = createTemplate("IT Hết áp dụng", ended, ended, head);

        mockMvc.perform(get("/evaluation-template/{publicId}", expired.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayStatus").value("EXPIRED"))
                .andExpect(jsonPath("$.data.canEdit").value(false))
                .andExpect(jsonPath("$.data.canApply").value(false))
                .andExpect(jsonPath("$.data.canChangeFromSemester").value(false))
                .andExpect(jsonPath("$.data.canChangeToSemester").value(false))
                .andExpect(jsonPath("$.data.canCancelApply").value(false))
                .andExpect(jsonPath("$.data.canDelete").value(false));
    }

    @Test
    @Transactional
    @DisplayName("A2 - publicId không tồn tại: 404, code 3101")
    @IntegrationTestCase(
            id = "ITC007",
            function = "Xem chi tiết rubric",
            description = "Kiểm tra xem chi tiết khi rubric không tồn tại",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi GET /evaluation-template/{mã rubric không tồn tại}.",
            expected = "HTTP 404, code = 3101",
            precondition = "Tài khoản Trưởng bộ môn")
    void getDetail_notFound_return404() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");

        mockMvc.perform(get("/evaluation-template/{publicId}", UUID.randomUUID()).cookie(loginAs(head)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3101));
    }

    @Test
    @Transactional
    @DisplayName("A2 - publicId sai định dạng UUID: 400, code 1006")
    @IntegrationTestCase(
            id = "ITC008",
            function = "Xem chi tiết rubric",
            description = "Kiểm tra xem chi tiết khi mã rubric sai định dạng",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi GET /evaluation-template/khong-phai-uuid.",
            expected = "HTTP 400, code = 1006",
            precondition = "Tài khoản Trưởng bộ môn")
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
    @IntegrationTestCase(
            id = "ITC009",
            function = "Tạo rubric",
            description = "Kiểm tra tạo rubric khi nhập tên có khoảng trắng thừa",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template với loại phiếu = phản biện (EXAMINER), tên = \"  IT   Rubric mới  \".",
            expected = "HTTP 200, code = 1000, message \"Thêm mới thành công\", trả về mã rubric mới.\n"
                + "Rubric được lưu với tên \"IT Rubric mới\" (đã bỏ khoảng trắng thừa), loại phiếu phản biện, chưa có Từ kỳ / Đến kỳ (Nháp); người tạo và người cập nhật là Trưởng bộ môn đang đăng nhập.",
            precondition = "Tài khoản Trưởng bộ môn")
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
        assertThat(saved.getFromSemester()).isNull();
        assertThat(saved.getToSemester()).isNull();
        assertThat(saved.getCreatedBy().getId()).isEqualTo(head.getId());
        assertThat(saved.getUpdatedBy().getId()).isEqualTo(head.getId());
    }

    @Test
    @Transactional
    @DisplayName("A3 - Tên rỗng: 400, code 4000")
    @IntegrationTestCase(
            id = "ITC010",
            function = "Tạo rubric",
            description = "Kiểm tra tạo rubric khi tên chỉ có khoảng trắng",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template với loại phiếu = phản biện (EXAMINER), tên = \"   \".",
            expected = "HTTP 400, code = 4000",
            precondition = "Tài khoản Trưởng bộ môn")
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
    @SecurityTestCase(
            id = "TC-SEC-003",
            scenario = "Sinh viên tạo rubric chấm điểm",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập",
            technique = SecurityTestCase.Technique.EP,
            given = "Đăng nhập bằng tài khoản Sinh viên",
            when = "Gửi POST /evaluation-template với loại phiếu = phản biện (EXAMINER), tên = \"IT Rubric\"",
            then = "HTTP 403, code = 2001")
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
    @IntegrationTestCase(
            id = "ITC011",
            function = "Nhân bản rubric",
            description = "Kiểm tra nhân bản rubric đang áp dụng",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template/{mã rubric \"IT Đang áp dụng\"}/clone.\n"
                + "3. Gửi GET /evaluation-template/{mã rubric mới}.",
            expected = "Bước 2: HTTP 200, code = 1000, trả về mã rubric mới khác mã rubric gốc.\n"
                + "Bước 3: HTTP 200; rubric mới tên \"IT Đang áp dụng (bản sao)\", loại phiếu phản biện, trạng thái Nháp, 0 học kỳ; có 1 nhóm \"Toàn bộ\" với 1 tiêu chí \"Tổng hợp\" 100%.",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Đang áp dụng\" (nhóm \"Toàn bộ\", tiêu chí \"Tổng hợp\" 100%) áp dụng cho học kỳ đang diễn ra")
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
    @IntegrationTestCase(
            id = "ITC012",
            function = "Nhân bản rubric",
            description = "Kiểm tra nhân bản khi rubric không tồn tại",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template/{mã rubric không tồn tại}/clone.",
            expected = "HTTP 404, code = 3101",
            precondition = "Tài khoản Trưởng bộ môn")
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
    @IntegrationTestCase(
            id = "ITC013",
            function = "Lưu nội dung rubric",
            description = "Kiểm tra lưu rubric khi đổi thứ tự, chuyển nhóm, thêm và bỏ nhóm / tiêu chí",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi PUT /evaluation-template/{mã rubric \"IT Nháp sửa\"} với phiên bản = 0, tên = \"  IT   Nháp đã sửa \" và 2 nhóm:\n"
                + "- Nhóm \"Trình bày\" đổi tên thành \"Trình bày mới\", gồm \"Thuyết trình\" 15% rồi \"Kết quả thực hiện\" 60% (chuyển từ nhóm \"Nội dung\" sang).\n"
                + "- Nhóm mới \"Nhóm mới\" gồm tiêu chí mới \"Tiêu chí mới\" 25%.\n"
                + "(Bỏ nhóm \"Nội dung\" và tiêu chí \"Báo cáo\".)\n"
                + "3. Gửi GET /evaluation-template/{mã rubric \"IT Nháp sửa\"}.",
            expected = "Bước 2: HTTP 200, code = 1000, message \"Cập nhật thành công\".\n"
                + "Bước 3: HTTP 200; tên \"IT Nháp đã sửa\", phiên bản 1, tổng trọng số 100%; 2 nhóm: \"Trình bày mới\" (vẫn là nhóm cũ) gồm \"Thuyết trình\" rồi \"Kết quả thực hiện\", sau đó \"Nhóm mới\" gồm \"Tiêu chí mới\".\n"
                + "Rubric còn 2 nhóm (thứ tự 1, 2) và 3 tiêu chí.",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp \"IT Nháp sửa\" phiên bản 0: nhóm \"Nội dung\" (Kết quả thực hiện 60%), nhóm \"Trình bày\" (Báo cáo 25%, Thuyết trình 15%)")
    void update_reorderAddRemove_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate template = createTemplate("IT Nháp sửa", null, null, head);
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
    @IntegrationTestCase(
            id = "ITC014",
            function = "Lưu nội dung rubric",
            description = "Kiểm tra lưu rubric khi tổng trọng số chưa đủ 100%",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi PUT /evaluation-template/{mã rubric \"IT Nháp\"} với phiên bản = 0, tên = \"IT Nháp\", nhóm \"Nhóm 1\" (\"Tiêu chí 1\" 30%) và nhóm \"Nhóm trống\" không có tiêu chí.",
            expected = "HTTP 200, code = 1000 (vẫn cho lưu dù tổng trọng số chỉ 30%)",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp \"IT Nháp\" chưa có nhóm, phiên bản 0")
    void update_totalNot100_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate template = createTemplate("IT Nháp", null, null, head);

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
    @IntegrationTestCase(
            id = "ITC015",
            function = "Lưu nội dung rubric",
            description = "Kiểm tra lưu rubric khi gửi phiên bản cũ (người khác đã lưu trước)",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi PUT /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"} với phiên bản = 5, tên = \"IT Nháp\", không có nhóm.",
            expected = "HTTP 409, code = 3109",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp \"IT Nháp hợp lệ\" đang ở phiên bản 0")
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
    @DisplayName("A5 - Sửa rubric Hết áp dụng: 409, code 3102")
    @IntegrationTestCase(
            id = "ITC016",
            function = "Lưu nội dung rubric",
            description = "Kiểm tra lưu rubric đã hết áp dụng",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi PUT /evaluation-template/{mã rubric \"IT Hết áp dụng\"} với phiên bản = 0, tên = \"IT Hết áp dụng\", không có nhóm.",
            expected = "HTTP 409, code = 3102",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Hết áp dụng\" áp dụng cho 1 học kỳ đã kết thúc")
    void update_expired_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Semester ended = createEndedSemester();
        EvaluationTemplate expired = createApplied("IT Hết áp dụng", ended, ended, head);

        mockMvc.perform(put("/evaluation-template/{publicId}", expired.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateBody("IT Hết áp dụng", 0, List.of()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3102));
    }

    @Test
    @Transactional
    @DisplayName("A5 - Gửi publicId nhóm không thuộc rubric: 400, code 3113")
    @IntegrationTestCase(
            id = "ITC017",
            function = "Lưu nội dung rubric",
            description = "Kiểm tra lưu rubric khi gửi nhóm không thuộc rubric",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi PUT /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"} với phiên bản = 0, tên = \"IT Nháp\", 1 nhóm \"Nhóm lạ\" mang mã nhóm không thuộc rubric.",
            expected = "HTTP 400, code = 3113",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp \"IT Nháp hợp lệ\" phiên bản 0")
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
    @IntegrationTestCase(
            id = "ITC018",
            function = "Lưu nội dung rubric",
            description = "Kiểm tra lưu rubric khi không gửi phiên bản",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi PUT /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"} với tên = \"IT Nháp\", không có nhóm, không gửi phiên bản.",
            expected = "HTTP 400, code = 4000",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp \"IT Nháp hợp lệ\"")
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
    @IntegrationTestCase(
            id = "ITC019",
            function = "Xóa rubric",
            description = "Kiểm tra xóa rubric Nháp",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi DELETE /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}.",
            expected = "HTTP 200, code = 1000, message \"Xóa thành công\".\n"
                + "Rubric cùng các nhóm và tiêu chí của nó không còn trong hệ thống.",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp \"IT Nháp hợp lệ\" có 2 nhóm, 3 tiêu chí")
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
    @IntegrationTestCase(
            id = "ITC020",
            function = "Xóa rubric",
            description = "Kiểm tra xóa rubric đang áp dụng",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi DELETE /evaluation-template/{mã rubric \"IT Đang áp dụng\"}.",
            expected = "HTTP 409, code = 3107",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Đang áp dụng\" áp dụng cho học kỳ đang diễn ra")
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
    @SecurityTestCase(
            id = "TC-SEC-004",
            scenario = "Sinh viên xóa rubric chấm điểm",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập",
            technique = SecurityTestCase.Technique.EP,
            given = "Đăng nhập bằng tài khoản Sinh viên; có rubric Nháp \"IT Nháp hợp lệ\" do Trưởng bộ môn tạo",
            when = "Gửi DELETE /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}",
            then = "HTTP 403, code = 2001")
    void delete_student_return403() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Account student = createAccount("STUDENT", "Sinh Viên");
        EvaluationTemplate template = createValidDraft(head);

        mockMvc.perform(delete("/evaluation-template/{publicId}", template.getPublicId()).cookie(loginAs(student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
    }

    // ===================== Hàm phụ cho A7 - A10 =====================

    /**
     * Ngày gốc ở xa trong tương lai, sau mọi học kỳ đã có trong DB, để học kỳ do test tạo
     * là các học kỳ duy nhất từ ngày này trở đi.
     * Rubric cùng loại có sẵn trong DB mà chưa có "Đến kỳ" sẽ phủ mọi học kỳ tương lai và gây lỗi trùng khoảng,
     * nên trong transaction của test (rollback khi xong) tạm đặt "Đến kỳ" của chúng = "Từ kỳ".
     */
    private LocalDate prepareFutureBase() {
        for (EvaluationTemplate existing : templateRepository.findAll()) {
            if (existing.getType() == TYPE && existing.getFromSemester() != null && existing.getToSemester() == null) {
                existing.setToSemester(existing.getFromSemester());
            }
        }
        LocalDate latest = semesterRepository.findAll().stream()
                .map(Semester::getStartDate)
                .filter(java.util.Objects::nonNull)
                .max(LocalDate::compareTo)
                .orElse(LocalDate.now());
        LocalDate from = latest.isAfter(LocalDate.now()) ? latest : LocalDate.now();
        return from.plusDays(1000);
    }

    // Rubric đã áp dụng hợp lệ (100%) cho khoảng [fromSemester, toSemester]
    private EvaluationTemplate createApplied(String name, Semester fromSemester, Semester toSemester, Account head) {
        EvaluationTemplate template = createTemplate(name, fromSemester, toSemester, head);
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

    // Học kỳ đã kết thúc (bắt đầu 400 ngày trước, kết thúc 280 ngày trước)
    private Semester createEndedSemester() {
        return createSemester(LocalDate.now().minusDays(400), null);
    }

    private void pointTo(EvaluationTemplate template, Semester... semesters) {
        for (Semester semester : semesters) {
            semester.setExaminerTemplate(template);
        }
    }

    private String rangeBody(Semester fromSemester, Semester toSemester) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fromSemesterId", fromSemester == null ? null : fromSemester.getPublicId());
        body.put("toSemesterId", toSemester == null ? null : toSemester.getPublicId());
        return json(body);
    }

    private EvaluationTemplate examinerTemplateOf(Semester semester) {
        return semesterRepository.findById(semester.getId()).orElseThrow().getExaminerTemplate();
    }

    // ===================== A7 - Xem trước =====================

    @Test
    @Transactional
    @DisplayName("A7 - Xem trước Áp dụng rubric Nháp: trả khoảng kỳ và các học kỳ sẽ được gán, không ghi dữ liệu")
    @IntegrationTestCase(
            id = "ITC021",
            function = "Xem trước áp dụng / hủy áp dụng",
            description = "Kiểm tra xem trước kết quả áp dụng rubric Nháp cho một khoảng học kỳ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi GET /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}/apply-preview với Từ kỳ = HK1, Đến kỳ = HK2.",
            expected = "HTTP 200, code = 1000.\n"
                + "Từ kỳ = HK1 (đúng mã và tên), Đến kỳ = HK2; học kỳ sẽ được gán gồm HK1, HK2 theo thứ tự; không có học kỳ nào bị bỏ ra.\n"
                + "Rubric vẫn chưa có Từ kỳ và HK1 vẫn chưa có rubric (xem trước không ghi dữ liệu).",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp hợp lệ \"IT Nháp hợp lệ\"; các học kỳ tương lai liên tiếp HK1, HK2, HK3 không có rubric phiếu phản biện nào khác phủ tới")
    void previewApply_draft_return200WithSemesters() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = prepareFutureBase();
        EvaluationTemplate draft = createValidDraft(head);
        Semester s1 = createSemester(base, null);
        Semester s2 = createSemester(base.plusDays(150), null);
        createSemester(base.plusDays(300), null);

        mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", draft.getPublicId())
                        .param("fromSemesterId", s1.getPublicId().toString())
                        .param("toSemesterId", s2.getPublicId().toString())
                        .cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.fromSemester.publicId").value(s1.getPublicId().toString()))
                .andExpect(jsonPath("$.data.fromSemester.name").value(s1.getName()))
                .andExpect(jsonPath("$.data.toSemester.publicId").value(s2.getPublicId().toString()))
                .andExpect(jsonPath("$.data.assignedSemesters.length()").value(2))
                .andExpect(jsonPath("$.data.assignedSemesters[0].publicId").value(s1.getPublicId().toString()))
                .andExpect(jsonPath("$.data.assignedSemesters[1].publicId").value(s2.getPublicId().toString()))
                .andExpect(jsonPath("$.data.releasedSemesters.length()").value(0));

        // Xem trước không được ghi dữ liệu
        assertThat(draft.getFromSemester()).isNull();
        assertThat(examinerTemplateOf(s1)).isNull();
    }

    @Test
    @Transactional
    @DisplayName("A7 - Thiếu fromSemesterId: 400, code 4000")
    @IntegrationTestCase(
            id = "ITC022",
            function = "Xem trước áp dụng / hủy áp dụng",
            description = "Kiểm tra xem trước áp dụng khi không chọn Từ kỳ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi GET /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}/apply-preview, không gửi Từ kỳ.",
            expected = "HTTP 400, code = 4000",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp hợp lệ \"IT Nháp hợp lệ\"")
    void previewApply_missingFromSemester_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate draft = createValidDraft(head);

        mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", draft.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000));
    }

    @Test
    @Transactional
    @DisplayName("A7 - Xem trước rubric Hết áp dụng: 409, code 3127")
    @IntegrationTestCase(
            id = "ITC023",
            function = "Xem trước áp dụng / hủy áp dụng",
            description = "Kiểm tra xem trước áp dụng cho rubric đã hết áp dụng",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi GET /evaluation-template/{mã rubric \"IT Hết áp dụng\"}/apply-preview với Từ kỳ = học kỳ đã kết thúc.",
            expected = "HTTP 409, code = 3127",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Hết áp dụng\" áp dụng cho 1 học kỳ đã kết thúc")
    void previewApply_expired_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Semester ended = createEndedSemester();
        EvaluationTemplate expired = createApplied("IT Hết áp dụng", ended, ended, head);

        mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", expired.getPublicId())
                        .param("fromSemesterId", ended.getPublicId().toString())
                        .cookie(loginAs(head)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3127));
    }

    @Test
    @Transactional
    @DisplayName("A7 - Xem trước Hủy áp dụng: trả các học kỳ thuộc khoảng sẽ không còn rubric")
    @IntegrationTestCase(
            id = "ITC024",
            function = "Xem trước áp dụng / hủy áp dụng",
            description = "Kiểm tra xem trước hủy áp dụng rubric sắp áp dụng",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi GET /evaluation-template/{mã rubric \"IT Sắp áp dụng\"}/cancel-apply-preview.",
            expected = "HTTP 200, code = 1000; học kỳ sẽ không còn rubric gồm HK1, HK2 theo thứ tự.",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Sắp áp dụng\" có Từ kỳ = HK1, chưa có Đến kỳ; HK1, HK2 (tương lai) đang dùng rubric này")
    void previewCancelApply_scheduled_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = prepareFutureBase();
        Semester s1 = createSemester(base, null);
        Semester s2 = createSemester(base.plusDays(150), null);
        EvaluationTemplate scheduled = createApplied("IT Sắp áp dụng", s1, null, head);
        pointTo(scheduled, s1, s2);

        mockMvc.perform(get("/evaluation-template/{publicId}/cancel-apply-preview", scheduled.getPublicId())
                        .cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.releasedSemesters.length()").value(2))
                .andExpect(jsonPath("$.data.releasedSemesters[0].publicId").value(s1.getPublicId().toString()))
                .andExpect(jsonPath("$.data.releasedSemesters[1].publicId").value(s2.getPublicId().toString()));
    }

    // ===================== A8 - Áp dụng =====================

    @Test
    @Transactional
    @DisplayName("A8 - Áp dụng rubric Nháp cho [Từ kỳ, Đến kỳ]: thành Sắp áp dụng, học kỳ trong khoảng trỏ tới rubric")
    @IntegrationTestCase(
            id = "ITC025",
            function = "Áp dụng rubric",
            description = "Kiểm tra áp dụng rubric Nháp hợp lệ cho khoảng học kỳ HK1 - HK2",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}/apply với Từ kỳ = HK1, Đến kỳ = HK2.\n"
                + "3. Gửi GET /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}.",
            expected = "Bước 2: HTTP 200, code = 1000, message \"Áp dụng thành công\".\n"
                + "Rubric có Từ kỳ = HK1, Đến kỳ = HK2; HK1 và HK2 dùng rubric này, HK3 vẫn chưa có rubric.\n"
                + "Bước 3: trạng thái Sắp áp dụng, Từ kỳ HK1, Đến kỳ HK2; được đổi Từ kỳ / Đến kỳ và được hủy áp dụng.",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp hợp lệ \"IT Nháp hợp lệ\"; các học kỳ tương lai liên tiếp HK1, HK2, HK3 không có rubric phiếu phản biện nào khác phủ tới")
    void apply_validDraft_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = prepareFutureBase();
        EvaluationTemplate draft = createValidDraft(head);
        Semester s1 = createSemester(base, null);
        Semester s2 = createSemester(base.plusDays(150), null);
        Semester outside = createSemester(base.plusDays(300), null);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rangeBody(s1, s2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Áp dụng thành công"));

        EvaluationTemplate applied = templateRepository.findByPublicId(draft.getPublicId()).orElseThrow();
        assertThat(applied.getFromSemester().getId()).isEqualTo(s1.getId());
        assertThat(applied.getToSemester().getId()).isEqualTo(s2.getId());
        assertThat(examinerTemplateOf(s1).getId()).isEqualTo(draft.getId());
        assertThat(examinerTemplateOf(s2).getId()).isEqualTo(draft.getId());
        assertThat(examinerTemplateOf(outside)).isNull();

        mockMvc.perform(get("/evaluation-template/{publicId}", draft.getPublicId()).cookie(loginAs(head)))
                .andExpect(jsonPath("$.data.displayStatus").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.fromSemester.publicId").value(s1.getPublicId().toString()))
                .andExpect(jsonPath("$.data.toSemester.publicId").value(s2.getPublicId().toString()))
                .andExpect(jsonPath("$.data.canChangeFromSemester").value(true))
                .andExpect(jsonPath("$.data.canChangeToSemester").value(true))
                .andExpect(jsonPath("$.data.canCancelApply").value(true));
    }

    @Test
    @Transactional
    @DisplayName("A8 - Áp dụng rubric có nhóm trống / chưa đủ 100%: 400, code 3103")
    @IntegrationTestCase(
            id = "ITC026",
            function = "Áp dụng rubric",
            description = "Kiểm tra áp dụng rubric có nhóm trống và tổng trọng số chưa đủ 100%",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template/{mã rubric \"IT Nháp thiếu\"}/apply với Từ kỳ = HK1, không chọn Đến kỳ.",
            expected = "HTTP 400, code = 3103",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp \"IT Nháp thiếu\" (90%, 1 nhóm chưa có tiêu chí); học kỳ tương lai HK1")
    void apply_invalidTree_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate invalid = createInvalidDraft(head);
        Semester semester = createSemester(prepareFutureBase(), null);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", invalid.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rangeBody(semester, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3103));
    }

    @Test
    @Transactional
    @DisplayName("A8 - \"Từ kỳ\" là học kỳ đã kết thúc: 400, code 3123")
    @IntegrationTestCase(
            id = "ITC027",
            function = "Áp dụng rubric",
            description = "Kiểm tra áp dụng rubric khi Từ kỳ là học kỳ đã kết thúc",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}/apply với Từ kỳ = học kỳ đã kết thúc, không chọn Đến kỳ.",
            expected = "HTTP 400, code = 3123",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp hợp lệ \"IT Nháp hợp lệ\"; 1 học kỳ đã kết thúc")
    void apply_fromSemesterEnded_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate draft = createValidDraft(head);
        Semester ended = createEndedSemester();

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rangeBody(ended, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3123));
    }

    @Test
    @Transactional
    @DisplayName("A8 - \"Đến kỳ\" bắt đầu trước \"Từ kỳ\": 400, code 3124")
    @IntegrationTestCase(
            id = "ITC028",
            function = "Áp dụng rubric",
            description = "Kiểm tra áp dụng rubric khi Đến kỳ bắt đầu trước Từ kỳ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}/apply với Từ kỳ = HK2, Đến kỳ = HK1.",
            expected = "HTTP 400, code = 3124",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp hợp lệ \"IT Nháp hợp lệ\"; học kỳ tương lai HK1, HK2 (HK1 trước HK2)")
    void apply_toBeforeFrom_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = prepareFutureBase();
        EvaluationTemplate draft = createValidDraft(head);
        Semester early = createSemester(base, null);
        Semester late = createSemester(base.plusDays(150), null);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rangeBody(late, early)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3124));
    }

    @Test
    @Transactional
    @DisplayName("A8 - Khoảng kỳ trùng với rubric khác cùng loại: 409, code 3125, message nêu tên rubric bị trùng")
    @IntegrationTestCase(
            id = "ITC029",
            function = "Áp dụng rubric",
            description = "Kiểm tra áp dụng rubric khi khoảng học kỳ trùng rubric khác cùng loại",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}/apply với Từ kỳ = HK2, không chọn Đến kỳ.",
            expected = "HTTP 409, code = 3125, message có nêu tên \"IT Rubric có sẵn\".\n"
                + "Rubric Nháp vẫn chưa có Từ kỳ; HK2 vẫn dùng \"IT Rubric có sẵn\" (không tự cắt rubric kia).",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Rubric có sẵn\" áp dụng HK1 - HK2 (HK1, HK2 đang dùng rubric này); rubric Nháp hợp lệ \"IT Nháp hợp lệ\"")
    void apply_overlap_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = prepareFutureBase();
        Semester s1 = createSemester(base, null);
        Semester s2 = createSemester(base.plusDays(150), null);
        EvaluationTemplate existing = createApplied("IT Rubric có sẵn", s1, s2, head);
        pointTo(existing, s1, s2);
        EvaluationTemplate draft = createValidDraft(head);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rangeBody(s2, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3125))
                .andExpect(jsonPath("$.message").value(containsString("IT Rubric có sẵn")));

        // Không tự cắt rubric kia, học kỳ vẫn giữ rubric cũ
        assertThat(draft.getFromSemester()).isNull();
        assertThat(examinerTemplateOf(s2).getId()).isEqualTo(existing.getId());
    }

    @Test
    @Transactional
    @DisplayName("A8 - Áp dụng rubric không phải Nháp: 409, code 3107")
    @IntegrationTestCase(
            id = "ITC030",
            function = "Áp dụng rubric",
            description = "Kiểm tra áp dụng rubric không phải Nháp",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template/{mã rubric \"IT Đang áp dụng\"}/apply với Từ kỳ = học kỳ đang diễn ra, không chọn Đến kỳ.",
            expected = "HTTP 409, code = 3107",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Đang áp dụng\" áp dụng cho học kỳ đang diễn ra")
    void apply_active_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate active = createActiveWithSemester(head);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", active.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rangeBody(active.getFromSemester(), null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3107));
    }

    @Test
    @Transactional
    @DisplayName("A8 - Thiếu fromSemesterId trong body: 400, code 4000")
    @IntegrationTestCase(
            id = "ITC031",
            function = "Áp dụng rubric",
            description = "Kiểm tra áp dụng rubric khi không chọn Từ kỳ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}/apply với Từ kỳ và Đến kỳ để trống.",
            expected = "HTTP 400, code = 4000",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp hợp lệ \"IT Nháp hợp lệ\"")
    void apply_missingFromSemester_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate draft = createValidDraft(head);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId()).cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rangeBody(null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000));
    }

    @Test
    @Transactional
    @DisplayName("A8 - Sinh viên áp dụng rubric: 403, code 2001")
    @SecurityTestCase(
            id = "TC-SEC-005",
            scenario = "Sinh viên áp dụng rubric chấm điểm cho học kỳ",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập",
            technique = SecurityTestCase.Technique.EP,
            given = "Đăng nhập bằng tài khoản Sinh viên; có rubric Nháp hợp lệ \"IT Nháp hợp lệ\" và học kỳ tương lai HK1",
            when = "Gửi POST /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}/apply với Từ kỳ = HK1, không chọn Đến kỳ",
            then = "HTTP 403, code = 2001")
    void apply_student_return403() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Account student = createAccount("STUDENT", "Sinh Viên");
        EvaluationTemplate draft = createValidDraft(head);
        Semester semester = createSemester(prepareFutureBase(), null);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId()).cookie(loginAs(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rangeBody(semester, null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
    }

    // ===================== A9 - Sửa khoảng học kỳ áp dụng =====================

    @Test
    @Transactional
    @DisplayName("A9 - Đặt \"Đến kỳ\" cho rubric chưa có kỳ kết thúc: học kỳ rời khoảng về null, học kỳ trong khoảng giữ nguyên")
    @IntegrationTestCase(
            id = "ITC032",
            function = "Sửa khoảng học kỳ áp dụng",
            description = "Kiểm tra đặt Đến kỳ cho rubric chưa có kỳ kết thúc",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi PATCH /evaluation-template/{mã rubric \"IT Sắp áp dụng\"}/semester-range với Từ kỳ = HK1, Đến kỳ = HK2.",
            expected = "HTTP 200, code = 1000, message \"Cập nhật thành công\".\n"
                + "Rubric có Từ kỳ HK1, Đến kỳ HK2; HK1, HK2 vẫn dùng rubric này; HK3 không còn rubric.",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Sắp áp dụng\" có Từ kỳ = HK1, chưa có Đến kỳ; HK1, HK2, HK3 (tương lai) đang dùng rubric này")
    void changeSemesterRange_setToSemester_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = prepareFutureBase();
        Semester s1 = createSemester(base, null);
        Semester s2 = createSemester(base.plusDays(150), null);
        Semester s3 = createSemester(base.plusDays(300), null);
        EvaluationTemplate scheduled = createApplied("IT Sắp áp dụng", s1, null, head);
        pointTo(scheduled, s1, s2, s3);

        mockMvc.perform(patch("/evaluation-template/{publicId}/semester-range", scheduled.getPublicId())
                        .cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rangeBody(s1, s2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật thành công"));

        EvaluationTemplate changed = templateRepository.findByPublicId(scheduled.getPublicId()).orElseThrow();
        assertThat(changed.getFromSemester().getId()).isEqualTo(s1.getId());
        assertThat(changed.getToSemester().getId()).isEqualTo(s2.getId());
        assertThat(examinerTemplateOf(s1).getId()).isEqualTo(scheduled.getId());
        assertThat(examinerTemplateOf(s2).getId()).isEqualTo(scheduled.getId());
        assertThat(examinerTemplateOf(s3)).isNull();
    }

    @Test
    @Transactional
    @DisplayName("A9 - Dời \"Từ kỳ\" muộn hơn: học kỳ đầu rời khoảng về null, học kỳ mới vào khoảng được gán")
    @IntegrationTestCase(
            id = "ITC033",
            function = "Sửa khoảng học kỳ áp dụng",
            description = "Kiểm tra dời Từ kỳ sang học kỳ muộn hơn",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi PATCH /evaluation-template/{mã rubric \"IT Sắp áp dụng\"}/semester-range với Từ kỳ = HK2, Đến kỳ = HK3.",
            expected = "HTTP 200, code = 1000.\n"
                + "HK1 không còn rubric; HK2, HK3 dùng rubric này.",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Sắp áp dụng\" áp dụng HK1 - HK2 (HK1, HK2 đang dùng rubric này); HK3 (tương lai) chưa có rubric")
    void changeSemesterRange_moveFromLater_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = prepareFutureBase();
        Semester s1 = createSemester(base, null);
        Semester s2 = createSemester(base.plusDays(150), null);
        Semester s3 = createSemester(base.plusDays(300), null);
        EvaluationTemplate scheduled = createApplied("IT Sắp áp dụng", s1, s2, head);
        pointTo(scheduled, s1, s2);

        mockMvc.perform(patch("/evaluation-template/{publicId}/semester-range", scheduled.getPublicId())
                        .cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rangeBody(s2, s3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertThat(examinerTemplateOf(s1)).isNull();
        assertThat(examinerTemplateOf(s2).getId()).isEqualTo(scheduled.getId());
        assertThat(examinerTemplateOf(s3).getId()).isEqualTo(scheduled.getId());
    }

    @Test
    @Transactional
    @DisplayName("A9 - Sửa khoảng kỳ của rubric Nháp: 409, code 3127")
    @IntegrationTestCase(
            id = "ITC034",
            function = "Sửa khoảng học kỳ áp dụng",
            description = "Kiểm tra sửa khoảng học kỳ của rubric Nháp",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi PATCH /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}/semester-range với Từ kỳ = HK1, không chọn Đến kỳ.",
            expected = "HTTP 409, code = 3127",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp hợp lệ \"IT Nháp hợp lệ\"; học kỳ tương lai HK1")
    void changeSemesterRange_draft_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate draft = createValidDraft(head);
        Semester semester = createSemester(prepareFutureBase(), null);

        mockMvc.perform(patch("/evaluation-template/{publicId}/semester-range", draft.getPublicId())
                        .cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rangeBody(semester, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3127));
    }

    @Test
    @Transactional
    @DisplayName("A9 - Kéo dài khoảng kỳ chồng lên rubric khác cùng loại: 409, code 3125")
    @IntegrationTestCase(
            id = "ITC035",
            function = "Sửa khoảng học kỳ áp dụng",
            description = "Kiểm tra kéo dài khoảng học kỳ chồng lên rubric khác cùng loại",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi PATCH /evaluation-template/{mã rubric \"IT Rubric trước\"}/semester-range với Từ kỳ = HK1, Đến kỳ = HK3.",
            expected = "HTTP 409, code = 3125, message có nêu tên \"IT Rubric sau\".",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Rubric trước\" áp dụng HK1 - HK1; rubric \"IT Rubric sau\" có Từ kỳ = HK2, chưa có Đến kỳ; HK1, HK2, HK3 là học kỳ tương lai liên tiếp")
    void changeSemesterRange_overlap_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = prepareFutureBase();
        Semester s1 = createSemester(base, null);
        Semester s2 = createSemester(base.plusDays(150), null);
        Semester s3 = createSemester(base.plusDays(300), null);
        EvaluationTemplate first = createApplied("IT Rubric trước", s1, s1, head);
        createApplied("IT Rubric sau", s2, null, head);

        mockMvc.perform(patch("/evaluation-template/{publicId}/semester-range", first.getPublicId())
                        .cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rangeBody(s1, s3)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3125))
                .andExpect(jsonPath("$.message").value(containsString("IT Rubric sau")));
    }

    @Test
    @Transactional
    @DisplayName("A9 - \"Đến kỳ\" bắt đầu trước \"Từ kỳ\": 400, code 3124")
    @IntegrationTestCase(
            id = "ITC036",
            function = "Sửa khoảng học kỳ áp dụng",
            description = "Kiểm tra sửa khoảng học kỳ khi Đến kỳ bắt đầu trước Từ kỳ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi PATCH /evaluation-template/{mã rubric \"IT Sắp áp dụng\"}/semester-range với Từ kỳ = HK2, Đến kỳ = HK1.",
            expected = "HTTP 400, code = 3124",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Sắp áp dụng\" có Từ kỳ = HK2, chưa có Đến kỳ; HK1 bắt đầu trước HK2")
    void changeSemesterRange_toBeforeFrom_return400() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = prepareFutureBase();
        Semester s1 = createSemester(base, null);
        Semester s2 = createSemester(base.plusDays(150), null);
        EvaluationTemplate scheduled = createApplied("IT Sắp áp dụng", s2, null, head);

        mockMvc.perform(patch("/evaluation-template/{publicId}/semester-range", scheduled.getPublicId())
                        .cookie(loginAs(head))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rangeBody(s2, s1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3124));
    }

    // ===================== A10 - Hủy áp dụng =====================

    @Test
    @Transactional
    @DisplayName("A10 - Hủy áp dụng: rubric về Nháp, học kỳ trong khoảng về null, không tự gán rubric khác")
    @IntegrationTestCase(
            id = "ITC037",
            function = "Hủy áp dụng rubric",
            description = "Kiểm tra hủy áp dụng rubric sắp áp dụng",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template/{mã rubric \"IT Sắp áp dụng\"}/cancel-apply.",
            expected = "HTTP 200, code = 1000, message \"Hủy áp dụng thành công\".\n"
                + "Rubric không còn Từ kỳ / Đến kỳ (về Nháp); HK1, HK2 không còn rubric (không tự gán rubric khác).",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Sắp áp dụng\" áp dụng HK1 - HK2 (tương lai), HK1, HK2 đang dùng rubric này")
    void cancelApply_scheduled_return200() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        LocalDate base = prepareFutureBase();
        Semester s1 = createSemester(base, null);
        Semester s2 = createSemester(base.plusDays(150), null);
        EvaluationTemplate scheduled = createApplied("IT Sắp áp dụng", s1, s2, head);
        pointTo(scheduled, s1, s2);

        mockMvc.perform(post("/evaluation-template/{publicId}/cancel-apply", scheduled.getPublicId())
                        .cookie(loginAs(head)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Hủy áp dụng thành công"));

        EvaluationTemplate cancelled = templateRepository.findByPublicId(scheduled.getPublicId()).orElseThrow();
        assertThat(cancelled.getFromSemester()).isNull();
        assertThat(cancelled.getToSemester()).isNull();
        assertThat(examinerTemplateOf(s1)).isNull();
        assertThat(examinerTemplateOf(s2)).isNull();
    }

    @Test
    @Transactional
    @DisplayName("A10 - Hủy áp dụng rubric Nháp: 409, code 3127")
    @IntegrationTestCase(
            id = "ITC038",
            function = "Hủy áp dụng rubric",
            description = "Kiểm tra hủy áp dụng rubric Nháp",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template/{mã rubric \"IT Nháp hợp lệ\"}/cancel-apply.",
            expected = "HTTP 409, code = 3127",
            precondition = "Tài khoản Trưởng bộ môn; rubric Nháp hợp lệ \"IT Nháp hợp lệ\"")
    void cancelApply_draft_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        EvaluationTemplate draft = createValidDraft(head);

        mockMvc.perform(post("/evaluation-template/{publicId}/cancel-apply", draft.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3127));
    }

    @Test
    @Transactional
    @DisplayName("A10 - Hủy áp dụng rubric Hết áp dụng: 409, code 3127")
    @IntegrationTestCase(
            id = "ITC039",
            function = "Hủy áp dụng rubric",
            description = "Kiểm tra hủy áp dụng rubric đã hết áp dụng",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template/{mã rubric \"IT Hết áp dụng\"}/cancel-apply.",
            expected = "HTTP 409, code = 3127",
            precondition = "Tài khoản Trưởng bộ môn; rubric \"IT Hết áp dụng\" áp dụng cho 1 học kỳ đã kết thúc")
    void cancelApply_expired_return409() throws Exception {
        Account head = createAccount("HEAD_OF_MAJOR", "Trưởng Ngành");
        Semester ended = createEndedSemester();
        EvaluationTemplate expired = createApplied("IT Hết áp dụng", ended, ended, head);

        mockMvc.perform(post("/evaluation-template/{publicId}/cancel-apply", expired.getPublicId()).cookie(loginAs(head)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3127));
    }
}
