package com.hcms.fs.ms.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hcms.fs.ms.data.file.BadFileException;
import com.hcms.fs.ms.data.file.DataFile;
import com.hcms.fs.ms.data.file.Format;
import com.hcms.fs.ms.data.file.SampleWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

class FormatTests {

    private static List<DataFile> read(String fileName, String text) {
        return Format.read(fileName, text.getBytes(StandardCharsets.UTF_8), DataFileTests.CLOCK);
    }

    private static String value(DataFile file, int row, String column) {
        return file.rows().get(row).optional(column, 1000);
    }

    private static String problem(String fileName, String text) {
        return assertThrows(BadFileException.class,
                () -> read(fileName, text).forEach(DataFile::requireValid)).getMessage();
    }

    /** Every sample means the same in every format. */
    @ParameterizedTest
    @EnumSource(Format.class)
    void readsBackTheSamples(Format format) throws IOException {
        for (String name : List.of("doctors", "patients", "logins", "medicines", "stock", "appointments",
                "prescriptions", "payments", "sales")) {
            byte[] csv = new ClassPathResource("samples/" + name + ".csv").getContentAsByteArray();
            DataFile expected = Format.read("a.csv", csv, DataFileTests.CLOCK).get(0);
            DataFile actual = Format.read("a." + format.extension(), SampleWriter.write(format, name, csv),
                    DataFileTests.CLOCK).get(0);
            actual.requireValid();
            assertEquals(expected.rows().size(), actual.rows().size(), name);
            for (int i = 0; i < expected.rows().size(); i++) {
                for (String column : expected.columns()) {
                    assertEquals(value(expected, i, column), value(actual, i, column), name + " " + i + " " + column);
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"xlsx", "xls"})
    void readsWhatPeopleTypeIntoExcel(String extension) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (Workbook book = extension.equals("xls") ? new HSSFWorkbook() : new XSSFWorkbook()) {
            book.createSheet("empty");
            var sheet = book.createSheet("visits");
            var formats = book.createDataFormat();
            var head = sheet.createRow(1);
            var row = sheet.createRow(2);
            String[] names = {"time", "expiry", "money", "strength", "sum", "phone", "yes", "blank"};
            for (int i = 0; i < names.length; i++) {
                head.createCell(i).setCellValue(names[i]);
            }
            String[] styles = {"dd/mm/yyyy hh:mm", "mmm-yy", "\"Rs\" #,##0.00", "0%"};
            for (int i = 0; i < styles.length; i++) {
                var style = book.createCellStyle();
                style.setDataFormat(formats.getFormat(styles[i]));
                row.createCell(i).setCellStyle(style);
            }
            row.getCell(0).setCellValue(LocalDateTime.parse("2026-12-19T11:00"));
            row.getCell(1).setCellValue(LocalDateTime.parse("2027-06-01T00:00"));
            row.getCell(2).setCellValue(1200.5);
            row.getCell(3).setCellValue(0.01);
            row.createCell(4).setCellFormula("20+22");
            row.createCell(5).setCellValue(9999900001.0);
            row.createCell(6).setCellValue(true);
            var extra = sheet.createRow(3).createCell(0);
            extra.setCellFormula("1/0");
            book.getCreationHelper().createFormulaEvaluator().evaluateAll();
            book.write(bytes);
        }
        List<DataFile> files = Format.read("a." + extension, bytes.toByteArray(), DataFileTests.CLOCK);
        assertEquals(1, files.size());
        DataFile file = files.get(0);
        assertEquals("visits", file.name());
        assertEquals("2026-12-19T11:00", file.rows().get(0).time("time").toString());
        assertEquals("2027-06", file.rows().get(0).month("expiry"));
        assertEquals(120050, file.rows().get(0).rupees("money"));
        assertEquals("1%", value(file, 0, "strength"));
        assertEquals(42, file.rows().get(0).integer("sum", 0, 100));
        assertEquals("9999900001", value(file, 0, "phone"));
        assertEquals(true, file.rows().get(0).yesOrNo("yes"));
        assertEquals("Cell A4 has an error in it",
                assertThrows(BadFileException.class, file::requireValid).getMessage());
    }

    @Test
    void readsJson() {
        DataFile file = read("a.json", "[{\"a\": 499.50, \"b\": null}, {\"A\": \"x\", \"c\": true}]").get(0);
        assertEquals(List.of("a", "b", "c"), file.columns());
        assertEquals(49950, file.rows().get(0).rupees("a"));
        assertEquals("x", value(file, 1, "a"));
        assertEquals("true", value(file, 1, "c"));

        assertEquals("Record 1, a: must be a single value", problem("a.json", "[{\"a\": [1]}]"));
        assertTrue(problem("a.json", "[{\"a\": 1, \"a\": 2}]").contains("Duplicate field 'a'"));
        assertEquals("Record 1, A: is there more than once", problem("a.json", "[{\"a\": 1, \"A\": 2}]"));
        assertTrue(problem("a.json", "{\"a\": 1}").startsWith("This must be a list"));
        assertTrue(problem("a.json", "[{\"a\": 1}] x").startsWith("This is not a valid JSON file"));
        // Must not be written out in full.
        assertEquals("1E+999999999", value(read("a.json", "[{\"a\": 1e999999999}]").get(0), 0, "a"));
    }

    @Test
    void readsJsonLines() {
        DataFile file = read("a.jsonl", "{\"a\": 1}\n\n{\"a\": 2}\n").get(0);
        assertEquals(2, file.rows().size());
        assertTrue(problem("a.ndjson", "{\"a\": 1}\n{\"a\": ").startsWith("Line 2 is not valid JSON"));
        assertEquals("Line 1 must be a record with names and values", problem("a.jsonl", "[1]"));
    }

    @Test
    void readsYamlAsItIsWritten() {
        DataFile file = read("a.yml", """
                - phone: 0123
                  ok: yes
                  time: 2026-12-19 11:00
                  month: 2027-06
                  nothing:
                  none: null
                """).get(0);
        assertEquals("0123", value(file, 0, "phone"));
        assertEquals("yes", value(file, 0, "ok"));
        assertEquals("2026-12-19T11:00", file.rows().get(0).time("time").toString());
        assertEquals("2027-06", file.rows().get(0).month("month"));
        assertEquals("", value(file, 0, "nothing"));
        assertEquals("", value(file, 0, "none"));

        assertEquals("This is not a valid YAML file: found duplicate key a on line 2",
                problem("a.yaml", "- a: 1\n  a: 2"));
        assertTrue(problem("a.yaml", "- !!java.net.URL [\"http://localhost\"]").startsWith("This is not a valid YAML"));
    }

    @Test
    void readsMarkdownTables() {
        List<DataFile> files = read("a.md", """
                # Doctors

                Some text | with a bar.

                | a | b |
                |:--|--:|
                | one \\| two | |
                | x | y |

                ```
                | example | only |
                |---|---|
                | 1 | 2 |
                ```
                ## Patients ##
                c | d
                --|--
                3 | 4
                """);
        assertEquals(List.of("Doctors", "Patients"), files.stream().map(DataFile::name).toList());
        assertEquals("one | two", value(files.get(0), 0, "a"));
        assertEquals(2, files.get(0).rows().size());
        assertEquals("4", value(files.get(1), 0, "d"));

        assertTrue(problem("a.md", "| a |\n|---|\n| 1 | 2 |").startsWith("Line 3 has more values"));
        assertTrue(problem("a.md", "Just text").startsWith("There is no table"));
    }

    @Test
    void readsXml() {
        DataFile one = read("a.xml", "<ps><p a='1'><b>x &amp; y</b><c/></p></ps>").get(0);
        assertEquals("1", value(one, 0, "a"));
        assertEquals("x & y", value(one, 0, "b"));
        List<DataFile> two = read("a.xml", "<all><ds><d><a>1</a></d><d><a>2</a></d></ds><ps><p b='3'/></ps></all>");
        // A group of records with only attributes counts too.
        assertEquals(List.of("ds", "ps"), two.stream().map(DataFile::name).toList());
        assertEquals("3", value(two.get(1), 0, "b"));
        assertEquals("Record 1, a: is there more than once", problem("a.xml", "<ps><p><a>1</a><a>2</a></p></ps>"));
        assertTrue(problem("a.xml", "<ps><p>").startsWith("This is not a valid XML file"));
    }

    @Test
    void xmlCannotReadFilesOnTheServer() {
        String attack = "<!DOCTYPE ps [<!ENTITY x SYSTEM \"file:///etc/passwd\">]><ps><p><a>&x;</a></p></ps>";
        assertTrue(problem("a.xml", attack).contains("DOCTYPE"));
    }

    @Test
    void refusesOtherFiles() {
        assertTrue(problem("a.pdf", "x").startsWith("The name must end in .xlsx, .xls, .csv"));
        assertTrue(problem("csv", "x").startsWith("The name must end in"));
        assertTrue(problem("a.xlsx", "not a workbook").startsWith("This is not a valid Excel file"));
        assertEquals("There are no records in this file", problem("a.json", "[]"));
    }
}
