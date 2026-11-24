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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) chức năng Quản lý biên bản bảo vệ của Thư ký hội đồng
 * (/lecturer/defense/councils/{hội đồng}?tab=grading → "Lập & Nộp biên bản", ?tab=summary → cột Biên bản).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/defense/QuanLyBienBanBaoVe.lecturer.spec.ts
 * (ITC328–ITC332, TC-SEC-109–TC-SEC-111). ITC333–ITC340 và TC-SEC-112 CHỈ chạy ở đây: lưu nháp / chốt biên bản
 * thành công tạo bản ghi không có API xóa (không dọn được bằng API), và .env.e2e chưa có tài khoản Chủ tịch
 * của "HD KTPM 01". MockMvc tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Quản lý biên bản bảo vệ",
        sheet = "QuanLyBienBanBaoVe",
        requirement = "Thư ký hội đồng lập, lưu nháp và nộp (chốt) biên bản bảo vệ cho từng sinh viên; các thành viên Hội đồng xem biên bản",
        description = "Màn hình Hội đồng của tôi → tab Chấm điểm / Tổng hợp → hộp thoại Biên bản bảo vệ (/lecturer/defense/councils)",
        precondition = "\"HD KTPM 01\" đã công bố; \"SV3 Test Mới\" (99B14003) đã xếp ca bảo vệ, chưa có biên bản; "
                + "\"SV1 Test Đạt\" (99B14001) đã hoàn tất bảo vệ, biên bản đã chốt")
class QuanLyBienBanBaoVeIntegrationTest {

    private static final String FN_VIEW = "Xem biên bản bảo vệ";
    private static final String FN_SAVE = "Lưu nháp biên bản bảo vệ";
    private static final String FN_FINALIZE = "Nộp (chốt) biên bản bảo vệ";

    private static final String SECRETARY = "Nguyễn Kỹ thuật phần mềm";
    private static final String CHAIR = "Lê Hoàng Nam";
    private static final String NEW_CODE = "99B14003";
    private static final String DONE_CODE = "99B14001";

    private static final String SUMMARY = "ITC Sinh viên trình bày kiến trúc hệ thống và demo chức năng chính";
    private static final String QA = "ITC Câu hỏi 1: Vì sao chọn Spring Boot? – Trả lời: dễ triển khai";
    private static final String CONCLUSION = "ITC Hội đồng đánh giá đồ án đạt yêu cầu";
    private static final String REQUIREMENT = "ITC Bổ sung chương kiểm thử";

    private static final String COUNCIL_STATE = "\"HD KTPM 01\" đã công bố, gồm Chủ tịch \"Lê Hoàng Nam\", Thư ký \"Nguyễn Kỹ thuật phần mềm\", "
            + "Ủy viên \"Lê Văn Khoa\", \"Hoàng Thị Yến\", \"Lý Thị Thanh Thảo\"";
    private static final String PRE_BASE = "Giảng viên \"Nguyễn Kỹ thuật phần mềm\" (Thư ký) đã đăng nhập. " + COUNCIL_STATE;
    private static final String NEW_STATE = "sinh viên \"SV3 Test Mới\" (99B14003) đã đạt phản biện, đã xếp ca bảo vệ, chưa có biên bản";
    private static final String PRE_NEW = PRE_BASE + "; " + NEW_STATE;
    private static final String PRE_DONE = PRE_BASE + "; sinh viên \"SV1 Test Đạt\" (99B14001) đã hoàn tất bảo vệ, biên bản đã được Thư ký chốt";
    private static final String PRE_CHAIR = "Giảng viên \"Lê Hoàng Nam\" (Chủ tịch) đã đăng nhập. " + COUNCIL_STATE + "; " + NEW_STATE;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie secretary;
    private final Map<String, String> assignmentIds = new HashMap<>();

    @BeforeEach
    void setUp() throws Exception {
        secretary = cookieOfTeacher(SECRETARY);
        String councilId = null;
        for (JsonNode c : body(mockMvc.perform(get("/defense-council/my").cookie(secretary)).andReturn()).path("data")) {
            if ("HD KTPM 01".equals(c.path("name").asText())) councilId = c.path("councilPublicId").asText();
        }
        assertThat(councilId).isNotBlank();
        JsonNode board = body(mockMvc.perform(get("/defense-council/" + councilId + "/council-evaluation").cookie(secretary)).andReturn()).path("data");
        for (JsonNode s : board.path("students")) assignmentIds.put(s.path("studentCode").asText(), s.path("defenseAssignmentPublicId").asText());
        assertThat(assignmentIds).containsKeys(NEW_CODE, DONE_CODE);
        assertThat(minutesOf(NEW_CODE)).as("Tiền điều kiện: 99B14003 chưa có biên bản").isNull();
        assertThat(minutesOf(DONE_CODE).get("status")).isEqualTo("FINALIZED");
    }

