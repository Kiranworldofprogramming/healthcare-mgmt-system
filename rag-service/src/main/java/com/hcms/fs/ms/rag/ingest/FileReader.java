package com.hcms.fs.ms.rag.ingest;

import com.hcms.fs.ms.rag.AppException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.core.io.ByteArrayResource;

/** Gets the text out of a file, one document for each page. It goes by the content, not by the file's name. */
final class FileReader {

    private static final int MAX_CHARACTERS = 300_000;

    private FileReader() {
    }

    static List<Document> read(byte[] file) {
        List<Document> pages = isPdf(file) ? pdfPages(file) : List.of(textPage(file));
        int length = pages.stream().mapToInt(page -> page.getText().length()).sum();
        if (length > MAX_CHARACTERS) {
            throw AppException.invalid("This document is too long. Split it into parts of about 100 pages.");
        }
        return pages;
    }

    private static boolean isPdf(byte[] file) {
        return file.length > 4 && file[0] == '%' && file[1] == 'P' && file[2] == 'D' && file[3] == 'F';
    }

    private static List<Document> pdfPages(byte[] file) {
        try {
            return new PagePdfDocumentReader(new ByteArrayResource(file)).get().stream()
                    .map(page -> page(page.getText(),
                            page.getMetadata().get(PagePdfDocumentReader.METADATA_START_PAGE_NUMBER)))
                    .toList();
        } catch (RuntimeException e) {
            throw AppException.invalid("This PDF could not be opened. Remove its password if it has one.");
        }
    }

    private static Document textPage(byte[] file) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file)).toString();
            if (text.indexOf('\0') < 0) {
                return page(text, 1);
            }
        } catch (CharacterCodingException e) {
            // Not text, so refused below
        }
        throw AppException.invalid("Upload a PDF or a text file. Save a Word document as a PDF first.");
    }

    // Starts with new metadata, because a PDF's own can hold its author and file name.
    private static Document page(String text, Object number) {
        return new Document(text, Map.of(KnowledgeBase.PAGE, number));
    }
}
