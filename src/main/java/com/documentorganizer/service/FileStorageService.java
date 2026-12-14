package com.documentorganizer.service;

import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import com.documentorganizer.dto.FileUploadRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import com.documentorganizer.exception.InvalidFileException;

@Service
public class FileStorageService {

    private final Path uploadDirectory;

    // The upload folder comes from FileStorageConfig
    public FileStorageService(Path uploadDirectory) {
        this.uploadDirectory = uploadDirectory;
    }

    // Saves the file into the upload folder and returns the path where it was stored
    public String store(FileUploadRequest file) {
        if (file.contentBase64().length == 0) {
            throw new InvalidFileException("Cannot upload an empty file");
        }

        if (file.contentBase64().length > 10 * 1024 * 1024) {
            throw new MaxUploadSizeExceededException(10 * 1024 * 1024);
        }

        Path target = uploadDirectory.resolve(buildUniqueFileName(file));
        try (InputStream input = new ByteArrayInputStream(file.contentBase64())) {
            Files.copy(input, target);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store file " + target.getFileName(), e);
        }
        return target.toString();
    }

    // Keeps only the plain file name (drops folders like "../") and adds a random prefix so names never clash
    private String buildUniqueFileName(FileUploadRequest file) {
        String originalName = StringUtils.getFilename(StringUtils.cleanPath(file.filename()));
        // Avoid Windows path separators, alternate data streams and other special filename characters.
        originalName = originalName.replaceAll("[^\\p{L}\\p{N}._-]", "_");
        return UUID.randomUUID() + "_" + originalName;
    }
}
