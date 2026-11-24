package com.example.tlu_gpms_system.features.advisor.controller;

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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình GVHD của kỳ của Trưởng bộ môn (/department/supervisors).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/advisor/QuanLyGVHDKy.lecturer.spec.ts.
 * ITC159–ITC161 (Import thành công, Loại bỏ GVHD, Lưu thiết lập hạn mức) CHỈ chạy ở đây: dữ liệu tạo ra
 * (thông báo cho giảng viên, hạn mức của mọi GVHD) không dọn được bằng API, còn MockMvc tự rollback.
 * Chạy trên DB local thật; mỗi test nằm trong 1 transaction và tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Quản lý giáo viên hướng dẫn của kỳ",
        sheet = "QuanLyGVHDKy",
        requirement = "Trưởng bộ môn xem, lọc, sửa hạn mức, loại bỏ, import, export GVHD của học kỳ và thiết lập hạn mức theo chức danh",
        description = "Màn hình Hướng dẫn (/department/supervisors)",
        precondition = "Học kỳ 1 năm học 2026-2027 đang diễn ra có 17 GVHD, danh sách chưa chốt")
class QuanLyGVHDKyIntegrationTest {

    private static final String FN_LIST = "Xem danh sách GVHD của kỳ";
    private static final String FN_QUOTA = "Sửa hạn mức GVHD";
    private static final String FN_REMOVE = "Loại bỏ GVHD khỏi kỳ";
    private static final String FN_TITLE_QUOTA = "Thiết lập hạn mức theo chức danh";
    private static final String FN_IMPORT = "Import GVHD";
    private static final String FN_EXPORT = "Export danh sách GVHD";

    private static final String PRE_BASE = "Trưởng bộ môn ngành Kỹ thuật phần mềm đã đăng nhập; học kỳ đang diễn ra "
            + "\"Học kỳ 1 năm học 2026-2027\" có 17 GVHD, danh sách chưa chốt";
    private static final String PRE_TRANG = PRE_BASE + "; GVHD \"Phạm Thu Trang\" (TS., Kỹ thuật phần mềm) có hạn mức 2 SV, "
            + "đang hướng dẫn 0 SV, không có đơn chờ duyệt";
    private static final String PRE_HAI = PRE_BASE + "; GVHD \"Nguyễn Văn Hải\" (ThS., Kỹ thuật phần mềm) có hạn mức 11 SV, đang hướng dẫn 2 SV";

    private static final long TRANG_ID = 25L;
    private static final long HAI_ID = 8L;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie tbm;
    private String semesterId;

    @BeforeEach
    void setUp() throws Exception {
        tbm = cookieOf(firstAccountId("SELECT a.id FROM account a JOIN major m ON m.head_account_id = a.id "
                + "JOIN user_role ur ON ur.user_id = a.id WHERE ur.role_name = 'HEAD_OF_MAJOR' AND a.status = 1 "
                + "AND m.code = 'KTPM01' ORDER BY a.id LIMIT 1"));
        JsonNode cur = body(mockMvc.perform(get("/semester/current").cookie(tbm)).andReturn()).path("data");
        semesterId = cur.path("publicId").asText();
        assertThat(cur.path("isAdvisorAssignmentLocked").asBoolean()).isFalse();
        assertThat(activeAdvisorCount()).isEqualTo(17);
        assertThat(maxStudents(TRANG_ID)).isEqualTo(2);
        assertThat(maxStudents(HAI_ID)).isEqualTo(11);
    }

    // ================================================================ Danh sách

