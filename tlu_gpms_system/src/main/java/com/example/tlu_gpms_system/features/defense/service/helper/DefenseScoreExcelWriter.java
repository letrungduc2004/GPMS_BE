package com.example.tlu_gpms_system.features.defense.service.helper;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilScoreSummaryItemResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreEntryResponse;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Name;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ghi bảng điểm Hội đồng ra file .xlsx theo mẫu "KetQuaDanhGiaTN_Khoa" (Kết quả đánh giá học phần tốt nghiệp).
 * Mở file mẫu trong resources rồi điền dữ liệu, nên định dạng (font, viền, gộp ô, khổ in) giữ nguyên như mẫu.
 * Cột điểm: (1) GVHD, (2)(3) GVPB 1-2, (4)-(8) Chủ tịch, Thư ký, Ủy viên 1-3, (9) ĐTB Hội đồng, (10) Điểm ĐATN.
 * Sinh viên có ĐTB Hội đồng < 5.5 xếp xuống cuối bảng, cột (10) ghi "Điểm TBHĐ<5.5" như mẫu.
 */
public final class DefenseScoreExcelWriter {

    /**
     * Dữ liệu một file xuất.
     *
     * @param semesterLabel ví dụ "HỌC KỲ 2 NĂM HỌC 2024 - 2025"
     * @param signDate      tháng / năm ghi ở dòng "Thông qua hội đồng..." (ngày để trống cho người ký tự ghi)
     */
    public record ExportData(String sheetName, String councilName, String majorName, String semesterLabel,
                             LocalDate signDate, List<CouncilScoreSummaryItemResponse> items) {
    }

    private static final String TEMPLATE_PATH = "templates/defense_score_result_template.xlsx";
    private static final BigDecimal PASS_COUNCIL_SCORE = new BigDecimal("5.5");
    private static final String COUNCIL_FAIL_NOTE = "Điểm TBHĐ<5.5";
    private static final String TITLE_PREFIX = "KẾT QUẢ ĐÁNH GIÁ HỌC PHẦN TỐT NGHIỆP ";
    private static final String GRADE_FORMULA =
            "IF(ROUND(O%1$d,1)>=8.5,\"A\",IF(ROUND(O%1$d,1)>=7,\"B\",IF(ROUND(O%1$d,1)>=5.5,\"C\",IF(ROUND(O%1$d,1)>=4,\"D\",\"F\"))))";
    private static final Pattern SIGN_DATE = Pattern.compile("tháng\\s*\\d{1,2}\\s*năm\\s*\\d{4}");

    // Vị trí trong mẫu (đánh số từ 0, dòng Excel = số + 1)
    private static final int HEADER_ROW = 10;          // dòng 11: (1) ... (10), Điểm chữ, bảng thống kê
    private static final int FIRST_DATA_ROW = 11;      // dòng 12: sinh viên đầu tiên
    private static final int TEMPLATE_FAIL_ROW = 46;   // dòng 47: mẫu dòng sinh viên có ĐTB HĐ < 5.5
    private static final int TEMPLATE_BODY_END = 56;   // dòng 57: dòng trống ngay trước phần ký
    private static final int TEMPLATE_SIGN_ROW = 57;   // dòng 58: "Thông qua hội đồng tốt nghiệp Khoa..."
    private static final int GRADE_TABLE_ROWS = 4;     // bảng Q-R: A, B, C, Tổng

    private static final int COL_STT = 0;
    private static final int COL_STUDENT_CODE = 1;
    private static final int COL_STUDENT_NAME = 2;
    private static final int COL_CLASS = 3;
    private static final int COL_TOPIC = 4;
    private static final int COL_ADVISOR = 5;
    private static final int COL_EXAMINER = 6;         // G, H
    private static final int COL_CHAIRPERSON = 8;      // I
    private static final int COL_SECRETARY = 9;        // J
    private static final int COL_COUNCIL_MEMBER = 10;  // K, L, M
    private static final int COUNCIL_MEMBER_SLOTS = 3;
    private static final int COL_COUNCIL_SCORE = 13;   // N
    private static final int COL_FINAL_SCORE = 14;     // O
    private static final int COL_GRADE = 15;           // P
    private static final int COL_GRADE_KEY = 16;       // Q
    private static final int COL_GRADE_COUNT = 17;     // R
    private static final int COL_CASE = 19;            // T: bảng "Trường hợp" không dùng
    private static final int COL_CASE_COUNT = 20;      // U
    private static final int COL_SIGN_DATE = 11;       // L58: "Ngày ... tháng 07 năm 2026"
    private static final int ROW_COLUMNS = COL_GRADE + 1;

