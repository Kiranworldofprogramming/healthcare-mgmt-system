package com.hcms.fs.ms.data.file;

import java.io.IOException;
import java.io.StringReader;
import java.time.Clock;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;

/** Reads CSV and TSV. The first row has the column names. */
final class DelimitedReader {

    private DelimitedReader() {
    }

    static List<DataFile> read(byte[] content, char separator, Clock clock) throws IOException {
        var format = CSVFormat.DEFAULT.builder().setDelimiter(separator).get();
        var file = new DataFile("table", clock);
        try (var parser = format.parse(new StringReader(Format.text(content)))) {
            for (CSVRecord record : parser) {
                if (record.getRecordNumber() == 1) {
                    file.header(record.toList().stream().map(String::trim).toList());
                } else {
                    file.add("Row " + record.getRecordNumber(), record.toList());
                }
            }
        }
        return List.of(file);
    }
}
