package com.documentorganizer.dto;

import java.time.LocalDateTime;

import com.documentorganizer.entity.Folder;

// Folder data returned to the client
public record FolderResponse(Long id, String name, String description, LocalDateTime createdAt) {

    // Converts a Folder entity into a response object
    public static FolderResponse from(Folder folder) {
        return new FolderResponse(
                folder.getId(),
                folder.getName(),
                folder.getDescription(),
                folder.getCreatedAt());
    }
}
