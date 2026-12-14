package com.documentorganizer.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import com.documentorganizer.dto.FileUploadRequest;
import com.documentorganizer.dto.TagAssignmentRequest;
import com.documentorganizer.entity.DocumentType;
import com.documentorganizer.service.DocumentService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping(value = "/api/documents", produces = "application/json")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    // Example: GET /api/documents?page=0&size=5&sort=expiryDate,asc
    @GetMapping
    public Page<DocumentResponse> getAllDocuments(@PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return documentService.getAllDocuments(pageable);
    }

    @GetMapping("/{id}")
    public DocumentResponse getDocumentById(@PathVariable Long id) {
        return documentService.getDocumentById(id);
    }

    @PutMapping(value = "/{id}", consumes = "application/json")
    public DocumentResponse updateDocument(@PathVariable Long id, @Valid @RequestBody DocumentRequest request) {
        return documentService.updateDocument(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDocument(@PathVariable Long id) {
        documentService.deleteDocument(id);
    }

    // Example: GET /api/documents/search?title=passport&type=IDENTITY&page=0&size=5 (type is optional)
    @GetMapping("/search")
    public Page<DocumentResponse> searchDocuments(@RequestParam String title,
                                                  @RequestParam(required = false) DocumentType type,
                                                  @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return documentService.searchDocuments(title, type, pageable);
    }

    // Example: GET /api/documents/expiring?days=60 (default: the next 30 days)
    @GetMapping("/expiring")
    public List<DocumentResponse> getExpiringDocuments(
            @RequestParam(defaultValue = "30") @Min(value = 0, message = "Days must be 0 or more") int days) {
        return documentService.getExpiringDocuments(days);
    }

    // Example: GET /api/documents/by-tag?name=important
    @GetMapping("/by-tag")
    public List<DocumentResponse> getDocumentsByTag(@RequestParam("name") String tagName) {
        return documentService.getDocumentsByTagName(tagName);
    }

    // Body example: { "tagIds": [1, 2] }
    @PutMapping(value = "/{id}/tags", consumes = "application/json")
    public DocumentResponse assignTags(@PathVariable Long id, @Valid @RequestBody TagAssignmentRequest request) {
        return documentService.assignTags(id, request.tagIds());
    }

    // JSON contains the original filename and Base64-encoded file content.
    @PostMapping(value = "/{id}/file", consumes = MediaType.APPLICATION_JSON_VALUE)
    public DocumentResponse uploadFile(@PathVariable Long id, @Valid @RequestBody FileUploadRequest file) {
        return documentService.uploadFile(id, file);
    }
}
