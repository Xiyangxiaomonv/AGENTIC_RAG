package com.example.rag.chat.multimodal;

import org.springframework.web.multipart.MultipartFile;

public interface VisionCaptionService {

    String describeImage(MultipartFile file, String prompt);
}
