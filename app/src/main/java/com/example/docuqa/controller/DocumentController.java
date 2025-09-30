package com.example.docuqa.controller;

import com.example.docuqa.model.IngestResponse;
import com.example.docuqa.service.DocxTxtParser;
import com.example.docuqa.service.IndexService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

@RestController
@RequestMapping("/api/docs")
public class DocumentController {
  private final Path storageDir;
  private final IndexService indexService;

  public DocumentController(@Value("${app.storageDir}") String storageDir, IndexService indexService) throws IOException {
    this.storageDir = Paths.get(storageDir);
    Files.createDirectories(this.storageDir);
    this.indexService = indexService;
  }

  @PostMapping(value = "/ingest", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public IngestResponse ingest(@RequestParam("file") MultipartFile file) throws Exception {
    String original = StringUtils.cleanPath(Objects.requireNonNull(file.getOriginalFilename()));
    if (!(original.toLowerCase().endsWith(".txt") || original.toLowerCase().endsWith(".docx"))) {
      throw new IllegalArgumentException("Only .docx or .txt supported in MVP");
    }
    String docId = UUID.randomUUID().toString();
    Path dest = storageDir.resolve(docId + "-" + original);
    Files.copy(file.getInputStream(), dest, StandardCopyOption.REPLACE_EXISTING);

    String text = DocxTxtParser.readAll(dest);
    var chunks = DocxTxtParser.chunk(text, 1000);
    indexService.indexDocument(docId, original, chunks);

    return new IngestResponse(docId, original, file.getSize(), chunks.size());
  }

  @DeleteMapping("/{docId}")
  public Map<String, Object> delete(@PathVariable String docId) throws Exception {
    // delete by term (handled in service by writing empty set after delete)
    indexService.indexDocument(docId, "", List.of());
    // also delete file on disk
    try (DirectoryStream<Path> ds = Files.newDirectoryStream(storageDir, docId + "-*")) {
      for (Path p : ds) Files.deleteIfExists(p);
    }
    return Map.of("ok", true);
  }
}
