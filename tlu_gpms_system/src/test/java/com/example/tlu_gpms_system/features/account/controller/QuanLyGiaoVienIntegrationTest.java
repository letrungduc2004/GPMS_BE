package com.example.tlu_gpms_system.features.account.controller;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình Quản lý giảng viên của Trưởng bộ môn.
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/account/QuanLyGiaoVien.lecturer.spec.ts.
 * Chạy trên DB local thật; mỗi test nằm trong 1 transaction và tự rollback, dữ liệu test có mã ITCGV9xxx.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Quản lý giảng viên",
        sheet = "QuanLyGiaoVien",
        requirement = "Trưởng bộ môn xem, tìm kiếm, thêm, sửa, xóa và import giảng viên trong phạm vi ngành mình phụ trách",
        description = "Màn hình Quản lý giảng viên (/department/lecturer-management)",
        precondition = "Trưởng bộ môn phụ trách ngành Kỹ thuật phần mềm; có tài khoản Admin và Sinh viên đang hoạt động")
class QuanLyGiaoVienIntegrationTest {

    private static final String FN_LIST = "Xem danh sách giảng viên";
    private static final String FN_DETAIL = "Xem chi tiết giảng viên";
    private static final String FN_CREATE = "Thêm giảng viên";
    private static final String FN_UPDATE = "Cập nhật giảng viên";
    private static final String FN_DELETE = "Xóa giảng viên";
    private static final String FN_IMPORT = "Import giảng viên";

    private static final String PRE_T1 = "Trưởng bộ môn phụ trách ngành \"Kỹ thuật phần mềm\"; giảng viên trong trường "
            + "\"Nguyễn Văn Kiểm\" (mã ITCGV9001, itc.gv9001@tlu.edu.vn, 0999000001, TS., ngành Kỹ thuật phần mềm) đã có trong hệ thống";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private AuthenticationService authenticationService;

    private Cookie tbm;
    private Cookie admin;
    private String ownMajorId;
    private String ownMajorName;
    private String otherMajorId;

    @BeforeEach
    void setUp() throws Exception {
        tbm = cookieOf(firstAccountId(
                "SELECT a.id FROM account a JOIN major m ON m.head_account_id = a.id "
                        + "JOIN user_role ur ON ur.user_id = a.id "
                        + "WHERE ur.role_name = 'HEAD_OF_MAJOR' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        admin = cookieOf(firstAccountId(
                "SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                        + "WHERE ur.role_name = 'ADMIN' AND a.status = 1 ORDER BY a.id LIMIT 1"));

        JsonNode managed = body(mockMvc.perform(get("/teacher/managed-major").cookie(tbm)).andReturn()).path("data");
        ownMajorId = managed.path("publicId").asText();
        ownMajorName = managed.path("name").asText();
        JsonNode majors = body(mockMvc.perform(get("/major").cookie(tbm)).andReturn()).path("data");
        JsonNode list = majors.has("content") ? majors.path("content") : majors;
        for (JsonNode m : list) {
            if (!m.path("publicId").asText().equals(ownMajorId)) {
                otherMajorId = m.path("publicId").asText();
                break;
            }
        }
        assertThat(ownMajorId).isNotBlank();
        assertThat(otherMajorId).isNotBlank();
    }

    // ================================================================ Xem danh sách

    @Test
    @IntegrationTestCase(id = "ITC086", function = FN_LIST,
            description = "Kiểm tra lấy danh sách giảng viên thuộc ngành Trưởng bộ môn phụ trách",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /teacher/all với bộ lọc ngành \"Kỹ thuật phần mềm\".",
            expected = "1. HTTP 200, code = 1000, message \"Lấy toàn bộ danh sách giảng viên thành công\".\n"
                    + "2. Danh sách có giảng viên \"Nguyễn Văn Kiểm\" (ITCGV9001, itc.gv9001@tlu.edu.vn); mọi giảng viên trả về đều thuộc ngành Kỹ thuật phần mềm.",
            precondition = PRE_T1)
    void ITC086_listTeachers_ownMajor() throws Exception {
        seedT1();
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/all").param("majorId", ownMajorId).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy toàn bộ danh sách giảng viên thành công");
        JsonNode t1 = findByCode(res.path("data"), "ITCGV9001");
        assertThat(t1).isNotNull();
        assertThat(t1.path("name").asText()).isEqualTo("Nguyễn Văn Kiểm");
        assertThat(t1.path("email").asText()).isEqualTo("itc.gv9001@tlu.edu.vn");
        for (JsonNode t : res.path("data")) {
            assertThat(t.path("majorName").asText()).isEqualTo(ownMajorName);
        }
    }

    @Test
    @IntegrationTestCase(id = "ITC087", function = FN_LIST,
            description = "Kiểm tra tìm kiếm giảng viên theo mã giảng viên",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /teacher/all với keyword = \"ITCGV9001\" và bộ lọc ngành \"Kỹ thuật phần mềm\".",
            expected = "1. HTTP 200, code = 1000.\n2. Trả về đúng 1 giảng viên: \"Nguyễn Văn Kiểm\" (ITCGV9001).",
            precondition = PRE_T1)
    void ITC087_searchByTeacherCode() throws Exception {
        seedT1();
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/all").param("keyword", "ITCGV9001")
                .param("majorId", ownMajorId).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("data")).hasSize(1);
        assertThat(res.path("data").get(0).path("teacherCode").asText()).isEqualTo("ITCGV9001");
        assertThat(res.path("data").get(0).path("name").asText()).isEqualTo("Nguyễn Văn Kiểm");
    }

