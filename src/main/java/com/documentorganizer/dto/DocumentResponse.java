package com.documentorganizer.dto;

import java.time.LocalDate;
import java.util.List;

import com.documentorganizer.entity.Document;
import com.documentorganizer.entity.DocumentType;

// Document data returned to the client
public record DocumentResponse(
        Long id,
        String title,
        String description,
        DocumentType type,
        LocalDate expiryDate,
        String filePath,
        Long folderId,
        List<TagResponse> tags
) {

    // Converts a Document entity into a response object
    public static DocumentResponse from(Document document) {
        List<TagResponse> tags = document.getTags().stream()
                .map(TagResponse::from)
                .toList();

        return new DocumentResponse(
                document.getId(),
                document.getTitle(),
                document.getDescription(),
                document.getType(),
                document.getExpiryDate(),
                document.getFilePath(),
                document.getFolder().getId(),
                tags);
    }
}
