package com.hcms.fs.ms.rag.web;

import com.hcms.fs.ms.rag.AppException;
import com.hcms.fs.ms.rag.ingest.Audience;
import com.hcms.fs.ms.rag.ingest.IngestService;
import com.hcms.fs.ms.rag.ingest.Source;
import java.io.IOException;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/rag/documents")
public class DocumentController {

    private static final int MAX_TITLE = 100;

    private final IngestService documents;

    public DocumentController(IngestService documents) {
        this.documents = documents;
    }

    @GetMapping
    public ApiResponse<List<Source>> list() {
        return ApiResponse.of("Fetched documents successfully", documents.list());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Source> upload(
            @RequestParam MultipartFile file, @RequestParam String title, @RequestParam Audience audience,
            @AuthenticationPrincipal Jwt jwt) throws IOException {
        if (title.isBlank() || title.length() > MAX_TITLE) {
            throw AppException.invalid("The title must be 1 to " + MAX_TITLE + " characters");
        }
        return ApiResponse.of("Checking the document",
                documents.upload(file.getBytes(), title, audience, Callers.of(jwt)));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable String id) {
        documents.delete(id);
        return ApiResponse.of("Document deleted", null);
    }
}
