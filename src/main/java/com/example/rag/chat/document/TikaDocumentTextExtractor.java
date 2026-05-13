package com.example.rag.chat.document;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.apache.tika.exception.TikaException;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.xml.sax.ContentHandler;
import org.xml.sax.SAXException;

@Component
public class TikaDocumentTextExtractor implements DocumentTextExtractor {

    private static final int MAX_CHARS = 10_000_000;

    @Override
    public String extractText(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("file must not be empty");
        }

        AutoDetectParser parser = new AutoDetectParser();
        Metadata metadata = new Metadata();
        if (file.getOriginalFilename() != null) {
            metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, file.getOriginalFilename());
        }
        if (file.getContentType() != null) {
            metadata.set(Metadata.CONTENT_TYPE, file.getContentType());
        }

        ContentHandler handler = new BodyContentHandler(MAX_CHARS);
        ParseContext context = new ParseContext();
        try (ByteArrayInputStream inputStream = new ByteArrayInputStream(file.getBytes())) {
            parser.parse(inputStream, handler, metadata, context);
            return handler.toString().trim();
        } catch (IOException | SAXException | TikaException exception) {
            throw new IllegalArgumentException("failed to extract document text", exception);
        }
    }
}
