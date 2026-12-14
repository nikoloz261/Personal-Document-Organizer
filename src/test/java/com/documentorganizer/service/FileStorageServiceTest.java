package com.documentorganizer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.documentorganizer.dto.FileUploadRequest;

import com.documentorganizer.exception.InvalidFileException;

class FileStorageServiceTest {

    @TempDir
    Path uploadDirectory;

    private FileStorageService fileStorageService;

    @BeforeEach
    void setUp() {
        fileStorageService = new FileStorageService(uploadDirectory);
    }

    @Test
    void store_savesFileAndReturnsItsPath() throws IOException {
        FileUploadRequest file = new FileUploadRequest("report.pdf", "content".getBytes());

        Path storedFile = Path.of(fileStorageService.store(file));

        assertThat(storedFile.getParent()).isEqualTo(uploadDirectory);
        assertThat(storedFile.getFileName().toString()).endsWith("_report.pdf");
        assertThat(Files.readString(storedFile)).isEqualTo("content");
    }

    @Test
    void store_givesEveryUploadAUniqueName() {
        FileUploadRequest file = new FileUploadRequest("report.pdf", "content".getBytes());

        String firstPath = fileStorageService.store(file);
        String secondPath = fileStorageService.store(file);

        assertThat(firstPath).isNotEqualTo(secondPath);
    }

    @Test
    void store_dropsFolderPartsFromFileName() {
        FileUploadRequest file = new FileUploadRequest("../../evil.txt", "x".getBytes());

        Path storedFile = Path.of(fileStorageService.store(file));

        assertThat(storedFile.getParent()).isEqualTo(uploadDirectory);
        assertThat(storedFile.getFileName().toString()).endsWith("_evil.txt");
    }

    @Test
    void store_rejectsEmptyFile() {
        FileUploadRequest emptyFile = new FileUploadRequest("empty.txt", new byte[0]);

        assertThatThrownBy(() -> fileStorageService.store(emptyFile))
                .isInstanceOf(InvalidFileException.class)
                .hasMessage("Cannot upload an empty file");
    }

    @Test
    void store_throwsWhenFileCannotBeWritten() {
        FileStorageService serviceWithMissingFolder = new FileStorageService(uploadDirectory.resolve("missing"));
        FileUploadRequest file = new FileUploadRequest("report.pdf", "content".getBytes());

        assertThatThrownBy(() -> serviceWithMissingFolder.store(file))
                .isInstanceOf(UncheckedIOException.class)
                .hasMessageStartingWith("Could not store file");
    }

    @Test
    void store_rejectsFilesOver10MiB() {
        var file = new FileUploadRequest("large.bin", new byte[10 * 1024 * 1024 + 1]);
        assertThatThrownBy(() -> fileStorageService.store(file))
                .isInstanceOf(org.springframework.web.multipart.MaxUploadSizeExceededException.class);
    }

    @Test
    void store_removesWindowsSpecialFilenameCharacters() {
        Path stored = Path.of(fileStorageService.store(new FileUploadRequest("report.txt:payload", new byte[]{1})));
        assertThat(stored.getFileName().toString()).endsWith("_report.txt_payload");
        assertThat(stored.getParent()).isEqualTo(uploadDirectory);
    }
}
