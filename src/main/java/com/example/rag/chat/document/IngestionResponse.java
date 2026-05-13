package com.example.rag.chat.document;

import java.util.List;

public record IngestionResponse(String source, int chunkCount, int totalChunks, List<String> supportedFormats) {
}
