package com.example.rag.chat.document;

import com.example.rag.chat.config.RagProperties;
import com.example.rag.chat.embeddings.EmbeddingService;
import com.example.rag.chat.multimodal.VisionCaptionService;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocumentIngestionService {

    private final RagProperties ragProperties;
    private final DocumentIndex documentIndex;
    private final DocumentTextExtractor documentTextExtractor;
    private final EmbeddingService embeddingService;
    private final VisionCaptionService visionCaptionService;

    public DocumentIngestionService(RagProperties ragProperties,
                                    DocumentIndex documentIndex,
                                    DocumentTextExtractor documentTextExtractor,
                                    EmbeddingService embeddingService,
                                    VisionCaptionService visionCaptionService) {
        this.ragProperties = ragProperties;
        this.documentIndex = documentIndex;
        this.documentTextExtractor = documentTextExtractor;
        this.embeddingService = embeddingService;
        this.visionCaptionService = visionCaptionService;
    }

    @Transactional
    public IngestionResult ingest(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("file must not be empty");
        }

        if (!isSupported(file)) {
            throw new IllegalArgumentException("unsupported document format");
        }

        String originalName = file.getOriginalFilename() == null ? "uploaded-file" : file.getOriginalFilename();
        long fileSize = file.getSize();
        String mimeType = file.getContentType();

        // Insert document metadata
        Long documentId = documentIndex.insertDocument(originalName, mimeType, fileSize);

        String content = mergeImageUnderstanding(file, documentTextExtractor.extractText(file));

        List<DocumentChunk> chunks = splitIntoChunks(documentId, originalName, isImage(file) ? "multimodal" : "document", content);
        List<float[]> embeddings = embedChunks(chunks);
        documentIndex.addChunksWithEmbeddings(chunks, embeddings);
        return new IngestionResult(originalName, chunks.size());
    }

    @Transactional
    public IngestionResult ingestText(String source,
                                      String sourceType,
                                      String content,
                                      boolean generateEmbeddings) {
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("source must not be blank");
        }
        Long documentId = documentIndex.insertDocument(source, "text/markdown", content == null ? 0 : content.length());
        List<DocumentChunk> chunks = splitIntoChunks(documentId, source, sourceType, content);
        List<float[]> embeddings = generateEmbeddings ? embedChunks(chunks) : null;
        documentIndex.addChunksWithEmbeddings(chunks, embeddings);
        return new IngestionResult(source, chunks.size());
    }

    @Transactional
    public IngestionResult ingestChunks(String source,
                                        List<DocumentChunk> chunks,
                                        boolean generateEmbeddings) {
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("source must not be blank");
        }
        if (chunks == null || chunks.isEmpty()) {
            return new IngestionResult(source, 0);
        }
        Long documentId = documentIndex.insertDocument(source, "application/generated-knowledge", chunks.size());
        List<DocumentChunk> withDocumentId = chunks.stream()
                .map(chunk -> new DocumentChunk(
                        documentId,
                        chunk.tenantId(),
                        chunk.source(),
                        chunk.sourceType(),
                        chunk.productId(),
                        chunk.categoryId(),
                        chunk.skuId(),
                        chunk.content(),
                        chunk.score()))
                .toList();
        List<float[]> embeddings = generateEmbeddings ? embedChunks(withDocumentId) : null;
        documentIndex.addChunksWithEmbeddings(withDocumentId, embeddings);
        return new IngestionResult(source, withDocumentId.size());
    }

    private List<float[]> embedChunks(List<DocumentChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return List.of();
        }
        try {
            return embeddingService.embedAll(chunks.stream().map(DocumentChunk::content).toList());
        } catch (Exception exception) {
            List<float[]> fallback = new ArrayList<>();
            for (int i = 0; i < chunks.size(); i++) {
                fallback.add(null);
            }
            return fallback;
        }
    }

    private String mergeImageUnderstanding(MultipartFile file, String ocrText) {
        if (!isImage(file)) {
            return ocrText;
        }

        String visionText = visionCaptionService.describeImage(file, null);
        String ocr = ocrText == null ? "" : ocrText.trim();
        String vision = visionText == null ? "" : visionText.trim();

        if (ocr.isBlank() && vision.isBlank()) {
            return "";
        }
        if (ocr.isBlank()) {
            return "[VISION]\n" + vision;
        }
        if (vision.isBlank()) {
            return "[OCR]\n" + ocr;
        }
        return "[OCR]\n" + ocr + "\n\n[VISION]\n" + vision;
    }

    public List<DocumentChunk> splitIntoChunks(String source, String content) {
        return splitIntoChunks(null, source, "document", content);
    }

    public List<DocumentChunk> splitIntoChunks(Long documentId, String source, String sourceType, String content) {
        int chunkSize = Math.max(ragProperties.getChunkSize(), 1);
        int overlap = Math.max(Math.min(ragProperties.getChunkOverlap(), chunkSize - 1), 0);
        return splitIntoChunks(documentId, source, sourceType, content, chunkSize, overlap);
    }

    public List<DocumentChunk> splitIntoChunks(Long documentId,
                                               String source,
                                               String sourceType,
                                               String content,
                                               int chunkSize,
                                               int overlap) {
        int safeChunkSize = Math.max(chunkSize, 1);
        int safeOverlap = Math.max(Math.min(overlap, safeChunkSize - 1), 0);

        List<DocumentChunk> chunks = new ArrayList<>();
        if (content == null || content.isBlank()) {
            return chunks;
        }

        int step = Math.max(safeChunkSize - safeOverlap, 1);
        for (int start = 0; start < content.length(); start += step) {
            int end = Math.min(start + safeChunkSize, content.length());
            String part = content.substring(start, end).trim();
            if (!part.isBlank()) {
                chunks.add(new DocumentChunk(
                        documentId,
                        null,
                        source + "#chunk-" + (chunks.size() + 1),
                        sourceType == null || sourceType.isBlank() ? "document" : sourceType,
                        null,
                        null,
                        null,
                        part,
                        1.0));
            }
            if (end >= content.length()) {
                break;
            }
        }
        return chunks;
    }

    public record IngestionResult(String source, int chunkCount) {
    }

    private static boolean isSupported(MultipartFile file) {
        String originalFilename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        return originalFilename.endsWith(".pdf")
                || originalFilename.endsWith(".docx")
                || originalFilename.endsWith(".txt")
                || originalFilename.endsWith(".md")
                || originalFilename.endsWith(".html")
                || originalFilename.endsWith(".htm")
                || originalFilename.endsWith(".xml")
                || originalFilename.endsWith(".csv")
                || originalFilename.endsWith(".png")
                || originalFilename.endsWith(".jpg")
                || originalFilename.endsWith(".jpeg")
                || originalFilename.endsWith(".bmp")
                || originalFilename.endsWith(".gif")
                || originalFilename.endsWith(".webp")
                || contentType.contains("pdf")
                || contentType.contains("word")
                || contentType.contains("text")
                || contentType.startsWith("image/");
    }

    private static boolean isImage(MultipartFile file) {
        String originalFilename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        return originalFilename.endsWith(".png")
                || originalFilename.endsWith(".jpg")
                || originalFilename.endsWith(".jpeg")
                || originalFilename.endsWith(".bmp")
                || originalFilename.endsWith(".gif")
                || originalFilename.endsWith(".webp")
                || contentType.startsWith("image/");
    }
}
