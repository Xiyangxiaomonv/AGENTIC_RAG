package com.example.rag.chat.document;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentIngestionService documentIngestionService;
    private final DocumentIndex documentIndex;

    public DocumentController(DocumentIngestionService documentIngestionService, DocumentIndex documentIndex) {
        this.documentIngestionService = documentIngestionService;
        this.documentIndex = documentIndex;
    }

    @PostMapping("/upload")
    @ResponseStatus(HttpStatus.OK)
    public IngestionResponse upload(@RequestParam("file") MultipartFile file) {
        DocumentIngestionService.IngestionResult result = documentIngestionService.ingest(file);
        return new IngestionResponse(result.source(), result.chunkCount(), documentIndex.size(), List.of("pdf", "docx", "txt", "md", "html", "xml", "csv"));
    }

    @GetMapping("/status")
    public IndexStatusResponse status() {
        return new IndexStatusResponse(documentIndex.size());
    }

    @DeleteMapping("/index")
    public IndexResetResponse reset() {
        documentIndex.clear();
        return new IndexResetResponse(documentIndex.size());
    }
}
