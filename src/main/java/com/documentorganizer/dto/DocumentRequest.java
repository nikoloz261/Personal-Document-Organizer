package com.documentorganizer.dto;

import java.time.LocalDate;

import com.documentorganizer.entity.DocumentType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Data the client sends to create or update a document
public record DocumentRequest(

        @NotBlank(message = "Document title is required")
        @Size(max = 150, message = "Document title must be at most 150 characters")
        String title,

        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description,

        @NotNull(message = "Type is required (INVOICE, RECEIPT, CONTRACT, CERTIFICATE, IDENTITY or OTHER)")
        DocumentType type,

        // Optional, format: "2027-06-30"
        LocalDate expiryDate
) {
}
