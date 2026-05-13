package com.example.rag.chat.document;

import org.springframework.web.multipart.MultipartFile;

public interface DocumentTextExtractor {

    String extractText(MultipartFile file);
}