    @Test
    @IntegrationTestCase(id = "ITC147", function = FN_LIST,
            description = "Kiểm tra lấy danh sách GVHD của học kỳ đang diễn ra",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /semesters/{mã học kỳ đang diễn ra}/advisors.",
            expected = "1. HTTP 200, code = 1000, message \"Lấy danh sách giáo viên hướng dẫn trong kỳ thành công\", trả về 17 GVHD.\n"
                    + "2. \"Phạm Thu Trang\": học vị TS., ngành Kỹ thuật phần mềm, trong trường, hạn mức 2, đang hướng dẫn 0 SV.",
            precondition = PRE_TRANG)
    void ITC147_listAdvisors() throws Exception {
        JsonNode res = expect(listAdvisors(null), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy danh sách giáo viên hướng dẫn trong kỳ thành công");
        assertThat(res.path("data")).hasSize(17);
        JsonNode trang = byName(res.path("data")).get("Phạm Thu Trang");
        assertThat(trang.path("academicTitle").asText()).isEqualTo("TS.");
        assertThat(trang.path("majorName").asText()).isEqualTo("Kỹ thuật phần mềm");
        assertThat(trang.path("isInternal").asBoolean()).isTrue();
        assertThat(trang.path("maxStudents").asInt()).isEqualTo(2);
        assertThat(trang.path("currentStudents").asInt()).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC148", function = FN_LIST,
            description = "Kiểm tra tìm kiếm GVHD theo tên giảng viên",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /semesters/{mã học kỳ}/advisors với keyword = \"Phạm Thu Trang\".",
            expected = "1. HTTP 200, code = 1000.\n2. Trả về đúng 1 GVHD \"Phạm Thu Trang\".",
            precondition = PRE_TRANG)
    void ITC148_searchByName() throws Exception {
        JsonNode data = expect(listAdvisors("Phạm Thu Trang"), 200, 1000).path("data");
        assertThat(names(data)).containsExactly("Phạm Thu Trang");
    }

    @Test
    @IntegrationTestCase(id = "ITC149", function = FN_LIST,
            description = "Kiểm tra dữ liệu GVHD ngoài trường trong danh sách của kỳ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /semesters/{mã học kỳ}/advisors, xét các GVHD ngoài trường.",
            expected = "1. HTTP 200, code = 1000.\n"
                    + "2. Có đúng 4 GVHD ngoài trường: \"Nguyễn Văn Bình\", \"Lý Thị Thanh Thảo\", \"Vũ Hải Yến\", \"Trịnh Quốc Bảo\", không thuộc ngành nào.",
            precondition = PRE_BASE + "; trong đó 4 GVHD ngoài trường")
    void ITC149_externalAdvisors() throws Exception {
        JsonNode data = expect(listAdvisors(null), 200, 1000).path("data");
        List<String> externals = new ArrayList<>();
        for (JsonNode a : data) {
            if (!a.path("isInternal").asBoolean()) {
                externals.add(a.path("name").asText());
                assertThat(a.path("majorName").isNull() || a.path("majorName").isMissingNode()).isTrue();
            }
        }
        assertThat(externals).containsExactlyInAnyOrder("Nguyễn Văn Bình", "Lý Thị Thanh Thảo", "Vũ Hải Yến", "Trịnh Quốc Bảo");
    }

    @Test
    @IntegrationTestCase(id = "ITC150", function = FN_LIST,
            description = "Kiểm tra số sinh viên đang hướng dẫn của các GVHD trong kỳ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /semesters/{mã học kỳ}/advisors, xét các GVHD đang hướng dẫn sinh viên.",
            expected = "1. HTTP 200, code = 1000.\n"
                    + "2. Có đúng 4 GVHD đang hướng dẫn: \"Nguyễn Kỹ thuật phần mềm\" (1 SV), \"Nguyễn Văn Hải\" (2 SV), \"Trần Quốc Bảo\" (4 SV), \"Nguyễn Văn Minh\" (3 SV); \"Phạm Thu Trang\" 0 SV.",
            precondition = PRE_BASE + "; 4 GVHD đang hướng dẫn ít nhất 1 sinh viên")
    void ITC150_activeAdvisors() throws Exception {
        JsonNode data = expect(listAdvisors(null), 200, 1000).path("data");
        Map<String, Integer> active = new LinkedHashMap<>();
        for (JsonNode a : data) {
            if (a.path("currentStudents").asInt() > 0) active.put(a.path("name").asText(), a.path("currentStudents").asInt());
        }
        assertThat(active).containsExactlyInAnyOrderEntriesOf(Map.of(
                "Nguyễn Kỹ thuật phần mềm", 1, "Nguyễn Văn Hải", 2, "Trần Quốc Bảo", 4, "Nguyễn Văn Minh", 3));
    }

    @Test
    @IntegrationTestCase(id = "ITC151", function = FN_LIST,
            description = "Kiểm tra GVHD thuộc bộ môn \"Hệ thống thông tin\" trong danh sách của kỳ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /semesters/{mã học kỳ}/advisors, xét các GVHD ngành Hệ thống thông tin.",
            expected = "1. HTTP 200, code = 1000.\n2. Chỉ có 1 GVHD \"Trần Thị Hoa\" thuộc ngành Hệ thống thông tin.",
            precondition = PRE_BASE + "; GVHD \"Trần Thị Hoa\" là GVHD duy nhất thuộc bộ môn Hệ thống thông tin")
    void ITC151_advisorsOfMajor() throws Exception {
        JsonNode data = expect(listAdvisors(null), 200, 1000).path("data");
        List<String> htt = new ArrayList<>();
        for (JsonNode a : data) if ("Hệ thống thông tin".equals(a.path("majorName").asText())) htt.add(a.path("name").asText());
        assertThat(htt).containsExactly("Trần Thị Hoa");
    }

    // ================================================================ Hạn mức

    @Test
    @IntegrationTestCase(id = "ITC152", function = FN_QUOTA,
            description = "Kiểm tra tăng hạn mức sinh viên của một GVHD",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi PUT /semesters/{mã học kỳ}/advisors/{mã giảng viên \"Phạm Thu Trang\"}/quota với hạn mức 3.",
            expected = "1. HTTP 200, code = 1000, message \"Cập nhật hạn mức hướng dẫn cho giáo viên thành công\", dữ liệu trả về hạn mức 3.\n"
                    + "2. Hạn mức của \"Phạm Thu Trang\" trong học kỳ là 3.",
            precondition = PRE_TRANG)
    void ITC152_increaseQuota() throws Exception {
        JsonNode res = expect(putQuota(tbm, TRANG_ID, 3), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật hạn mức hướng dẫn cho giáo viên thành công");
        assertThat(res.path("data").path("maxStudents").asInt()).isEqualTo(3);
        assertThat(maxStudents(TRANG_ID)).isEqualTo(3);
    }

    @Test
    @IntegrationTestCase(id = "ITC153", function = FN_QUOTA,
            description = "Kiểm tra giảm hạn mức xuống thấp hơn số sinh viên đang hướng dẫn",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi PUT /semesters/{mã học kỳ}/advisors/{mã giảng viên \"Nguyễn Văn Hải\"}/quota với hạn mức 1.",
            expected = "1. HTTP 400, code = 4000, message \"Không thể giảm hạn mức xuống 1 vì giảng viên ... hiện đang hướng dẫn 2 sinh viên\".\n"
                    + "2. Hạn mức vẫn là 11.",
            precondition = PRE_HAI)
    void ITC153_decreaseQuotaBelowCurrent() throws Exception {
        JsonNode res = expect(putQuota(tbm, HAI_ID, 1), 400, 4000);
        assertThat(res.path("message").asText())
                .startsWith("Không thể giảm hạn mức xuống 1 vì giảng viên")
                .endsWith("hiện đang hướng dẫn 2 sinh viên");
        assertThat(maxStudents(HAI_ID)).isEqualTo(11);
    }

    // ================================================================ Loại bỏ

    @Test
    @IntegrationTestCase(id = "ITC154", function = FN_REMOVE,
            description = "Kiểm tra không cho loại bỏ GVHD đang có sinh viên hướng dẫn",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi DELETE /semesters/{mã học kỳ}/advisors/{mã giảng viên \"Nguyễn Văn Hải\"}.",
            expected = "1. HTTP 400, code = 4007, message bắt đầu bằng \"Không thể loại bỏ giảng viên\".\n2. \"Nguyễn Văn Hải\" vẫn là GVHD của kỳ.",
            precondition = PRE_HAI)
    void ITC154_removeAdvisorWithStudents() throws Exception {
        JsonNode res = expect(mockMvc.perform(delete("/semesters/" + semesterId + "/advisors/" + HAI_ID).cookie(tbm)).andReturn(), 400, 4007);
        assertThat(res.path("message").asText()).startsWith("Không thể loại bỏ giảng viên");
        assertThat(advisorStatus(HAI_ID)).isEqualTo("ACTIVE");
    }

    @Test
    @IntegrationTestCase(id = "ITC160", function = FN_REMOVE,
            description = "Kiểm tra loại bỏ GVHD chưa có sinh viên khỏi học kỳ (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi DELETE /semesters/{mã học kỳ}/advisors/{mã giảng viên \"Phạm Thu Trang\"}.",
            expected = "1. HTTP 200, code = 1000, message \"Loại bỏ giảng viên hướng dẫn khỏi học kỳ thành công\".\n"
                    + "2. \"Phạm Thu Trang\" không còn trong danh sách GVHD của kỳ; số GVHD của kỳ còn 16.",
            precondition = PRE_TRANG)
    void ITC160_removeAdvisor() throws Exception {
        JsonNode res = expect(mockMvc.perform(delete("/semesters/" + semesterId + "/advisors/" + TRANG_ID).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Loại bỏ giảng viên hướng dẫn khỏi học kỳ thành công");
        assertThat(advisorStatus(TRANG_ID)).isNull();
        assertThat(activeAdvisorCount()).isEqualTo(16);
    }

    // ================================================================ Hạn mức theo chức danh

    @Test
    @IntegrationTestCase(id = "ITC155", function = FN_TITLE_QUOTA,
            description = "Kiểm tra xem thiết lập hạn mức mặc định theo chức danh của kỳ",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /semesters/{mã học kỳ}/advisor-quotas.",
            expected = "1. HTTP 200, code = 1000.\n"
                    + "2. Hạn mức (Trong trường / Ngoài trường): Thạc sĩ 11 / 7, Tiến sĩ 14 / 10, Phó Giáo sư 19 / 16, Giáo sư 22 / 14.",
            precondition = PRE_BASE + "; hạn mức chức danh của ngành Kỹ thuật phần mềm: ThS. 11/7, TS. 14/10, PGS.TS. 19/16, GS.TS. 22/14")
    void ITC155_getTitleQuotas() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/semesters/" + semesterId + "/advisor-quotas").cookie(tbm)).andReturn(), 200, 1000).path("data");
        Map<String, int[]> got = new LinkedHashMap<>();
        for (JsonNode q : data) got.put(q.path("titleName").asText(), new int[]{q.path("internalQuota").asInt(), q.path("externalQuota").asInt()});
        assertThat(got.get("Thạc sĩ")).containsExactly(11, 7);
        assertThat(got.get("Tiến sĩ")).containsExactly(14, 10);
        assertThat(got.get("Phó Giáo sư")).containsExactly(19, 16);
        assertThat(got.get("Giáo sư")).containsExactly(22, 14);
    }

    @Test
    @IntegrationTestCase(id = "ITC161", function = FN_TITLE_QUOTA,
            description = "Kiểm tra lưu thiết lập hạn mức theo chức danh (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi PUT /semesters/{mã học kỳ}/advisor-quotas với Thạc sĩ 12 / 7, Tiến sĩ 14 / 10, Phó Giáo sư 19 / 16, Giáo sư 22 / 14.",
            expected = "1. HTTP 200, code = 1000, message \"Lưu thiết lập hạn mức theo chức danh thành công\".\n"
                    + "2. Dữ liệu trả về hạn mức Thạc sĩ trong trường = 12; gọi lại GET /semesters/{mã học kỳ}/advisor-quotas cũng trả 12.",
            precondition = PRE_BASE + "; hạn mức Thạc sĩ trong trường đang là 11")
    void ITC161_saveTitleQuotas() throws Exception {
        List<Map<String, Object>> payload = List.of(
                quota(1, "MASTER", 12, 7), quota(2, "DOCTOR", 14, 10),
                quota(3, "ASSOCIATE_PROFESSOR", 19, 16), quota(4, "PROFESSOR", 22, 14));
        JsonNode res = expect(mockMvc.perform(put("/semesters/" + semesterId + "/advisor-quotas").cookie(tbm)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(payload))).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lưu thiết lập hạn mức theo chức danh thành công");
        assertThat(masterInternal(res.path("data"))).isEqualTo(12);
        JsonNode again = expect(mockMvc.perform(get("/semesters/" + semesterId + "/advisor-quotas").cookie(tbm)).andReturn(), 200, 1000);
        assertThat(masterInternal(again.path("data"))).isEqualTo(12);
    }

    // ================================================================ Import

    @Test
    @IntegrationTestCase(id = "ITC156", function = FN_IMPORT,
            description = "Kiểm tra import GVHD bằng file không phải .xlsx",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi POST /semesters/{mã học kỳ}/advisors/import-excel với file gvhd.docx.",
            expected = "1. HTTP 400, code = 4005, message \"Định dạng file tải lên không hợp lệ, yêu cầu file .xlsx\".\n2. Số GVHD của kỳ vẫn là 17.",
            precondition = PRE_BASE)
    void ITC156_importWrongFormat() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "gvhd.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Day khong phai file Excel".getBytes(StandardCharsets.UTF_8));
        JsonNode res = expect(importFile(file), 400, 4005);
        assertThat(res.path("message").asText()).isEqualTo("Định dạng file tải lên không hợp lệ, yêu cầu file .xlsx");
        assertThat(activeAdvisorCount()).isEqualTo(17);
    }

    @Test
    @IntegrationTestCase(id = "ITC157", function = FN_IMPORT,
            description = "Kiểm tra import GVHD bằng file Excel chỉ có dòng tiêu đề",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi POST /semesters/{mã học kỳ}/advisors/import-excel với file gvhd_rong.xlsx chỉ có dòng tiêu đề.",
            expected = "1. HTTP 400, code = 4002, message \"File Excel tải lên không có dữ liệu\".\n2. Số GVHD của kỳ vẫn là 17.",
            precondition = PRE_BASE)
    void ITC157_importHeaderOnly() throws Exception {
        JsonNode res = expect(importFile(xlsxFile("gvhd_rong.xlsx", List.of(header()))), 400, 4002);
        assertThat(res.path("message").asText()).isEqualTo("File Excel tải lên không có dữ liệu");
        assertThat(activeAdvisorCount()).isEqualTo(17);
    }

    @Test
    @IntegrationTestCase(id = "ITC159", function = FN_IMPORT,
            description = "Kiểm tra import GVHD mới chưa có trong hệ thống (chỉ chạy MockMvc)",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                    + "2. Gọi POST /semesters/{mã học kỳ}/advisors/import-excel với file gvhd_moi.xlsx gồm 1 dòng: ITCGV9061, \"Đinh Văn Quang\", itc.gv9061@tlu.edu.vn, 0999000061, Trường Đại học Thủy lợi, Kỹ thuật phần mềm, ThS., hạn mức 5.",
            expected = "1. HTTP 200, code = 1000, message \"Nhập danh sách giáo viên hướng dẫn từ Excel hoàn tất\"; 1 thành công, 0 bỏ qua, 0 lỗi.\n"
                    + "2. Có giảng viên ITCGV9061 và là GVHD đang hoạt động của kỳ; số GVHD của kỳ là 18.",
            precondition = PRE_BASE + "; mã ITCGV9061, email itc.gv9061@tlu.edu.vn chưa có trong hệ thống")
    void ITC159_importNewAdvisor() throws Exception {
        MockMultipartFile file = xlsxFile("gvhd_moi.xlsx", List.of(header(),
                List.of("ITCGV9061", "Đinh Văn", "Quang", "itc.gv9061@tlu.edu.vn", "0999000061", "Trường Đại học Thủy lợi",
                        "Kỹ thuật phần mềm", "ThS.", "5")));
        JsonNode res = expect(importFile(file), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Nhập danh sách giáo viên hướng dẫn từ Excel hoàn tất");
        JsonNode d = res.path("data");
        assertThat(d.path("successCount").asInt()).as("data = %s", d).isEqualTo(1);
        assertThat(d.path("skippedCount").asInt()).isZero();
        assertThat(d.path("failedCount").asInt()).isZero();
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM teacher WHERE teacher_code = 'ITCGV9061'", Long.class);
        assertThat(ids).hasSize(1);
        assertThat(advisorStatus(ids.get(0))).isEqualTo("ACTIVE");
        assertThat(activeAdvisorCount()).isEqualTo(18);
    }

    // ================================================================ Export

    @Test
    @IntegrationTestCase(id = "ITC158", function = FN_EXPORT,
            description = "Kiểm tra xuất danh sách GVHD của kỳ ra file Excel",
            procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n2. Gọi GET /api/advisors/export với mã học kỳ đang diễn ra.",
            expected = "1. HTTP 200, trả file Excel (.xlsx) dạng tải xuống.\n2. Nội dung là file .xlsx hợp lệ.",
            precondition = PRE_BASE)
    void ITC158_export() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/advisors/export").param("semesterId", semesterId).cookie(tbm)).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(result.getResponse().getContentType()).contains("spreadsheetml");
        assertThat(result.getResponse().getHeader("Content-Disposition")).contains(".xlsx");
        byte[] bytes = result.getResponse().getContentAsByteArray();
        assertThat(new String(bytes, 0, 2, StandardCharsets.ISO_8859_1)).isEqualTo("PK");
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-066", scenario = "Sinh viên gọi API sửa hạn mức GVHD",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập", technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản Sinh viên; GVHD \"Phạm Thu Trang\" có hạn mức 2",
            when = "PUT /semesters/{mã học kỳ}/advisors/{mã giảng viên}/quota (hạn mức 3) bằng phiên Sinh viên",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; hạn mức vẫn là 2")
    void TC_SEC_066_student_updateQuota() throws Exception {
        Cookie student = cookieOf(firstAccountId("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        JsonNode res = expect(putQuota(student, TRANG_ID, 3), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(maxStudents(TRANG_ID)).isEqualTo(2);
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-067", scenario = "Chưa đăng nhập gọi API loại bỏ GVHD",
            roleSession = "Chưa đăng nhập (không có cookie phiên)", technique = Technique.EP,
            given = "Không gửi cookie đăng nhập; \"Phạm Thu Trang\" là GVHD của kỳ",
            when = "DELETE /semesters/{mã học kỳ}/advisors/{mã giảng viên}",
            then = "HTTP 401, code = 2000; \"Phạm Thu Trang\" vẫn là GVHD của kỳ")
    void TC_SEC_067_anonymous_removeAdvisor() throws Exception {
        expect(mockMvc.perform(delete("/semesters/" + semesterId + "/advisors/" + TRANG_ID)).andReturn(), 401, 2000);
        assertThat(advisorStatus(TRANG_ID)).isEqualTo("ACTIVE");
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

    private MvcResult listAdvisors(String keyword) throws Exception {
        var req = get("/semesters/" + semesterId + "/advisors").cookie(tbm);
        if (keyword != null) req = req.param("keyword", keyword);
        return mockMvc.perform(req).andReturn();
    }

    private MvcResult putQuota(Cookie cookie, long teacherId, int max) throws Exception {
        return mockMvc.perform(put("/semesters/" + semesterId + "/advisors/" + teacherId + "/quota").cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON).content("{\"maxStudents\":" + max + "}")).andReturn();
    }

    private MvcResult importFile(MockMultipartFile file) throws Exception {
        return mockMvc.perform(multipart("/semesters/" + semesterId + "/advisors/import-excel").file(file).cookie(tbm)).andReturn();
    }

    private Integer maxStudents(long teacherId) {
        entityManager.flush();
        List<Integer> v = jdbcTemplate.queryForList("SELECT sa.max_students FROM semester_advisor sa JOIN semester s ON s.id = sa.semester_id "
                + "WHERE s.status = 'ONGOING' AND sa.teacher_id = ?", Integer.class, teacherId);
        return v.isEmpty() ? null : v.get(0);
    }

    private String advisorStatus(long teacherId) {
        entityManager.flush();
        List<String> v = jdbcTemplate.queryForList("SELECT sa.status FROM semester_advisor sa JOIN semester s ON s.id = sa.semester_id "
                + "WHERE s.status = 'ONGOING' AND sa.teacher_id = ?", String.class, teacherId);
        return v.isEmpty() ? null : v.get(0);
    }

    private int activeAdvisorCount() {
        // Đẩy thay đổi JPA chưa ghi xuống DB trước khi đọc bằng JDBC (cùng transaction, vẫn rollback)
        entityManager.flush();
        Integer n = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM semester_advisor sa JOIN semester s ON s.id = sa.semester_id "
                + "WHERE s.status = 'ONGOING' AND sa.status = 'ACTIVE'", Integer.class);
        return n == null ? 0 : n;
    }

    private static Map<String, Object> quota(int titleId, String code, int internal, int external) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("academicTitleId", titleId);
        m.put("titleCode", code);
        m.put("internalQuota", internal);
        m.put("externalQuota", external);
        return m;
    }

    private static int masterInternal(JsonNode list) {
        for (JsonNode q : list) if ("MASTER".equals(q.path("titleCode").asText())) return q.path("internalQuota").asInt();
        return -1;
    }

    private static List<String> header() {
        return List.of("Mã giảng viên", "Họ và tên đệm", "Tên", "Email", "Số điện thoại", "Đơn vị công tác", "Ngành", "Học hàm / Học vị", "Hạn mức");
    }

    private static MockMultipartFile xlsxFile(String name, List<List<String>> rows) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Sheet1");
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r);
                for (int c = 0; c < rows.get(r).size(); c++) row.createCell(c).setCellValue(rows.get(r).get(c));
            }
            wb.write(out);
            return new MockMultipartFile("file", name, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", out.toByteArray());
        }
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

    private static Map<String, JsonNode> byName(JsonNode list) {
        Map<String, JsonNode> m = new LinkedHashMap<>();
        for (JsonNode a : list) m.put(a.path("name").asText(), a);
        return m;
    }

    private static List<String> names(JsonNode list) {
        List<String> out = new ArrayList<>();
        for (JsonNode a : list) out.add(a.path("name").asText());
        return out;
    }
}
