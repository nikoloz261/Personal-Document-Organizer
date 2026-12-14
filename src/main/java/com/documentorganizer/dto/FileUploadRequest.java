package com.documentorganizer.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record FileUploadRequest(
        @NotBlank @Size(max = 200) @Schema(example = "sample.txt") String filename,
        @NotNull @Schema(type = "string", format = "byte", example = "SGVsbG8=",
                description = "Base64-encoded file content, at most 10 MiB after decoding") byte[] contentBase64) {
}