    // Ước lượng chiều cao dòng khi tên đề tài dài (cột E rộng ~31 ký tự, chữ 12pt)
    private static final double TOPIC_CHARS_PER_LINE = 30.0;
    private static final float LINE_HEIGHT_POINTS = 15.6f;

    private DefenseScoreExcelWriter() {
    }

    public static byte[] write(ExportData data) {
        try (InputStream in = new ClassPathResource(TEMPLATE_PATH).getInputStream();
             XSSFWorkbook workbook = new XSSFWorkbook(in);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XSSFSheet sheet = workbook.getSheetAt(0);
            removeBrokenNames(workbook);
            TemplateStyles styles = TemplateStyles.capture(sheet);

            // Sinh viên đạt ĐTB Hội đồng giữ thứ tự bảo vệ, sinh viên < 5.5 xuống cuối
            List<CouncilScoreSummaryItemResponse> passed = new ArrayList<>();
            List<CouncilScoreSummaryItemResponse> failed = new ArrayList<>();
            for (CouncilScoreSummaryItemResponse item : data.items()) {
                (isCouncilFailed(item) ? failed : passed).add(item);
            }

            clearBody(sheet);
            int signRow = FIRST_DATA_ROW + passed.size() + failed.size() + 1;
            moveSignature(sheet, signRow);

            writeHeader(sheet, data);
            int rowIndex = FIRST_DATA_ROW;
            int stt = 1;
            for (CouncilScoreSummaryItemResponse item : passed) {
                writeStudentRow(sheet, styles, rowIndex++, stt++, item, false);
            }
            for (CouncilScoreSummaryItemResponse item : failed) {
                writeStudentRow(sheet, styles, rowIndex++, stt++, item, true);
            }
            writeGradeTable(sheet, styles, passed.size());
            writeSignDate(sheet, signRow, data.signDate());

            String sheetName = data.sheetName() == null || data.sheetName().isBlank()
                    ? "Bang diem" : WorkbookUtil.createSafeSheetName(data.sheetName().trim());
            workbook.setSheetName(0, sheetName);
            // In nhiều trang thì lặp lại dòng tiêu đề bảng 9-11 như mẫu
            sheet.setRepeatingRows(new CellRangeAddress(HEADER_ROW - 2, HEADER_ROW, -1, -1));

            // Tính sẵn giá trị công thức để trình xem file không có bộ tính toán vẫn thấy điểm chữ
            workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
            workbook.setForceFormulaRecalculation(true);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new AppException(ErrorCode.FILE_EXPORT_FAIL);
        }
    }

    // =========================================================================
    // DỌN MẪU
    // =========================================================================

    // Mẫu còn các tên vùng hỏng (#REF!), bỏ đi để Excel không cảnh báo
    private static void removeBrokenNames(XSSFWorkbook workbook) {
        for (Name name : new ArrayList<>(workbook.getAllNames())) {
            String formula = name.getRefersToFormula();
            if (formula != null && formula.contains("#REF!")) {
                workbook.removeName(name);
            }
        }
    }

    // Xóa dòng ví dụ của mẫu (dòng 12-57) và bảng "Trường hợp" ở cột T-U
    private static void clearBody(XSSFSheet sheet) {
        for (int i = sheet.getNumMergedRegions() - 1; i >= 0; i--) {
            CellRangeAddress region = sheet.getMergedRegion(i);
            if (region.getFirstRow() >= FIRST_DATA_ROW && region.getLastRow() <= TEMPLATE_BODY_END) {
                sheet.removeMergedRegion(i);
            }
        }
        for (int r = FIRST_DATA_ROW; r <= TEMPLATE_BODY_END; r++) {
            Row row = sheet.getRow(r);
            if (row != null) {
                sheet.removeRow(row);
            }
        }
        Row header = sheet.getRow(HEADER_ROW);
        if (header != null) {
            removeCell(header, COL_CASE);
            removeCell(header, COL_CASE_COUNT);
        }
    }

