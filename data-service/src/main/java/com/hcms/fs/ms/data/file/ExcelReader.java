package com.hcms.fs.ms.data.file;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.ss.util.NumberToTextConverter;

/** Reads every sheet of a workbook that is not empty. The first row that is not empty has the column names. */
final class ExcelReader {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    static {
        // A small workbook can unpack into a very large one.
        ZipSecureFile.setMaxEntrySize(30L * 1024 * 1024);
    }

    private ExcelReader() {
    }

    static List<DataFile> read(byte[] content, Clock clock) throws IOException {
        List<DataFile> files = new ArrayList<>();
        try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(content))) {
            for (Sheet sheet : workbook) {
                var file = new DataFile(sheet.getSheetName(), clock);
                for (org.apache.poi.ss.usermodel.Row row : sheet) {
                    List<String> values = new ArrayList<>();
                    for (int i = 0; i < row.getLastCellNum(); i++) {
                        values.add(text(row.getCell(i), file));
                    }
                    if (!file.columns().isEmpty()) {
                        file.add("Row " + (row.getRowNum() + 1), values);
                    } else if (values.stream().anyMatch(v -> !v.isEmpty())) {
                        file.header(values);
                    }
                }
                if (!file.columns().isEmpty()) {
                    files.add(file);
                }
            }
        }
        return files;
    }

    /** The value itself, not how the sheet shows it, because 1200 could be shown as "Rs 1,200". */
    private static String text(Cell cell, DataFile file) {
        if (cell == null) {
            return "";
        }
        CellType type = cell.getCellType() == CellType.FORMULA
                ? cell.getCachedFormulaResultType()
                : cell.getCellType();
        return switch (type) {
            case STRING -> cell.getStringCellValue().trim();
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case NUMERIC -> number(cell);
            case ERROR -> {
                file.problem("Cell " + new CellReference(cell).formatAsString(false) + " has an error in it");
                yield "";
            }
            default -> "";
        };
    }

    private static String number(Cell cell) {
        double value = cell.getNumericCellValue();
        if (DateUtil.isCellDateFormatted(cell)) {
            // Excel stores times as fractions, so 11:00 can be a moment before 11.
            LocalDateTime time = DateUtil.getLocalDateTime(value, false, true);
            if (cell.getSheet().getWorkbook() instanceof org.apache.poi.ss.usermodel.Date1904Support w
                    && w.isDate1904()) {
                time = DateUtil.getLocalDateTime(value, true, true);
            }
            return time.format(TIME);
        }
        if (cell.getCellStyle().getDataFormatString().contains("%")) {
            // Someone typed 1%, which Excel keeps as 0.01.
            return new DataFormatter().formatRawCellContents(value, cell.getCellStyle().getDataFormat(),
                    cell.getCellStyle().getDataFormatString());
        }
        return new BigDecimal(NumberToTextConverter.toText(value)).toPlainString();
    }
}