    @Test
    @IntegrationTestCase(id = "ITC088", function = FN_LIST,
            description = "Kiểm tra tìm kiếm giảng viên với từ khóa không khớp giảng viên nào",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /teacher/all với keyword = \"KHONGTONTAI9999\".",
            expected = "1. HTTP 200, code = 1000.\n2. Danh sách giảng viên rỗng.",
            precondition = "Không có giảng viên nào khớp từ khóa \"KHONGTONTAI9999\"")
    void ITC088_searchNoMatch_emptyList() throws Exception {
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/all").param("keyword", "KHONGTONTAI9999").cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("data")).isEmpty();
    }

    @Test
    @IntegrationTestCase(id = "ITC089", function = FN_LIST,
            description = "Kiểm tra lọc giảng viên ngoài trường khi không giới hạn ngành",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /teacher/all với unitType = EXTERNAL, keyword = \"ITCGV900\", không gửi bộ lọc ngành.",
            expected = "1. HTTP 200, code = 1000.\n2. Chỉ trả về giảng viên ngoài trường \"Trần Thị Hoa\" (ITCGV9002); không có \"Nguyễn Văn Kiểm\" (ITCGV9001).",
            precondition = PRE_T1 + "; giảng viên ngoài trường \"Trần Thị Hoa\" (ITCGV9002, itc.gv9002@gmail.com, Trường Đại học Bách khoa Hà Nội, không có ngành) đã có trong hệ thống")
    void ITC089_filterExternal() throws Exception {
        seedT1();
        seed("ITCGV9002", "Trần Thị", "Hoa", "itc.gv9002@gmail.com", "0999000002", "Trường Đại học Bách khoa Hà Nội", null, "ThS.");
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/all").param("unitType", "EXTERNAL")
                .param("keyword", "ITCGV900").cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("data")).hasSize(1);
        assertThat(res.path("data").get(0).path("teacherCode").asText()).isEqualTo("ITCGV9002");
        assertThat(res.path("data").get(0).path("name").asText()).isEqualTo("Trần Thị Hoa");
    }

    // ================================================================ Chi tiết

    @Test
    @IntegrationTestCase(id = "ITC090", function = FN_DETAIL,
            description = "Kiểm tra xem chi tiết thông tin một giảng viên",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /teacher/{mã định danh của giảng viên ITCGV9001}.",
            expected = "1. HTTP 200, code = 1000, message \"Lấy thông tin chi tiết giáo viên thành công\".\n"
                    + "2. Dữ liệu trả về: \"Nguyễn Văn Kiểm\", \"Trường Đại học Thủy lợi\", ngành \"Kỹ thuật phần mềm\", \"TS.\", \"0999000001\", \"itc.gv9001@tlu.edu.vn\".",
            precondition = PRE_T1)
    void ITC090_teacherDetail() throws Exception {
        seedT1();
        Teacher t1 = teacher("ITCGV9001");
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/" + t1.getPublicId()).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy thông tin chi tiết giáo viên thành công");
        JsonNode d = res.path("data");
        assertThat(d.path("name").asText()).isEqualTo("Nguyễn Văn Kiểm");
        assertThat(d.path("organization").asText()).isEqualTo("Trường Đại học Thủy lợi");
        assertThat(d.path("majorName").asText()).isEqualTo(ownMajorName);
        assertThat(d.path("academicTitle").asText()).isEqualTo("TS.");
        assertThat(d.path("phone").asText()).isEqualTo("0999000001");
        assertThat(d.path("email").asText()).isEqualTo("itc.gv9001@tlu.edu.vn");
    }

    // ================================================================ Thêm

    @Test
    @IntegrationTestCase(id = "ITC091", function = FN_CREATE,
            description = "Kiểm tra thêm thủ công một giảng viên trong trường với thông tin hợp lệ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi POST /teacher với mã ITCGV9011, họ \"Đỗ Thanh\", tên \"Bình\", email itc.gv9011@tlu.edu.vn, SĐT 0999000011, đơn vị \"Trường Đại học Thủy lợi\", ngành Kỹ thuật phần mềm, học vị ThS.",
            expected = "1. HTTP 200, code = 1000, message \"Thêm giáo viên thành công\".\n"
                    + "2. Giảng viên ITCGV9011 thuộc ngành Kỹ thuật phần mềm, học vị ThS., tài khoản đang hoạt động và có vai trò Giảng viên (LECTURER).",
            precondition = "Trưởng bộ môn phụ trách ngành \"Kỹ thuật phần mềm\"; mã ITCGV9011, email itc.gv9011@tlu.edu.vn, SĐT 0999000011 chưa có trong hệ thống")
    void ITC091_createInternalTeacher_success() throws Exception {
        JsonNode res = expectOk(postTeacher(tbm, payload("ITCGV9011", "Đỗ Thanh", "Bình", "itc.gv9011@tlu.edu.vn",
                "0999000011", "Trường Đại học Thủy lợi", ownMajorId, "ThS.")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Thêm giáo viên thành công");
        Teacher t = teacher("ITCGV9011");
        assertThat(t.getMajor().getName()).isEqualTo(ownMajorName);
        assertThat(t.getAcademicTitle().getAbbreviation()).isEqualTo("ThS.");
        assertThat(t.getAccount().getStatus()).isTrue();
        assertThat(t.getAccount().getRoles()).extracting(r -> r.getName()).contains("LECTURER");
    }

    @Test
    @IntegrationTestCase(id = "ITC092", function = FN_CREATE,
            description = "Kiểm tra thêm thủ công một giảng viên ngoài trường (email @gmail.com) không có ngành",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi POST /teacher với mã ITCGV9012, họ \"Vũ Thị\", tên \"Lan\", email itc.gv9012@gmail.com, SĐT 0999000012, đơn vị \"Trường Đại học Bách khoa Hà Nội\", không có ngành, học vị TS.",
            expected = "1. HTTP 200, code = 1000, message \"Thêm giáo viên thành công\".\n"
                    + "2. Giảng viên ITCGV9012 không thuộc ngành nào, đơn vị công tác \"Trường Đại học Bách khoa Hà Nội\".",
            precondition = "Mã ITCGV9012, email itc.gv9012@gmail.com, SĐT 0999000012 chưa có trong hệ thống")
    void ITC092_createExternalTeacher_noMajor() throws Exception {
        JsonNode res = expectOk(postTeacher(tbm, payload("ITCGV9012", "Vũ Thị", "Lan", "itc.gv9012@gmail.com",
                "0999000012", "Trường Đại học Bách khoa Hà Nội", null, "TS.")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Thêm giáo viên thành công");
        Teacher t = teacher("ITCGV9012");
        assertThat(t.getMajor()).isNull();
        assertThat(t.getOrganization()).isEqualTo("Trường Đại học Bách khoa Hà Nội");
    }

    @Test
    @IntegrationTestCase(id = "ITC093", function = FN_CREATE,
            description = "Kiểm tra thêm giảng viên khi để trống các trường bắt buộc",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi POST /teacher với tất cả các trường để trống.",
            expected = "1. HTTP 400, code = 4000, message \"Mã giảng viên không được để trống\".\n2. Không có tài khoản nào được tạo.",
            precondition = "Trưởng bộ môn đã đăng nhập")
    void ITC093_createTeacher_emptyFields() throws Exception {
        long before = accountRepository.count();
        JsonNode res = expectOk(postTeacher(tbm, payload("", "", "", "", "", "", null, "")), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("Mã giảng viên không được để trống");
        assertThat(accountRepository.count()).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC094", function = FN_CREATE,
            description = "Kiểm tra thêm giảng viên khi mã giảng viên đã tồn tại trong hệ thống",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi POST /teacher với mã ITCGV9001, họ \"Hoàng Văn\", tên \"Nam\", email itc.gv9013@tlu.edu.vn, SĐT 0999000013, học vị ThS.",
            expected = "1. HTTP 409, code = 3015, message \"Mã giảng viên đã tồn tại trong hệ thống\".\n"
                    + "2. Không tạo tài khoản với email itc.gv9013@tlu.edu.vn; mã ITCGV9001 vẫn chỉ có 1 giảng viên.",
            precondition = PRE_T1)
    void ITC094_createTeacher_duplicateCode() throws Exception {
        seedT1();
        JsonNode res = expectOk(postTeacher(tbm, payload("ITCGV9001", "Hoàng Văn", "Nam", "itc.gv9013@tlu.edu.vn",
                "0999000013", "Trường Đại học Thủy lợi", ownMajorId, "ThS.")), 409, 3015);
        assertThat(res.path("message").asText()).isEqualTo("Mã giảng viên đã tồn tại trong hệ thống");
        assertThat(accountRepository.findByEmail("itc.gv9013@tlu.edu.vn")).isEmpty();
        assertThat(teacherRepository.findByTeacherCode("ITCGV9001")).isPresent();
    }

    @Test
    @IntegrationTestCase(id = "ITC095", function = FN_CREATE,
            description = "Kiểm tra thêm giảng viên trùng email và họ tên với giảng viên đang hoạt động thì chỉ cảnh báo, không thay đổi dữ liệu",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi POST /teacher với mã ITCGV9014, họ \"Nguyễn Văn\", tên \"Kiểm\", email itc.gv9001@tlu.edu.vn, SĐT 0999000001, học vị TS.",
            expected = "1. HTTP 200, code = 1100, message \"Giáo viên đã có trong hệ thống, thông tin không thay đổi\".\n"
                    + "2. Không có giảng viên mã ITCGV9014; email itc.gv9001@tlu.edu.vn vẫn thuộc giảng viên ITCGV9001.",
            precondition = PRE_T1)
    void ITC095_createTeacher_alreadyActive_warning() throws Exception {
        seedT1();
        JsonNode res = expectOk(postTeacher(tbm, payload("ITCGV9014", "Nguyễn Văn", "Kiểm", "itc.gv9001@tlu.edu.vn",
                "0999000001", "Trường Đại học Thủy lợi", ownMajorId, "TS.")), 200, 1100);
        assertThat(res.path("message").asText()).isEqualTo("Giáo viên đã có trong hệ thống, thông tin không thay đổi");
        assertThat(teacherRepository.findByTeacherCode("ITCGV9014")).isEmpty();
        assertThat(teacher("ITCGV9001").getAccount().getEmail()).isEqualTo("itc.gv9001@tlu.edu.vn");
    }

    @Test
    @IntegrationTestCase(id = "ITC096", function = FN_CREATE,
            description = "Kiểm tra thêm giảng viên khi số điện thoại trùng với tài khoản khác",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi POST /teacher với mã ITCGV9015, họ \"Bùi Đức\", tên \"Long\", email itc.gv9015@tlu.edu.vn, SĐT 0999000001, học vị ThS.",
            expected = "1. HTTP 409, code = 3014, message \"Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống\".\n"
                    + "2. Không có giảng viên mã ITCGV9015.",
            precondition = PRE_T1)
    void ITC096_createTeacher_duplicatePhone() throws Exception {
        seedT1();
        JsonNode res = expectOk(postTeacher(tbm, payload("ITCGV9015", "Bùi Đức", "Long", "itc.gv9015@tlu.edu.vn",
                "0999000001", "Trường Đại học Thủy lợi", ownMajorId, "ThS.")), 409, 3014);
        assertThat(res.path("message").asText()).isEqualTo("Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống");
        assertThat(teacherRepository.findByTeacherCode("ITCGV9015")).isEmpty();
    }

    // ================================================================ Cập nhật

    @Test
    @IntegrationTestCase(id = "ITC097", function = FN_UPDATE,
            description = "Kiểm tra cập nhật số điện thoại và học hàm của giảng viên thuộc ngành mình phụ trách",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /teacher/{mã định danh của giảng viên ITCGV9001} với số điện thoại 0999000091, học hàm PGS.TS., giữ nguyên các thông tin khác.",
            expected = "1. HTTP 200, code = 1000, message \"Cập nhật thông tin giảng viên thành công\".\n"
                    + "2. Giảng viên ITCGV9001 có số điện thoại 0999000091 và học hàm PGS.TS.",
            precondition = PRE_T1)
    void ITC097_updateTeacher_phoneAndTitle() throws Exception {
        seedT1();
        Teacher t1 = teacher("ITCGV9001");
        Map<String, Object> body = updatePayload("ITCGV9001", "itc.gv9001@tlu.edu.vn", "0999000091");
        body.put("academicTitleId", 3);
        body.put("academicTitle", "PGS.TS.");
        JsonNode res = expectOk(putTeacher(tbm, t1.getId(), body), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật thông tin giảng viên thành công");
        Teacher updated = teacher("ITCGV9001");
        assertThat(updated.getAccount().getPhone()).isEqualTo("0999000091");
        assertThat(updated.getAcademicTitle().getAbbreviation()).isEqualTo("PGS.TS.");
    }

    @Test
    @IntegrationTestCase(id = "ITC098", function = FN_UPDATE,
            description = "Kiểm tra cập nhật email giảng viên trùng email của tài khoản khác",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /teacher/{mã định danh của giảng viên ITCGV9001} với email itc.gv9003@tlu.edu.vn.",
            expected = "1. HTTP 409, code = 3001, message \"Email đã tồn tại trong hệ thống\".\n"
                    + "2. Email của giảng viên ITCGV9001 vẫn là itc.gv9001@tlu.edu.vn.",
            precondition = PRE_T1 + "; giảng viên \"Lê Minh Tuấn\" (ITCGV9003, itc.gv9003@tlu.edu.vn) đã có trong hệ thống")
    void ITC098_updateTeacher_duplicateEmail() throws Exception {
        seedT1();
        seedT3();
        Teacher t1 = teacher("ITCGV9001");
        JsonNode res = expectOk(putTeacher(tbm, t1.getId(), updatePayload("ITCGV9001", "itc.gv9003@tlu.edu.vn", "0999000001")), 409, 3001);
        assertThat(res.path("message").asText()).isEqualTo("Email đã tồn tại trong hệ thống");
        assertThat(teacher("ITCGV9001").getAccount().getEmail()).isEqualTo("itc.gv9001@tlu.edu.vn");
    }

    @Test
    @IntegrationTestCase(id = "ITC099", function = FN_UPDATE,
            description = "Kiểm tra cập nhật mã giảng viên trùng mã của giảng viên khác",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /teacher/{mã định danh của giảng viên ITCGV9001} với mã giảng viên ITCGV9003.",
            expected = "1. HTTP 409, code = 3015, message \"Mã giảng viên đã tồn tại trong hệ thống\".\n"
                    + "2. Giảng viên email itc.gv9001@tlu.edu.vn vẫn có mã ITCGV9001.",
            precondition = PRE_T1 + "; giảng viên \"Lê Minh Tuấn\" (ITCGV9003) đã có trong hệ thống")
    void ITC099_updateTeacher_duplicateCode() throws Exception {
        seedT1();
        seedT3();
        Teacher t1 = teacher("ITCGV9001");
        JsonNode res = expectOk(putTeacher(tbm, t1.getId(), updatePayload("ITCGV9003", "itc.gv9001@tlu.edu.vn", "0999000001")), 409, 3015);
        assertThat(res.path("message").asText()).isEqualTo("Mã giảng viên đã tồn tại trong hệ thống");
        assertThat(teacherRepository.findById(t1.getId()).orElseThrow().getTeacherCode()).isEqualTo("ITCGV9001");
    }

    // ================================================================ Xóa

    @Test
    @IntegrationTestCase(id = "ITC100", function = FN_DELETE,
            description = "Kiểm tra xóa giảng viên chưa có sinh viên hướng dẫn và dữ liệu đồ án liên quan",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi DELETE /teacher/{mã định danh của giảng viên ITCGV9001}.",
            expected = "1. HTTP 200, code = 1000, message \"Xóa giảng viên thành công\".\n"
                    + "2. Hồ sơ giảng viên ITCGV9001 và tài khoản itc.gv9001@tlu.edu.vn bị xóa khỏi hệ thống.",
            precondition = PRE_T1 + "; giảng viên chưa được phân công, chưa có đơn đăng ký hay đề tài nào")
    void ITC100_deleteTeacher_success() throws Exception {
        seedT1();
        Teacher t1 = teacher("ITCGV9001");
        JsonNode res = expectOk(mockMvc.perform(delete("/teacher/" + t1.getId()).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Xóa giảng viên thành công");
        assertThat(teacherRepository.findByTeacherCode("ITCGV9001")).isEmpty();
        assertThat(accountRepository.findByEmail("itc.gv9001@tlu.edu.vn")).isEmpty();
    }

    // ================================================================ Import

    @Test
    @IntegrationTestCase(id = "ITC101", function = FN_IMPORT,
            description = "Kiểm tra import file Excel gồm 1 dòng hợp lệ và 1 dòng sai số điện thoại",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi POST /teacher/import với file giang_vien_itc.xlsx gồm 2 dòng: dòng 2 hợp lệ (ITCGV9021, \"Đinh Công Mạnh\", itc.gv9021@tlu.edu.vn, 0999000021, Kỹ thuật phần mềm, ThS.); dòng 3 có số điện thoại \"12345\" (ITCGV9022).",
            expected = "1. HTTP 200, code = 1000, message \"Xử lý file import hoàn tất\"; tổng 2 dòng, 1 thành công, 1 lỗi.\n"
                    + "2. Dòng 2 \"Thêm giáo viên thành công\"; dòng 3 lỗi \"Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0\".\n"
                    + "3. Có giảng viên ITCGV9021 thuộc ngành Kỹ thuật phần mềm; không có giảng viên ITCGV9022.",
            precondition = "Trưởng bộ môn phụ trách ngành \"Kỹ thuật phần mềm\"; mã ITCGV9021, ITCGV9022 chưa có trong hệ thống")
    void ITC101_importTeachers_mixedRows() throws Exception {
        byte[] xlsx = buildXlsx(List.of(
                List.of("Mã giảng viên", "Họ và tên đệm", "Tên", "Email", "Số điện thoại", "Đơn vị công tác", "Ngành", "Học hàm / Học vị"),
                List.of("ITCGV9021", "Đinh Công", "Mạnh", "itc.gv9021@tlu.edu.vn", "0999000021", "Trường Đại học Thủy lợi", ownMajorName, "ThS."),
                List.of("ITCGV9022", "Ngô Thị", "Mai", "itc.gv9022@tlu.edu.vn", "12345", "Trường Đại học Thủy lợi", ownMajorName, "ThS.")));
        MockMultipartFile file = new MockMultipartFile("file", "giang_vien_itc.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx);
        JsonNode res = expectOk(mockMvc.perform(multipart("/teacher/import").file(file).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Xử lý file import hoàn tất");
        JsonNode d = res.path("data");
        assertThat(d.path("totalRows").asInt()).isEqualTo(2);
        assertThat(d.path("successCount").asInt()).isEqualTo(1);
        assertThat(d.path("errorCount").asInt()).isEqualTo(1);
        Map<Integer, JsonNode> byRow = new HashMap<>();
        for (JsonNode r : d.path("rowResults")) byRow.put(r.path("rowNumber").asInt(), r);
        assertThat(byRow.get(2).path("message").asText()).isEqualTo("Thêm giáo viên thành công");
        assertThat(byRow.get(3).path("message").asText()).isEqualTo("Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0");
        assertThat(teacher("ITCGV9021").getMajor().getName()).isEqualTo(ownMajorName);
        assertThat(teacherRepository.findByTeacherCode("ITCGV9022")).isEmpty();
    }

    @Test
    @IntegrationTestCase(id = "ITC102", function = FN_IMPORT,
            description = "Kiểm tra import file không phải định dạng .xlsx",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi POST /teacher/import với file giang_vien.docx.",
            expected = "1. HTTP 400, code = 4000, message \"File import phải có định dạng .xlsx\".\n2. Không có giảng viên nào được tạo.",
            precondition = "Trưởng bộ môn đã đăng nhập")
    void ITC102_importTeachers_wrongExtension() throws Exception {
        long before = teacherRepository.count();
        MockMultipartFile file = new MockMultipartFile("file", "giang_vien.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "Day khong phai file Excel".getBytes(StandardCharsets.UTF_8));
        JsonNode res = expectOk(mockMvc.perform(multipart("/teacher/import").file(file).cookie(tbm)).andReturn(), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("File import phải có định dạng .xlsx");
        assertThat(teacherRepository.count()).isEqualTo(before);
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-054", scenario = "Chưa đăng nhập gọi API danh sách giảng viên",
            roleSession = "Chưa đăng nhập (không có cookie phiên)", technique = Technique.EP,
            given = "Không gửi cookie đăng nhập",
            when = "GET /teacher/all",
            then = "HTTP 401, code = 2000, không trả danh sách giảng viên")
    void TC_SEC_054_anonymous_listTeachers() throws Exception {
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/all")).andReturn(), 401, 2000);
        assertThat(res.path("data").isMissingNode() || res.path("data").isNull()).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-055", scenario = "Sinh viên gọi API danh sách giảng viên",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập", technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản Sinh viên",
            when = "GET /teacher/all bằng phiên Sinh viên",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\", không trả dữ liệu")
    void TC_SEC_055_student_listTeachers() throws Exception {
        Cookie student = cookieOf(firstAccountId(
                "SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                        + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/all").cookie(student)).andReturn(), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(res.path("data").isMissingNode() || res.path("data").isNull()).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-056", scenario = "Trưởng bộ môn cập nhật giảng viên thuộc ngành khác",
            roleSession = "Trưởng bộ môn (HEAD_OF_MAJOR) ngành Kỹ thuật phần mềm", technique = Technique.DECISION_TABLE,
            given = "Giảng viên \"Phạm Quốc Bảo\" (ITCGV9004, 0999000004) thuộc ngành \"Công nghệ thông tin\" đã có trong hệ thống",
            when = "PUT /teacher/{mã định danh của giảng viên ITCGV9004} với số điện thoại 0999000094",
            then = "HTTP 403, code = 3019, message \"Giáo viên thuộc ngành khác, bạn không có quyền cập nhật\"; số điện thoại của ITCGV9004 vẫn là 0999000004")
    void TC_SEC_056_updateTeacherOfOtherMajor() throws Exception {
        seedT4();
        Teacher t4 = teacher("ITCGV9004");
        Map<String, Object> body = updatePayload("ITCGV9004", "itc.gv9004@tlu.edu.vn", "0999000094");
        body.put("firstName", "Phạm Quốc");
        body.put("lastName", "Bảo");
        body.put("majorId", ownMajorId);
        JsonNode res = expectOk(putTeacher(tbm, t4.getId(), body), 403, 3019);
        assertThat(res.path("message").asText()).isEqualTo("Giáo viên thuộc ngành khác, bạn không có quyền cập nhật");
        assertThat(teacher("ITCGV9004").getAccount().getPhone()).isEqualTo("0999000004");
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-057", scenario = "Trưởng bộ môn xóa giảng viên thuộc ngành khác",
            roleSession = "Trưởng bộ môn (HEAD_OF_MAJOR) ngành Kỹ thuật phần mềm", technique = Technique.DECISION_TABLE,
            given = "Giảng viên \"Phạm Quốc Bảo\" (ITCGV9004) thuộc ngành \"Công nghệ thông tin\" đã có trong hệ thống",
            when = "DELETE /teacher/{mã định danh của giảng viên ITCGV9004}",
            then = "HTTP 403, code = 3019, message \"Giáo viên thuộc ngành khác, bạn không có quyền cập nhật\"; giảng viên ITCGV9004 vẫn còn trong hệ thống")
    void TC_SEC_057_deleteTeacherOfOtherMajor() throws Exception {
        seedT4();
        Teacher t4 = teacher("ITCGV9004");
        JsonNode res = expectOk(mockMvc.perform(delete("/teacher/" + t4.getId()).cookie(tbm)).andReturn(), 403, 3019);
        assertThat(res.path("message").asText()).isEqualTo("Giáo viên thuộc ngành khác, bạn không có quyền cập nhật");
        assertThat(teacherRepository.findByTeacherCode("ITCGV9004")).isPresent();
    }

    // ================================================================ helpers

    private Long firstAccountId(String sql) {
        List<Long> ids = jdbcTemplate.queryForList(sql, Long.class);
        assertThat(ids).as("Không tìm thấy tài khoản phù hợp cho test").isNotEmpty();
        return ids.get(0);
    }

    private Cookie cookieOf(Long accountId) {
        Account account = accountRepository.findByIdAndStatus(accountId).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    private Map<String, Object> payload(String code, String first, String last, String email, String phone,
                                        String org, String majorId, String title) {
        Map<String, Object> m = new HashMap<>();
        m.put("teacherCode", code);
        m.put("firstName", first);
        m.put("lastName", last);
        m.put("email", email);
        m.put("phone", phone);
        m.put("organization", org);
        m.put("majorId", majorId);
        m.put("academicTitle", title);
        return m;
    }

    // Body giống FE gửi khi sửa giảng viên ITCGV9001 (chỉ đổi các trường truyền vào)
    private Map<String, Object> updatePayload(String code, String email, String phone) {
        Map<String, Object> m = payload(code, "Nguyễn Văn", "Kiểm", email, phone, "Trường Đại học Thủy lợi", ownMajorId, "TS.");
        m.put("academicTitleId", 2);
        return m;
    }

    private MvcResult postTeacher(Cookie cookie, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/teacher").cookie(cookie).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn();
    }

    private MvcResult putTeacher(Cookie cookie, Long id, Map<String, Object> body) throws Exception {
        return mockMvc.perform(put("/teacher/" + id).cookie(cookie).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn();
    }

    private void seed(String code, String first, String last, String email, String phone, String org, String majorId, String title) throws Exception {
        expectOk(postTeacher(admin, payload(code, first, last, email, phone, org, majorId, title)), 200, 1000);
    }

    private void seedT1() throws Exception {
        seed("ITCGV9001", "Nguyễn Văn", "Kiểm", "itc.gv9001@tlu.edu.vn", "0999000001", "Trường Đại học Thủy lợi", ownMajorId, "TS.");
    }

    private void seedT3() throws Exception {
        seed("ITCGV9003", "Lê Minh", "Tuấn", "itc.gv9003@tlu.edu.vn", "0999000003", "Trường Đại học Thủy lợi", ownMajorId, "ThS.");
    }

    private void seedT4() throws Exception {
        seed("ITCGV9004", "Phạm Quốc", "Bảo", "itc.gv9004@tlu.edu.vn", "0999000004", "Trường Đại học Thủy lợi", otherMajorId, "TS.");
    }

    private Teacher teacher(String code) {
        return teacherRepository.findByTeacherCode(code).orElseThrow(() -> new AssertionError("Không có giảng viên " + code));
    }

    private JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode expectOk(MvcResult result, int httpStatus, int code) throws Exception {
        JsonNode json = body(result);
        assertThat(result.getResponse().getStatus()).as("HTTP status, body = %s", json).isEqualTo(httpStatus);
        assertThat(json.path("code").asInt()).as("code, body = %s", json).isEqualTo(code);
        return json;
    }

    private static JsonNode findByCode(JsonNode list, String code) {
        for (JsonNode t : list) if (code.equals(t.path("teacherCode").asText())) return t;
        return null;
    }

    private static byte[] buildXlsx(List<List<String>> rows) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Sheet1");
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r);
                for (int c = 0; c < rows.get(r).size(); c++) row.createCell(c).setCellValue(rows.get(r).get(c));
            }
            wb.write(out);
            return out.toByteArray();
        }
    }
}
