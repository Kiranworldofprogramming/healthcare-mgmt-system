package com.hcms.fs.ms.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hcms.fs.ms.data.file.BadFileException;
import com.hcms.fs.ms.data.file.DataFile;
import com.hcms.fs.ms.data.file.Format;
import com.hcms.fs.ms.data.file.Row;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class DataFileTests {

    /** Already the 28th in India, though still the 27th in UTC. */
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-27T20:00:00Z"), ZoneId.of("Asia/Kolkata"));

    private static DataFile parse(String text) {
        return Format.read("test.csv", text.getBytes(StandardCharsets.UTF_8), CLOCK).get(0);
    }

    private static Row row(String value) {
        return parse("a,b\n" + value + ",x").rows().get(0);
    }

    @Test
    void readsWhatExcelSaves() {
        DataFile file = parse("\uFEFFName,Note\r\n Asha ,\"one, two\"\r\n,\r\n");
        assertEquals(1, file.rows().size());
        assertEquals("Asha", file.rows().get(0).text("name", 10));
        assertEquals("one, two", file.rows().get(0).text("note", 10));
    }

    @Test
    void refusesFilesItCannotRead() {
        assertThrows(BadFileException.class, () -> parse(""));
        assertThrows(BadFileException.class, () -> parse("a,b").requireValid());
        assertThrows(BadFileException.class, () -> parse("a,a\n1,2"));
        assertThrows(BadFileException.class, () -> parse("a\n\"never closed"));
        assertThrows(BadFileException.class, () -> Format.read("test.csv", new byte[] {'a', '\n', (byte) 0xE9}, CLOCK));
        var e = assertThrows(BadFileException.class, () -> parse("a,b\n1,2,3").requireValid());
        assertTrue(e.getMessage().startsWith("Row 2 has more values"), e.getMessage());
    }

    @Test
    void readsDatesFromTheClinicsToday() {
        assertEquals("2026-12-28T09:30", row("TODAY 09:30").time("a").toString());
        assertEquals("2027-01-02T09:30", row("today+5 09:30").time("a").toString());
        assertEquals("2026-02-03T09:30", row("2026-02-03 09:30").time("a").toString());
        assertEquals("2027-03", row("MONTH+3").month("a"));
        assertEquals("2026-11", row("MONTH-1").month("a"));
        // What Excel makes of 2027-06.
        assertEquals("2027-06", row("2027-06-01 00:00").month("a"));
        for (String bad : new String[] {"tomorrow", "2026-13-01 10:00", "2026-02-03", "TODAY+1 25:00"}) {
            assertNull(row(bad).time("a"), bad);
        }
        assertNull(row("2027-13").month("a"));
        assertNull(row("TODAY 23:00").pastTime("a"));
    }

    @Test
    void readsMoneyExactly() {
        assertEquals(49950, row("499.50").rupees("a"));
        assertEquals(100, row("1").rupees("a"));
        for (String bad : new String[] {"0.99", "1.005", "-5", "abc", "500000.01"}) {
            assertNull(row(bad).rupees("a"), bad);
        }
    }
}
