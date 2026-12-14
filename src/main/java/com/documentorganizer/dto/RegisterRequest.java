package com.documentorganizer.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 50)
        @Pattern(regexp = "[a-z0-9._-]+", message = "Username must use lowercase letters, digits, dots, underscores or hyphens")
        @Schema(example = "student") String username,
        @NotBlank @Size(min = 8, max = 72)
        @Schema(format = "password", accessMode = Schema.AccessMode.WRITE_ONLY,
                description = "8 or more characters; at most 72 UTF-8 bytes") String password) {
}
