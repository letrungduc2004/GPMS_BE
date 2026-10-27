package com.example.tlu_gpms_system.features.advisor.service.helper;

import com.example.tlu_gpms_system.common.utils.excel.ExcelUtils;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import org.apache.poi.poifs.filesystem.FileMagic;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Helper đọc và trích xuất dữ liệu từ file Excel phân công GVHD.
 */
public final class AdvisorExcelReader {

    private static final String XLSX_EXTENSION = ".xlsx";
    private static final int HEADER_ROW = 0;
    private static final int COLUMN_COUNT = 5; // STT | Mã GV | Họ và tên | Email | Số lượng SV tối đa

    private AdvisorExcelReader() {
    }

    public static List<AdvisorRowData> read(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.FILE_EXCEL_EMPTY);
        }

        String fileName = file.getOriginalFilename();
        if (fileName == null || !fileName.toLowerCase(Locale.ROOT).endsWith(XLSX_EXTENSION)) {
            throw new AppException(ErrorCode.INVALID_EXCEL_FORMAT);
        }

        try (InputStream inputStream = FileMagic.prepareToCheckMagic(file.getInputStream())) {
            if (FileMagic.valueOf(inputStream) != FileMagic.OOXML) {
                throw new AppException(ErrorCode.INVALID_EXCEL_FORMAT);
            }
            try (Workbook workbook = new XSSFWorkbook(inputStream)) {
                Sheet sheet = workbook.getNumberOfSheets() == 0 ? null : workbook.getSheetAt(0);
                if (sheet == null) {
                    throw new AppException(ErrorCode.FILE_EXCEL_EMPTY);
                }

                DataFormatter formatter = new DataFormatter();
                List<AdvisorRowData> rows = new ArrayList<>();

                for (int i = HEADER_ROW + 1; i <= sheet.getLastRowNum(); i++) {
                    List<String> cells = ExcelUtils.readRow(sheet.getRow(i), COLUMN_COUNT, formatter);
                    if (ExcelUtils.isBlankRow(cells)) {
                        continue;
                    }
                    rows.add(AdvisorRowData.fromCells(i + 1, cells));
                }

                if (rows.isEmpty()) {
                    throw new AppException(ErrorCode.FILE_EXCEL_EMPTY);
                }
                return rows;
            }
        } catch (AppException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new AppException(ErrorCode.INVALID_EXCEL_FORMAT);
        }
    }
}
