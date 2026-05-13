package com.example.rag.chat.service;

public final class CitationSourceTypeResolver {

    private CitationSourceTypeResolver() {
    }

    public static String resolve(String source, String content) {
        String src = source == null ? "" : source.toLowerCase();
        String txt = content == null ? "" : content;

        boolean hasVision = txt.contains("[VISION]");
        boolean hasOcr = txt.contains("[OCR]");
        if (hasVision && hasOcr) {
            return "multimodal";
        }
        if (hasVision || isImageSource(src)) {
            return "vision";
        }
        if (hasOcr) {
            return "ocr";
        }
        if (src.contains("#chunk-")) {
            return "document";
        }
        if (!src.isBlank()) {
            return "seed";
        }
        return "unknown";
    }

    private static boolean isImageSource(String source) {
        return source.endsWith(".png")
                || source.endsWith(".jpg")
                || source.endsWith(".jpeg")
                || source.endsWith(".bmp")
                || source.endsWith(".gif")
                || source.endsWith(".webp")
                || source.contains(".png#chunk-")
                || source.contains(".jpg#chunk-")
                || source.contains(".jpeg#chunk-")
                || source.contains(".bmp#chunk-")
                || source.contains(".gif#chunk-")
                || source.contains(".webp#chunk-");
    }
}
