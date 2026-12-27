package com.hcms.fs.ms.data.web;

import com.hcms.fs.ms.data.file.Format;
import com.hcms.fs.ms.data.file.SampleWriter;
import com.hcms.fs.ms.data.load.ImportService;
import com.hcms.fs.ms.data.load.ImportService.Result;
import com.hcms.fs.ms.data.load.ImportService.Upload;
import com.hcms.fs.ms.data.load.Loader;
import com.hcms.fs.ms.data.load.Loader.Column;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Only admins can call this. See SecurityConfig. */
@RestController
@RequestMapping("/api/v1/data")
public class DataController {

    public record Kind(String name, String about, List<Column> columns) {
    }

    private final ImportService imports;

    public DataController(ImportService imports) {
        this.imports = imports;
    }

    /** The files that can be loaded, in the order they are loaded. */
    @GetMapping("/files")
    public ApiResponse<List<Kind>> files() {
        return new ApiResponse<>("Fetched the files successfully", imports.loaders().stream()
                .map(l -> new Kind(l.name(), l.about(), l.columns()))
                .toList());
    }

    /** Answers 200 even if a file has problems, because each file has its own result. */
    @PostMapping("/files")
    public ApiResponse<List<Result>> load(
            @RequestParam("files") List<MultipartFile> files, @AuthenticationPrincipal Jwt jwt)
            throws IOException {
        List<Upload> uploads = new ArrayList<>();
        for (MultipartFile file : files) {
            uploads.add(new Upload(file.getOriginalFilename(), file.getBytes()));
        }
        return new ApiResponse<>("Finished", imports.load(uploads, jwt.getSubject()));
    }

    @GetMapping("/samples/{name}")
    public ResponseEntity<byte[]> sample(
            @PathVariable String name, @RequestParam(defaultValue = "CSV") Format format) throws IOException {
        // Only known names, so that the path cannot reach other files.
        for (Loader loader : imports.loaders()) {
            if (loader.name().equals(name)) {
                return download(name + "." + format.extension(), format.mediaType(), read(loader, format));
            }
        }
        return ResponseEntity.notFound().build();
    }

    @GetMapping("/samples")
    public ResponseEntity<byte[]> samples(@RequestParam(defaultValue = "CSV") Format format) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            int number = 1;
            for (Loader loader : imports.loaders()) {
                zip.putNextEntry(new ZipEntry(number++ + "-" + loader.name() + "." + format.extension()));
                zip.write(read(loader, format));
                zip.closeEntry();
            }
        }
        return download("sample-data.zip", "application/zip", bytes.toByteArray());
    }

    private static byte[] read(Loader loader, Format format) throws IOException {
        try (var in = new ClassPathResource("samples/" + loader.name() + ".csv").getInputStream()) {
            return SampleWriter.write(format, loader.name(), in.readAllBytes());
        }
    }

    private static ResponseEntity<byte[]> download(String fileName, String type, byte[] content) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(type))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .body(content);
    }
}