    // ================================================================ Xem

    @Test
    @IntegrationTestCase(id = "ITC328", function = FN_VIEW,
            description = "Kiểm tra Thư ký mở biên bản của sinh viên chưa lập biên bản",
            procedure = "1. Đăng nhập vai trò Thư ký hội đồng.\n2. Gọi GET /defense-assignment/{mã phân công của 99B14003}/defense-minutes.",
            expected = "1. HTTP 200, code = 1000.\n2. Biên bản của \"SV3 Test Mới\" (99B14003) chưa được lập, Thư ký được phép chỉnh sửa.\n"
                    + "3. Dữ liệu: sinh viên 99B14003 vẫn chưa có biên bản.",
            precondition = PRE_NEW)
    void ITC328_viewNewMinutes() throws Exception {
        JsonNode d = expect(getMinutes(secretary, NEW_CODE), 200, 1000).path("data");
        assertThat(d.path("studentCode").asText()).isEqualTo(NEW_CODE);
        assertThat(d.path("studentName").asText()).isEqualTo("SV3 Test Mới");
        assertThat(d.path("minutesPublicId").isMissingNode() || d.path("minutesPublicId").isNull()).isTrue();
        assertThat(d.path("editable").asBoolean()).isTrue();
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    @Test
    @IntegrationTestCase(id = "ITC329", function = FN_VIEW,
            description = "Kiểm tra Thư ký xem biên bản đã chốt của sinh viên đã hoàn tất bảo vệ",
            procedure = "1. Đăng nhập vai trò Thư ký hội đồng.\n2. Gọi GET /defense-assignment/{mã phân công của 99B14001}/defense-minutes.",
            expected = "1. HTTP 200, code = 1000.\n2. Biên bản của \"SV1 Test Đạt\" (99B14001) ở trạng thái đã chốt, do \"Nguyễn Kỹ thuật phần mềm\" lập, "
                    + "không được chỉnh sửa; nội dung trình bày đúng như đã lưu.\n3. Dữ liệu: biên bản của 99B14001 vẫn ở trạng thái đã chốt.",
            precondition = PRE_DONE)
    void ITC329_viewFinalizedMinutes() throws Exception {
        JsonNode d = expect(getMinutes(secretary, DONE_CODE), 200, 1000).path("data");
        assertThat(d.path("status").asText()).isEqualTo("FINALIZED");
        assertThat(d.path("secretaryName").asText()).isEqualTo(SECRETARY);
        assertThat(d.path("editable").asBoolean()).isFalse();
        Map<String, Object> db = minutesOf(DONE_CODE);
        assertThat(d.path("presentationSummary").asText()).isEqualTo(db.get("presentation_summary"));
        assertThat(db.get("status")).isEqualTo("FINALIZED");
    }

    @Test
    @IntegrationTestCase(id = "ITC340", function = FN_VIEW,
            description = "Kiểm tra Chủ tịch xem biên bản ở chế độ chỉ xem (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Chủ tịch hội đồng (\"Lê Hoàng Nam\").\n2. Gọi GET /defense-assignment/{mã phân công của 99B14003}/defense-minutes.",
            expected = "1. HTTP 200, code = 1000.\n2. Biên bản của \"SV3 Test Mới\" (99B14003) chưa được lập, Chủ tịch không được chỉnh sửa.",
            precondition = PRE_CHAIR)
    void ITC340_chairViewOnly() throws Exception {
        JsonNode d = expect(getMinutes(cookieOfTeacher(CHAIR), NEW_CODE), 200, 1000).path("data");
        assertThat(d.path("studentCode").asText()).isEqualTo(NEW_CODE);
        assertThat(d.path("editable").asBoolean()).isFalse();
    }

    // ================================================================ Lưu nháp

    @Test
    @IntegrationTestCase(id = "ITC333", function = FN_SAVE,
            description = "Kiểm tra Thư ký lưu nháp biên bản lần đầu (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Thư ký hội đồng.\n"
                    + "2. Gọi PUT /defense-assignment/{mã phân công của 99B14003}/defense-minutes với Nội dung bảo vệ \"" + SUMMARY
                    + "\", Phần trả lời câu hỏi \"" + QA + "\", Kết luận \"" + CONCLUSION + "\", có yêu cầu chỉnh sửa \"" + REQUIREMENT + "\".",
            expected = "1. HTTP 200, code = 1000, message \"Lưu nháp biên bản bảo vệ thành công\".\n"
                    + "2. Sinh viên 99B14003 có biên bản ở trạng thái nháp, do \"Nguyễn Kỹ thuật phần mềm\" lập, lưu đúng 3 nội dung và yêu cầu chỉnh sửa đã nhập.",
            precondition = PRE_NEW)
    void ITC333_saveDraft() throws Exception {
        JsonNode res = expect(save(secretary, NEW_CODE, SUMMARY, QA, CONCLUSION, true, REQUIREMENT), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lưu nháp biên bản bảo vệ thành công");
        Map<String, Object> db = minutesOf(NEW_CODE);
        assertThat(db.get("status")).isEqualTo("DRAFT");
        assertThat(db.get("secretary_name")).isEqualTo(SECRETARY);
        assertThat(db.get("presentation_summary")).isEqualTo(SUMMARY);
        assertThat(db.get("qa_content")).isEqualTo(QA);
        assertThat(db.get("council_conclusion")).isEqualTo(CONCLUSION);
        assertThat(db.get("revision_required")).isEqualTo(true);
        assertThat(db.get("revision_requirement")).isEqualTo(REQUIREMENT);
    }

    @Test
    @IntegrationTestCase(id = "ITC334", function = FN_SAVE,
            description = "Kiểm tra lưu nháp khi chọn không yêu cầu chỉnh sửa nhưng vẫn gửi nội dung yêu cầu (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Thư ký hội đồng.\n"
                    + "2. Gọi PUT /defense-assignment/{mã phân công của 99B14003}/defense-minutes với đủ 3 nội dung, chọn không yêu cầu chỉnh sửa, "
                    + "nội dung yêu cầu \"" + REQUIREMENT + "\".",
            expected = "1. HTTP 200, code = 1000, message \"Lưu nháp biên bản bảo vệ thành công\".\n"
                    + "2. Biên bản của 99B14003 ghi không yêu cầu chỉnh sửa và không lưu nội dung yêu cầu.",
            precondition = PRE_NEW)
    void ITC334_saveDraft_noRevisionDropsRequirement() throws Exception {
        JsonNode res = expect(save(secretary, NEW_CODE, SUMMARY, QA, CONCLUSION, false, REQUIREMENT), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lưu nháp biên bản bảo vệ thành công");
        Map<String, Object> db = minutesOf(NEW_CODE);
        assertThat(db.get("revision_required")).isEqualTo(false);
        assertThat(db.get("revision_requirement")).isNull();
    }

    @Test
    @IntegrationTestCase(id = "ITC338", function = FN_SAVE,
            description = "Kiểm tra sửa biên bản đã chốt (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Thư ký hội đồng.\n"
                    + "2. Gọi PUT /defense-assignment/{mã phân công của 99B14003}/defense-minutes với đủ nội dung, chọn không yêu cầu chỉnh sửa, rồi gọi PATCH .../defense-minutes/finalize.\n"
                    + "3. Gọi lại PUT /defense-assignment/{mã phân công của 99B14003}/defense-minutes với Kết luận \"ITC Kết luận sửa sau khi chốt\".",
            expected = "1. Bước 2 thành công, biên bản đã chốt.\n"
                    + "2. Bước 3: HTTP 409, code = 3151, message \"Biên bản bảo vệ đã được chốt, không thể chỉnh sửa\".\n"
                    + "3. Kết luận trong biên bản vẫn là \"" + CONCLUSION + "\".",
            precondition = PRE_NEW)
    void ITC338_editFinalized() throws Exception {
        expect(save(secretary, NEW_CODE, SUMMARY, QA, CONCLUSION, false, null), 200, 1000);
        expect(finalize(secretary, NEW_CODE), 200, 1000);
        JsonNode res = expect(save(secretary, NEW_CODE, SUMMARY, QA, "ITC Kết luận sửa sau khi chốt", false, null), 409, 3151);
        assertThat(res.path("message").asText()).isEqualTo("Biên bản bảo vệ đã được chốt, không thể chỉnh sửa");
        assertThat(minutesOf(NEW_CODE).get("council_conclusion")).isEqualTo(CONCLUSION);
    }

    @Test
    @IntegrationTestCase(id = "ITC339", function = FN_SAVE,
            description = "Kiểm tra lưu biên bản của sinh viên đã hoàn tất bảo vệ (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Thư ký hội đồng.\n"
                    + "2. Gọi PUT /defense-assignment/{mã phân công của 99B14001}/defense-minutes với Kết luận \"ITC Kết luận mới\".",
            expected = "1. HTTP 409, code = 3149, message \"Sinh viên chưa đạt phản biện, đã hoàn tất bảo vệ hoặc không còn thực hiện đồ án, "
                    + "không thể thao tác chấm điểm / biên bản bảo vệ\".\n2. Biên bản của 99B14001 không đổi.",
            precondition = PRE_DONE)
    void ITC339_saveCompletedStudent() throws Exception {
        Map<String, Object> before = minutesOf(DONE_CODE);
        JsonNode res = expect(save(secretary, DONE_CODE, SUMMARY, QA, "ITC Kết luận mới", false, null), 409, 3149);
        assertThat(res.path("message").asText()).isEqualTo("Sinh viên chưa đạt phản biện, đã hoàn tất bảo vệ hoặc không còn thực hiện đồ án, "
                + "không thể thao tác chấm điểm / biên bản bảo vệ");
        assertThat(minutesOf(DONE_CODE)).isEqualTo(before);
    }

    // ================================================================ Nộp (chốt)

    @Test
    @IntegrationTestCase(id = "ITC330", function = FN_FINALIZE,
            description = "Kiểm tra nộp biên bản khi chưa nhập nội dung nào",
            procedure = "1. Đăng nhập vai trò Thư ký hội đồng.\n"
                    + "2. Gọi PUT /defense-assignment/{mã phân công của 99B14003}/defense-minutes với mọi nội dung để trống, chưa chọn có/không yêu cầu chỉnh sửa.\n"
                    + "3. Gọi PATCH /defense-assignment/{mã phân công của 99B14003}/defense-minutes/finalize.",
            expected = "1. Bước 2: HTTP 200, code = 1000.\n"
                    + "2. Bước 3: HTTP 400, code = 3152, message \"Biên bản phải có đủ tóm tắt trình bày, nội dung hỏi đáp và kết luận của Hội đồng trước khi chốt\".\n"
                    + "3. Biên bản của 99B14003 vẫn ở trạng thái nháp.",
            precondition = PRE_NEW)
    void ITC330_finalize_empty() throws Exception {
        expect(save(secretary, NEW_CODE, null, null, null, null, null), 200, 1000);
        JsonNode res = expect(finalize(secretary, NEW_CODE), 400, 3152);
        assertThat(res.path("message").asText())
                .isEqualTo("Biên bản phải có đủ tóm tắt trình bày, nội dung hỏi đáp và kết luận của Hội đồng trước khi chốt");
        assertThat(minutesOf(NEW_CODE).get("status")).isEqualTo("DRAFT");
    }

    @Test
    @IntegrationTestCase(id = "ITC331", function = FN_FINALIZE,
            description = "Kiểm tra nộp biên bản khi chọn có yêu cầu chỉnh sửa nhưng không nhập nội dung yêu cầu",
            procedure = "1. Đăng nhập vai trò Thư ký hội đồng.\n"
                    + "2. Gọi PUT /defense-assignment/{mã phân công của 99B14003}/defense-minutes với Nội dung bảo vệ \"" + SUMMARY
                    + "\", Phần trả lời câu hỏi \"" + QA + "\", Kết luận \"" + CONCLUSION + "\", chọn có yêu cầu chỉnh sửa, nội dung yêu cầu để trống.\n"
                    + "3. Gọi PATCH /defense-assignment/{mã phân công của 99B14003}/defense-minutes/finalize.",
            expected = "1. Bước 2: HTTP 200, code = 1000.\n"
                    + "2. Bước 3: HTTP 400, code = 3154, message \"Phải nhập nội dung Hội đồng yêu cầu chỉnh sửa khi chọn sinh viên phải nộp lại báo cáo\".\n"
                    + "3. Biên bản của 99B14003 vẫn ở trạng thái nháp.",
            precondition = PRE_NEW)
    void ITC331_finalize_revisionRequirementMissing() throws Exception {
        expect(save(secretary, NEW_CODE, SUMMARY, QA, CONCLUSION, true, null), 200, 1000);
        JsonNode res = expect(finalize(secretary, NEW_CODE), 400, 3154);
        assertThat(res.path("message").asText())
                .isEqualTo("Phải nhập nội dung Hội đồng yêu cầu chỉnh sửa khi chọn sinh viên phải nộp lại báo cáo");
        assertThat(minutesOf(NEW_CODE).get("status")).isEqualTo("DRAFT");
    }

    @Test
    @IntegrationTestCase(id = "ITC332", function = FN_FINALIZE,
            description = "Kiểm tra không xác nhận nộp thì biên bản không được lưu",
            procedure = "1. Đăng nhập vai trò Thư ký hội đồng.\n"
                    + "2. Không gọi API lưu / chốt; gọi lại GET /defense-assignment/{mã phân công của 99B14003}/defense-minutes.",
            expected = "1. HTTP 200, code = 1000.\n2. Biên bản của 99B14003 vẫn chưa được lập, Thư ký vẫn được phép chỉnh sửa.\n"
                    + "3. Dữ liệu: sinh viên 99B14003 vẫn chưa có biên bản.",
            precondition = PRE_NEW)
    void ITC332_noConfirmKeepsNothing() throws Exception {
        JsonNode d = expect(getMinutes(secretary, NEW_CODE), 200, 1000).path("data");
        assertThat(d.path("minutesPublicId").isMissingNode() || d.path("minutesPublicId").isNull()).isTrue();
        assertThat(d.path("editable").asBoolean()).isTrue();
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    @Test
    @IntegrationTestCase(id = "ITC335", function = FN_FINALIZE,
            description = "Kiểm tra chốt biên bản khi Thư ký chưa lập biên bản (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Thư ký hội đồng.\n2. Gọi PATCH /defense-assignment/{mã phân công của 99B14003}/defense-minutes/finalize.",
            expected = "1. HTTP 404, code = 3150, message \"Thư ký chưa lập biên bản bảo vệ cho sinh viên này\".\n2. Sinh viên 99B14003 vẫn chưa có biên bản.",
            precondition = PRE_NEW)
    void ITC335_finalize_notCreated() throws Exception {
        JsonNode res = expect(finalize(secretary, NEW_CODE), 404, 3150);
        assertThat(res.path("message").asText()).isEqualTo("Thư ký chưa lập biên bản bảo vệ cho sinh viên này");
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    @Test
    @IntegrationTestCase(id = "ITC336", function = FN_FINALIZE,
            description = "Kiểm tra chốt biên bản khi chưa chọn có/không yêu cầu chỉnh sửa (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Thư ký hội đồng.\n"
                    + "2. Gọi PUT /defense-assignment/{mã phân công của 99B14003}/defense-minutes với đủ 3 nội dung, chưa chọn có/không yêu cầu chỉnh sửa.\n"
                    + "3. Gọi PATCH /defense-assignment/{mã phân công của 99B14003}/defense-minutes/finalize.",
            expected = "1. Bước 2: HTTP 200, code = 1000.\n"
                    + "2. Bước 3: HTTP 400, code = 3153, message \"Phải chọn sinh viên có phải chỉnh sửa và nộp lại báo cáo sau bảo vệ hay không trước khi chốt biên bản\".\n"
                    + "3. Biên bản của 99B14003 vẫn ở trạng thái nháp.",
            precondition = PRE_NEW)
    void ITC336_finalize_revisionFlagMissing() throws Exception {
        expect(save(secretary, NEW_CODE, SUMMARY, QA, CONCLUSION, null, null), 200, 1000);
        JsonNode res = expect(finalize(secretary, NEW_CODE), 400, 3153);
        assertThat(res.path("message").asText())
                .isEqualTo("Phải chọn sinh viên có phải chỉnh sửa và nộp lại báo cáo sau bảo vệ hay không trước khi chốt biên bản");
        assertThat(minutesOf(NEW_CODE).get("status")).isEqualTo("DRAFT");
    }

    @Test
    @IntegrationTestCase(id = "ITC337", function = FN_FINALIZE,
            description = "Kiểm tra Thư ký nộp (chốt) biên bản đủ nội dung (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Thư ký hội đồng.\n"
                    + "2. Gọi PUT /defense-assignment/{mã phân công của 99B14003}/defense-minutes với Nội dung bảo vệ \"" + SUMMARY
                    + "\", Phần trả lời câu hỏi \"" + QA + "\", Kết luận \"" + CONCLUSION + "\", có yêu cầu chỉnh sửa \"" + REQUIREMENT + "\".\n"
                    + "3. Gọi PATCH /defense-assignment/{mã phân công của 99B14003}/defense-minutes/finalize.\n"
                    + "4. Gọi GET /defense-assignment/{mã phân công của 99B14003}/defense-minutes.",
            expected = "1. Bước 2: HTTP 200, code = 1000.\n"
                    + "2. Bước 3: HTTP 200, code = 1000, message \"Chốt biên bản bảo vệ thành công\".\n"
                    + "3. Bước 4: biên bản ở trạng thái đã chốt, có thời điểm chốt, không được chỉnh sửa nữa.\n"
                    + "4. Dữ liệu: biên bản của 99B14003 đã chốt, có thời điểm chốt.",
            precondition = PRE_NEW)
    void ITC337_finalize_success() throws Exception {
        expect(save(secretary, NEW_CODE, SUMMARY, QA, CONCLUSION, true, REQUIREMENT), 200, 1000);
        JsonNode res = expect(finalize(secretary, NEW_CODE), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Chốt biên bản bảo vệ thành công");
        JsonNode d = expect(getMinutes(secretary, NEW_CODE), 200, 1000).path("data");
        assertThat(d.path("status").asText()).isEqualTo("FINALIZED");
        assertThat(d.path("finalizedAt").isNull() || d.path("finalizedAt").isMissingNode()).isFalse();
        assertThat(d.path("editable").asBoolean()).isFalse();
        Map<String, Object> db = minutesOf(NEW_CODE);
        assertThat(db.get("status")).isEqualTo("FINALIZED");
        assertThat(db.get("finalized_at")).isNotNull();
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-109", scenario = "Sinh viên gọi API lưu biên bản bảo vệ",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập", technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản Sinh viên",
            when = "PUT /defense-assignment/{mã phân công của 99B14003}/defense-minutes bằng phiên Sinh viên",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; sinh viên 99B14003 vẫn chưa có biên bản")
    void TC_SEC_109_student_saveMinutes() throws Exception {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1", Long.class);
        JsonNode res = expect(save(cookieOf(ids.get(0)), NEW_CODE, SUMMARY, QA, CONCLUSION, false, null), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-110", scenario = "Chưa đăng nhập gọi API chốt biên bản bảo vệ",
            roleSession = "Chưa đăng nhập (không có cookie phiên)", technique = Technique.EP,
            given = "Không gửi cookie đăng nhập",
            when = "PATCH /defense-assignment/{mã phân công của 99B14003}/defense-minutes/finalize",
            then = "HTTP 401, code = 2000; sinh viên 99B14003 vẫn chưa có biên bản")
    void TC_SEC_110_anonymous_finalize() throws Exception {
        expect(finalize(null, NEW_CODE), 401, 2000);
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-111", scenario = "Giảng viên không thuộc Hội đồng gọi API lưu biên bản bảo vệ",
            roleSession = "Giảng viên hướng dẫn (SUPERVISOR) không là thành viên \"HD KTPM 01\", đã đăng nhập", technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản giảng viên không thuộc \"HD KTPM 01\"",
            when = "PUT /defense-assignment/{mã phân công của 99B14003}/defense-minutes bằng phiên giảng viên đó",
            then = "HTTP 403, code = 3120, message \"Bạn không phải là thành viên của Hội đồng này\"; sinh viên 99B14003 vẫn chưa có biên bản")
    void TC_SEC_111_outsider_saveMinutes() throws Exception {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN teacher t ON t.account_id = a.id "
                + "JOIN user_role ur ON ur.user_id = a.id WHERE ur.role_name = 'SUPERVISOR' AND a.status = 1 "
                + "AND t.id NOT IN (SELECT m.teacher_id FROM defense_council_member m JOIN defense_council dc ON dc.id = m.council_id "
                + "WHERE dc.code = 'KTPM202601') ORDER BY a.id LIMIT 1", Long.class);
        assertThat(ids).as("Không có giảng viên ngoài HD KTPM 01").hasSize(1);
        JsonNode res = expect(save(cookieOf(ids.get(0)), NEW_CODE, SUMMARY, QA, CONCLUSION, false, null), 403, 3120);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không phải là thành viên của Hội đồng này");
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-112", scenario = "Chủ tịch hội đồng gọi API lưu biên bản bảo vệ (chỉ chạy MockMvc)",
            roleSession = "Chủ tịch hội đồng \"HD KTPM 01\" (\"Lê Hoàng Nam\"), đã đăng nhập", technique = Technique.DECISION_TABLE,
            given = "Đăng nhập bằng tài khoản Chủ tịch của \"HD KTPM 01\"",
            when = "PUT /defense-assignment/{mã phân công của 99B14003}/defense-minutes bằng phiên Chủ tịch",
            then = "HTTP 403, code = 3146, message \"Vai trò của bạn trong Hội đồng không có quyền thực hiện thao tác này\"; sinh viên 99B14003 vẫn chưa có biên bản")
    void TC_SEC_112_chair_saveMinutes() throws Exception {
        JsonNode res = expect(save(cookieOfTeacher(CHAIR), NEW_CODE, SUMMARY, QA, CONCLUSION, false, null), 403, 3146);
        assertThat(res.path("message").asText()).isEqualTo("Vai trò của bạn trong Hội đồng không có quyền thực hiện thao tác này");
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    // ================================================================ helpers

    private Cookie cookieOfTeacher(String fullName) {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN teacher t ON t.account_id = a.id "
                + "JOIN defense_council_member m ON m.teacher_id = t.id JOIN defense_council dc ON dc.id = m.council_id "
                + "WHERE dc.code = 'KTPM202601' AND CONCAT(a.first_name, ' ', a.last_name) = ?", Long.class, fullName);
        assertThat(ids).as("Không có thành viên " + fullName).hasSize(1);
        return cookieOf(ids.get(0));
    }

    private Cookie cookieOf(Long accountId) {
        Account account = accountRepository.findByIdAndStatus(accountId).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    private MvcResult getMinutes(Cookie cookie, String studentCode) throws Exception {
        return mockMvc.perform(withCookie(get(minutesPath(studentCode)), cookie)).andReturn();
    }

    private MvcResult save(Cookie cookie, String studentCode, String summary, String qa, String conclusion,
                           Boolean revisionRequired, String requirement) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("presentationSummary", summary);
        req.put("qaContent", qa);
        req.put("councilConclusion", conclusion);
        req.put("revisionRequired", revisionRequired);
        req.put("revisionRequirement", requirement);
        return mockMvc.perform(withCookie(put(minutesPath(studentCode)).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)), cookie)).andReturn();
    }

    private MvcResult finalize(Cookie cookie, String studentCode) throws Exception {
        return mockMvc.perform(withCookie(patch(minutesPath(studentCode) + "/finalize"), cookie)).andReturn();
    }

    private MockHttpServletRequestBuilder withCookie(MockHttpServletRequestBuilder req, Cookie cookie) {
        return cookie == null ? req : req.cookie(cookie);
    }

    private String minutesPath(String studentCode) {
        return "/defense-assignment/" + assignmentIds.get(studentCode) + "/defense-minutes";
    }

    // Biên bản của sinh viên đọc thẳng DB sau khi đẩy thay đổi JPA (vẫn rollback); null = chưa có biên bản
    private Map<String, Object> minutesOf(String studentCode) {
        entityManager.flush();
        entityManager.clear();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT dm.status, dm.presentation_summary, dm.qa_content, "
                + "dm.council_conclusion, dm.revision_required, dm.revision_requirement, dm.finalized_at, "
                + "CONCAT(sa.first_name, ' ', sa.last_name) AS secretary_name FROM defense_minutes dm "
                + "JOIN teacher st ON st.id = dm.secretary_id JOIN account sa ON sa.id = st.account_id "
                + "JOIN defense_assignment d ON d.id = dm.defense_assignment_id JOIN thesis_topic tt ON tt.id = d.thesis_topic_id "
                + "JOIN student s ON s.id = tt.student_id WHERE s.student_code = ?", studentCode);
        return rows.isEmpty() ? null : rows.get(0);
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
