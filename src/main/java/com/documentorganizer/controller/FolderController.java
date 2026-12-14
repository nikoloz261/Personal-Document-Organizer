package com.documentorganizer.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.documentorganizer.dto.DocumentRequest;
import com.documentorganizer.dto.DocumentResponse;
import com.documentorganizer.dto.FolderRequest;
import com.documentorganizer.dto.FolderResponse;
import com.documentorganizer.entity.DocumentType;
import com.documentorganizer.service.DocumentService;
import com.documentorganizer.service.FolderService;

import jakarta.validation.Valid;

@RestController
@RequestMapping(value = "/api/folders", produces = "application/json")
public class FolderController {

    private final FolderService folderService;
    private final DocumentService documentService;

    // Constructor injection: Spring passes the services in automatically
    public FolderController(FolderService folderService, DocumentService documentService) {
        this.folderService = folderService;
        this.documentService = documentService;
    }

    @PostMapping(consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public FolderResponse createFolder(@Valid @RequestBody FolderRequest request) {
        return folderService.createFolder(request);
    }

    // Example: GET /api/folders?page=0&size=5&sort=name,asc (default: newest first)
    @GetMapping
    public Page<FolderResponse> getAllFolders(
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return folderService.getAllFolders(pageable);
    }

    @GetMapping("/{id}")
    public FolderResponse getFolderById(@PathVariable Long id) {
        return folderService.getFolderById(id);
    }

    @PutMapping(value = "/{id}", consumes = "application/json")
    public FolderResponse updateFolder(@PathVariable Long id, @Valid @RequestBody FolderRequest request) {
        return folderService.updateFolder(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFolder(@PathVariable Long id) {
        folderService.deleteFolder(id);
    }

    // ---------- Documents inside a folder ----------

    @PostMapping(value = "/{folderId}/documents", consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentResponse createDocument(@PathVariable Long folderId, @Valid @RequestBody DocumentRequest request) {
        return documentService.createDocument(folderId, request);
    }

    // Example: GET /api/folders/1/documents?type=INVOICE (type is optional)
    @GetMapping("/{folderId}/documents")
    public List<DocumentResponse> getFolderDocuments(@PathVariable Long folderId,
                                                     @RequestParam(required = false) DocumentType type) {
        return documentService.getFolderDocuments(folderId, type);
    }
}
