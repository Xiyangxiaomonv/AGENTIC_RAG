package com.example.rag.chat.multimodal;

import com.example.rag.chat.api.ChatResponse;
import com.example.rag.chat.document.DocumentIndex;
import com.example.rag.chat.document.DocumentIngestionService;
import com.example.rag.chat.document.IngestionResponse;
import com.example.rag.chat.service.ChatResult;
import com.example.rag.chat.service.ChatService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/multimodal")
public class MultimodalController {

    private final DocumentIngestionService documentIngestionService;
    private final DocumentIndex documentIndex;
    private final VisionCaptionService visionCaptionService;
    private final ChatService chatService;

    public MultimodalController(DocumentIngestionService documentIngestionService,
                                DocumentIndex documentIndex,
                                VisionCaptionService visionCaptionService,
                                ChatService chatService) {
        this.documentIngestionService = documentIngestionService;
        this.documentIndex = documentIndex;
        this.visionCaptionService = visionCaptionService;
        this.chatService = chatService;
    }

    @PostMapping("/upload")
    @ResponseStatus(HttpStatus.OK)
    public IngestionResponse upload(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "file must not be empty");
        }

        DocumentIngestionService.IngestionResult result = documentIngestionService.ingest(file);
        return new IngestionResponse(
                result.source(),
                result.chunkCount(),
                documentIndex.size(),
                List.of("pdf", "docx", "txt", "md", "html", "xml", "csv", "png", "jpg", "jpeg", "bmp", "gif", "webp"));
    }

    @PostMapping("/chat")
    @ResponseStatus(HttpStatus.OK)
    public ChatResponse chat(@RequestParam("file") MultipartFile file,
                             @RequestParam("question") String question,
                             @RequestParam(value = "userId", required = false) String userId,
                             @RequestParam(value = "sessionId", required = false) String sessionId) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "file must not be empty");
        }
        if (question == null || question.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "question must not be blank");
        }

        String uid = (userId == null || userId.isBlank()) ? "multimodal-user" : userId;
        String sid = (sessionId == null || sessionId.isBlank()) ? "multimodal-session" : sessionId;

        String visionSummary = visionCaptionService.describeImage(file, "请结合用户问题理解图片并提取证据。用户问题：" + question);
        String message = buildMultimodalQuestion(question, visionSummary);
        ChatResult result = chatService.chat(uid, sid, message);
        return new ChatResponse(uid, sid, result.answer(), result.citations());
    }

    private static String buildMultimodalQuestion(String question, String visionSummary) {
        if (visionSummary == null || visionSummary.isBlank()) {
            return question;
        }
        return "用户问题:\n" + question + "\n\n图片理解结果:\n" + visionSummary;
    }
}
