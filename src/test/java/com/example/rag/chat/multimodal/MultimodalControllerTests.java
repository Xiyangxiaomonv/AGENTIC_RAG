package com.example.rag.chat.multimodal;

import com.example.rag.chat.api.ChatCitation;
import com.example.rag.chat.document.DocumentIndex;
import com.example.rag.chat.document.DocumentIngestionService;
import com.example.rag.chat.service.ChatResult;
import com.example.rag.chat.service.ChatService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MultimodalControllerTests {

    @Test
    void uploadShouldReturnIngestionResponse() {
        DocumentIngestionService documentIngestionService = mock(DocumentIngestionService.class);
        DocumentIndex documentIndex = mock(DocumentIndex.class);
        VisionCaptionService visionCaptionService = mock(VisionCaptionService.class);
        ChatService chatService = mock(ChatService.class);
        when(documentIngestionService.ingest(org.mockito.ArgumentMatchers.any())).thenReturn(new DocumentIngestionService.IngestionResult("image.png", 2));
        when(documentIndex.size()).thenReturn(5);

        MultimodalController controller = new MultimodalController(documentIngestionService, documentIndex, visionCaptionService, chatService);

        var response = controller.upload(new MockMultipartFile("file", "image.png", "image/png", "fake".getBytes()));

        assertEquals("image.png", response.source());
        assertEquals(2, response.chunkCount());
        assertEquals(5, response.totalChunks());
    }

    @Test
    void uploadShouldRejectEmptyFile() {
        DocumentIngestionService documentIngestionService = mock(DocumentIngestionService.class);
        DocumentIndex documentIndex = mock(DocumentIndex.class);
        VisionCaptionService visionCaptionService = mock(VisionCaptionService.class);
        ChatService chatService = mock(ChatService.class);
        MultimodalController controller = new MultimodalController(documentIngestionService, documentIndex, visionCaptionService, chatService);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.upload(new MockMultipartFile("file", "", "image/png", new byte[0])));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

        @Test
        void chatShouldReturnAnswerWithCitations() {
        DocumentIngestionService documentIngestionService = mock(DocumentIngestionService.class);
        DocumentIndex documentIndex = mock(DocumentIndex.class);
        VisionCaptionService visionCaptionService = mock(VisionCaptionService.class);
        ChatService chatService = mock(ChatService.class);

        when(visionCaptionService.describeImage(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString()))
            .thenReturn("图片里有一张发票，金额是 100 元");
        when(chatService.chat(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString()))
            .thenReturn(new ChatResult("这是解析结果", java.util.List.of(new ChatCitation("image.png#chunk-1", "[VISION] 发票金额 100", 0.95, "vision"))));

        MultimodalController controller = new MultimodalController(documentIngestionService, documentIndex, visionCaptionService, chatService);
        var response = controller.chat(
            new MockMultipartFile("file", "image.png", "image/png", "fake".getBytes()),
            "这张图里金额是多少？",
            "u1",
            "s1");

        assertEquals("u1", response.userId());
        assertEquals("s1", response.sessionId());
        assertEquals("这是解析结果", response.answer());
        assertEquals(1, response.citations().size());
        assertEquals("vision", response.citations().get(0).sourceType());
        }
}