    // Kéo phần ký tên lên/xuống để nằm ngay dưới bảng, cách 1 dòng trống
    private static void moveSignature(XSSFSheet sheet, int signRow) {
        int delta = signRow - TEMPLATE_SIGN_ROW;
        if (delta != 0) {
            sheet.shiftRows(TEMPLATE_SIGN_ROW, sheet.getLastRowNum(), delta, true, false);
        }
    }

    // =========================================================================
    // GHI DỮ LIỆU
    // =========================================================================

    private static void writeHeader(XSSFSheet sheet, ExportData data) {
        // Sửa lỗi gõ "ViỆT NAM" trong mẫu
        Cell nation = cellAt(sheet, 0, 5);
        if (nation != null && nation.getStringCellValue() != null) {
            nation.setCellValue(nation.getStringCellValue().replace("ViỆT", "VIỆT"));
        }
        setText(sheet, 3, 1, "Hội đồng: " + nullToEmpty(data.councilName()));
        setText(sheet, 4, 1, "Ngành đào tạo: " + nullToEmpty(data.majorName()));
        setText(sheet, 6, 0, TITLE_PREFIX + nullToEmpty(data.semesterLabel()));
    }

    private static void writeStudentRow(XSSFSheet sheet, TemplateStyles styles, int rowIndex, int stt,
                                        CouncilScoreSummaryItemResponse item, boolean councilFailed) {
        Row row = sheet.createRow(rowIndex);
        CellStyle[] rowStyles = councilFailed ? styles.failRow : styles.normalRow;
        for (int c = 0; c < ROW_COLUMNS; c++) {
            Cell cell = row.createCell(c);
            if (rowStyles[c] != null) {
                cell.setCellStyle(rowStyles[c]);
            }
        }
        float baseHeight = councilFailed ? styles.failRowHeight : styles.normalRowHeight;
        row.setHeightInPoints(Math.max(baseHeight, topicHeight(item.getTopicName())));

        row.getCell(COL_STT).setCellValue(stt);
        setStudentCode(row.getCell(COL_STUDENT_CODE), item.getStudentCode());
        row.getCell(COL_STUDENT_NAME).setCellValue(nullToEmpty(item.getStudentName()));
        row.getCell(COL_CLASS).setCellValue(nullToEmpty(item.getClassName()));
        row.getCell(COL_TOPIC).setCellValue(nullToEmpty(item.getTopicName()));

        DefenseScoreBoardResponse board = item.getBoard();
        if (board == null) {
            return;
        }
        setScore(row.getCell(COL_ADVISOR), advisorScore(board));

        List<DefenseScoreEntryResponse> examiners = board.getExaminers() == null ? List.of()
                : board.getExaminers().stream()
                .sorted(Comparator.comparing(DefenseScoreEntryResponse::getOrder,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        for (int i = 0; i < Math.min(2, examiners.size()); i++) {
            setScore(row.getCell(COL_EXAMINER + i), examiners.get(i).getScore());
        }

        // Thứ tự cột (4)-(8): Chủ tịch, Thư ký, Ủy viên 1, 2, 3 (danh sách BE đã xếp Ủy viên theo thứ tự thêm vào)
        int memberSlot = 0;
        if (board.getCouncil() != null) {
            for (DefenseScoreEntryResponse entry : board.getCouncil()) {
                if (entry.getRole() == CouncilMemberRole.CHAIRPERSON) {
                    setScore(row.getCell(COL_CHAIRPERSON), entry.getScore());
                } else if (entry.getRole() == CouncilMemberRole.SECRETARY) {
                    setScore(row.getCell(COL_SECRETARY), entry.getScore());
                } else if (memberSlot < COUNCIL_MEMBER_SLOTS) {
                    setScore(row.getCell(COL_COUNCIL_MEMBER + memberSlot++), entry.getScore());
                }
            }
        }

        setScore(row.getCell(COL_COUNCIL_SCORE), board.getCouncilScore());
        if (councilFailed) {
            row.getCell(COL_FINAL_SCORE).setCellValue(COUNCIL_FAIL_NOTE);
        } else if (board.getFinalScore() != null) {
            setScore(row.getCell(COL_FINAL_SCORE), board.getFinalScore());
            row.getCell(COL_GRADE).setCellFormula(String.format(GRADE_FORMULA, rowIndex + 1));
        }
    }

    // Bảng đếm điểm chữ A / B / C ở cột Q-R, chỉ đếm sinh viên đạt ĐTB Hội đồng như mẫu
    private static void writeGradeTable(XSSFSheet sheet, TemplateStyles styles, int passedCount) {
        int firstExcelRow = FIRST_DATA_ROW + 1;
        int lastExcelRow = Math.max(firstExcelRow, FIRST_DATA_ROW + passedCount);
        String range = "$P$" + firstExcelRow + ":$P$" + lastExcelRow;
        for (int i = 0; i < GRADE_TABLE_ROWS; i++) {
            int rowIndex = FIRST_DATA_ROW + i;
            Row row = sheet.getRow(rowIndex) != null ? sheet.getRow(rowIndex) : sheet.createRow(rowIndex);
            Cell key = row.getCell(COL_GRADE_KEY) != null ? row.getCell(COL_GRADE_KEY) : row.createCell(COL_GRADE_KEY);
            Cell count = row.getCell(COL_GRADE_COUNT) != null ? row.getCell(COL_GRADE_COUNT) : row.createCell(COL_GRADE_COUNT);
            if (styles.gradeKey[i] != null) {
                key.setCellStyle(styles.gradeKey[i]);
            }
            if (styles.gradeCount[i] != null) {
                count.setCellStyle(styles.gradeCount[i]);
            }
            key.setCellValue(styles.gradeKeyText[i]);
            boolean totalRow = i == GRADE_TABLE_ROWS - 1;
            count.setCellFormula(totalRow
                    ? "SUM(R" + firstExcelRow + ":R" + (firstExcelRow + GRADE_TABLE_ROWS - 2) + ")"
                    : "COUNTIF(" + range + ",Q" + (rowIndex + 1) + ")");
        }
    }

    // Thay "tháng 7 năm 2026" của mẫu bằng tháng / năm bảo vệ, giữ trống phần ngày
    private static void writeSignDate(XSSFSheet sheet, int signRow, LocalDate signDate) {
        if (signDate == null) {
            return;
        }
        replaceSignDate(cellAt(sheet, signRow, 0), "tháng " + signDate.getMonthValue() + " năm " + signDate.getYear());
        replaceSignDate(cellAt(sheet, signRow, COL_SIGN_DATE),
                String.format("tháng %02d năm %d", signDate.getMonthValue(), signDate.getYear()));
    }

    // =========================================================================
    // HELPER
    // =========================================================================

    private static boolean isCouncilFailed(CouncilScoreSummaryItemResponse item) {
        BigDecimal councilScore = item.getBoard() != null ? item.getBoard().getCouncilScore() : null;
        return councilScore != null && councilScore.compareTo(PASS_COUNCIL_SCORE) < 0;
    }

    // Có GV đồng hướng dẫn thì lấy trung bình 2 phiếu hướng dẫn (giống cách BE tính điểm)
    private static BigDecimal advisorScore(DefenseScoreBoardResponse board) {
        List<BigDecimal> scores = new ArrayList<>();
        if (board.getAdvisor() != null && board.getAdvisor().getScore() != null) {
            scores.add(board.getAdvisor().getScore());
        }
        if (board.getCoAdvisor() != null && board.getCoAdvisor().getScore() != null) {
            scores.add(board.getCoAdvisor().getScore());
        }
        if (scores.isEmpty()) {
            return null;
        }
        BigDecimal sum = scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(scores.size()), 1, RoundingMode.HALF_UP);
    }

    private static void setScore(Cell cell, BigDecimal score) {
        if (cell != null && score != null) {
            cell.setCellValue(score.doubleValue());
        }
    }

    // Mã sinh viên toàn chữ số ghi dạng số như mẫu (tránh Excel cảnh báo "số lưu dạng chữ")
    private static void setStudentCode(Cell cell, String code) {
        if (code == null) {
            return;
        }
        String trimmed = code.trim();
        if (trimmed.matches("[1-9]\\d{0,14}")) {
            cell.setCellValue(Double.parseDouble(trimmed));
        } else {
            cell.setCellValue(trimmed);
        }
    }

    private static float topicHeight(String topic) {
        if (topic == null || topic.isBlank()) {
            return 0f;
        }
        int lines = (int) Math.ceil(topic.length() / TOPIC_CHARS_PER_LINE);
        return lines * LINE_HEIGHT_POINTS + 2f;
    }

    private static void replaceSignDate(Cell cell, String replacement) {
        if (cell == null || cell.getStringCellValue() == null) {
            return;
        }
        Matcher m = SIGN_DATE.matcher(cell.getStringCellValue());
        if (m.find()) {
            cell.setCellValue(m.replaceFirst(Matcher.quoteReplacement(replacement)));
        }
    }

    private static Cell cellAt(XSSFSheet sheet, int rowIndex, int col) {
        Row row = sheet.getRow(rowIndex);
        return row != null ? row.getCell(col) : null;
    }

    private static void setText(XSSFSheet sheet, int rowIndex, int col, String text) {
        Row row = sheet.getRow(rowIndex) != null ? sheet.getRow(rowIndex) : sheet.createRow(rowIndex);
        Cell cell = row.getCell(col) != null ? row.getCell(col) : row.createCell(col);
        cell.setCellValue(text);
    }

    private static void removeCell(Row row, int col) {
        Cell cell = row.getCell(col);
        if (cell != null) {
            row.removeCell(cell);
        }
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    /**
     * Kiểu ô lấy từ các dòng ví dụ của mẫu trước khi xóa chúng (kiểu ô thuộc workbook nên vẫn dùng được sau khi xóa dòng).
     */
    private static final class TemplateStyles {
        final CellStyle[] normalRow = new CellStyle[ROW_COLUMNS];
        final CellStyle[] failRow = new CellStyle[ROW_COLUMNS];
        final CellStyle[] gradeKey = new CellStyle[GRADE_TABLE_ROWS];
        final CellStyle[] gradeCount = new CellStyle[GRADE_TABLE_ROWS];
        final String[] gradeKeyText = {"A", "B", "C", "Tổng"};
        float normalRowHeight;
        float failRowHeight;

        static TemplateStyles capture(XSSFSheet sheet) {
            TemplateStyles s = new TemplateStyles();
            Row normal = Objects.requireNonNull(sheet.getRow(FIRST_DATA_ROW), "Mẫu thiếu dòng dữ liệu");
            Row fail = Objects.requireNonNull(sheet.getRow(TEMPLATE_FAIL_ROW), "Mẫu thiếu dòng ĐTB HĐ < 5.5");
            for (int c = 0; c < ROW_COLUMNS; c++) {
                s.normalRow[c] = styleOf(normal, c);
                s.failRow[c] = styleOf(fail, c);
            }
            s.normalRowHeight = normal.getHeightInPoints();
            s.failRowHeight = fail.getHeightInPoints();
            for (int i = 0; i < GRADE_TABLE_ROWS; i++) {
                Row row = sheet.getRow(FIRST_DATA_ROW + i);
                s.gradeKey[i] = styleOf(row, COL_GRADE_KEY);
                s.gradeCount[i] = styleOf(row, COL_GRADE_COUNT);
                Cell key = row != null ? row.getCell(COL_GRADE_KEY) : null;
                if (key != null && key.getStringCellValue() != null && !key.getStringCellValue().isBlank()) {
                    s.gradeKeyText[i] = key.getStringCellValue().trim();
                }
            }
            return s;
        }

        private static CellStyle styleOf(Row row, int col) {
            Cell cell = row != null ? row.getCell(col) : null;
            return cell != null ? cell.getCellStyle() : null;
        }
    }
}
