package com.documentorganizer.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import com.documentorganizer.config.SecurityConfig;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import com.documentorganizer.dto.FileUploadRequest;

import com.documentorganizer.dto.DocumentRequest;
import com.documentorganizer.dto.DocumentResponse;
import com.documentorganizer.dto.TagResponse;
import com.documentorganizer.entity.DocumentType;
import com.documentorganizer.exception.InvalidFileException;
import com.documentorganizer.exception.ResourceNotFoundException;
import com.documentorganizer.service.DocumentService;

@WebMvcTest(DocumentController.class)
@Import(SecurityConfig.class)
@WithMockUser
class DocumentControllerTest {

    private static final DocumentResponse DOCUMENT = new DocumentResponse(
            10L, "Passport", "Scan of my passport", DocumentType.IDENTITY, LocalDate.of(2027, 6, 30),
            null, 1L, List.of(new TagResponse(1L, "important", "#FF5733")));

    @MockitoBean
    private DocumentService documentService;

    private final MockMvc mockMvc;

    @Autowired
    DocumentControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    // ---------- Create / read / update / delete ----------

    @Test
    void getAllDocuments_usesDefaultPaginationSortedById() throws Exception {
        Pageable expected = PageRequest.of(0, 10, Sort.by("id"));
        when(documentService.getAllDocuments(expected)).thenReturn(new PageImpl<>(List.of(DOCUMENT), expected, 1));

        mockMvc.perform(get("/api/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Passport"))
                .andExpect(jsonPath("$.content[0].tags[0].name").value("important"))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void getAllDocuments_usesSortFromRequest() throws Exception {
        Pageable expected = PageRequest.of(0, 3, Sort.by(Sort.Direction.DESC, "expiryDate"));
        when(documentService.getAllDocuments(expected)).thenReturn(new PageImpl<>(List.of(DOCUMENT), expected, 1));

        mockMvc.perform(get("/api/documents").param("size", "3").param("sort", "expiryDate,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(3));
    }

    @Test
    void getDocumentById_returnsDocument() throws Exception {
        when(documentService.getDocumentById(10L)).thenReturn(DOCUMENT);

        mockMvc.perform(get("/api/documents/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.title").value("Passport"))
                .andExpect(jsonPath("$.description").value("Scan of my passport"))
                .andExpect(jsonPath("$.type").value("IDENTITY"))
                .andExpect(jsonPath("$.expiryDate").value("2027-06-30"))
                .andExpect(jsonPath("$.folderId").value(1))
                .andExpect(jsonPath("$.tags[0].color").value("#FF5733"));
    }

    @Test
    void getDocumentById_returns404WhenDocumentMissing() throws Exception {
        when(documentService.getDocumentById(99L)).thenThrow(new ResourceNotFoundException("Document", 99L));

        mockMvc.perform(get("/api/documents/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Document not found with id 99"));
    }

    @Test
    void updateDocument_returnsUpdatedDocument() throws Exception {
        DocumentRequest request = new DocumentRequest(
                "Passport", "Scan of my passport", DocumentType.IDENTITY, LocalDate.of(2027, 6, 30));
        when(documentService.updateDocument(10L, request)).thenReturn(DOCUMENT);

        mockMvc.perform(put("/api/documents/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Passport",
                                  "description": "Scan of my passport",
                                  "type": "IDENTITY",
                                  "expiryDate": "2027-06-30"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Passport"));
    }

    @Test
    void updateDocument_returns400WhenTitleIsBlank() throws Exception {
        mockMvc.perform(put("/api/documents/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "", "type": "OTHER" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("Document title is required"));

        verifyNoInteractions(documentService);
    }

    @Test
    void deleteDocument_returns204() throws Exception {
        mockMvc.perform(delete("/api/documents/10"))
                .andExpect(status().isNoContent());

        verify(documentService).deleteDocument(10L);
    }

    // ---------- Search and filters ----------

    @Test
    void searchDocuments_passesTitleTypeAndPaging() throws Exception {
        Pageable expected = PageRequest.of(0, 5, Sort.by("id"));
        when(documentService.searchDocuments("pass", DocumentType.IDENTITY, expected))
                .thenReturn(new PageImpl<>(List.of(DOCUMENT), expected, 1));

        mockMvc.perform(get("/api/documents/search")
                        .param("title", "pass")
                        .param("type", "IDENTITY")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Passport"));
    }

    @Test
    void searchDocuments_withoutType_passesNoType() throws Exception {
        Pageable expected = PageRequest.of(0, 10, Sort.by("id"));
        when(documentService.searchDocuments("pass", null, expected))
                .thenReturn(new PageImpl<>(List.of(DOCUMENT), expected, 1));

        mockMvc.perform(get("/api/documents/search").param("title", "pass"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Passport"));
    }

    @Test
    void searchDocuments_returns400WhenTitleIsMissing() throws Exception {
        mockMvc.perform(get("/api/documents/search"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(documentService);
    }

    @Test
    void getExpiringDocuments_usesNext30DaysByDefault() throws Exception {
        when(documentService.getExpiringDocuments(30)).thenReturn(List.of(DOCUMENT));

        mockMvc.perform(get("/api/documents/expiring"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Passport"));
    }

    @Test
    void getExpiringDocuments_passesDaysFromRequest() throws Exception {
        when(documentService.getExpiringDocuments(90)).thenReturn(List.of(DOCUMENT));

        mockMvc.perform(get("/api/documents/expiring").param("days", "90"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getExpiringDocuments_returns400ForNegativeDays() throws Exception {
        mockMvc.perform(get("/api/documents/expiring").param("days", "-1"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(documentService);
    }

    @Test
    void getDocumentsByTag_passesTagNameToService() throws Exception {
        when(documentService.getDocumentsByTagName("important")).thenReturn(List.of(DOCUMENT));

        mockMvc.perform(get("/api/documents/by-tag").param("name", "important"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Passport"));
    }

    // ---------- Tags and file ----------

    @Test
    void assignTags_returnsDocumentWithTags() throws Exception {
        when(documentService.assignTags(10L, Set.of(1L, 2L))).thenReturn(DOCUMENT);

        mockMvc.perform(put("/api/documents/10/tags")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tagIds": [1, 2] }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags[0].name").value("important"));
    }

    @Test
    void assignTags_returns400WhenTagIdsAreEmpty() throws Exception {
        mockMvc.perform(put("/api/documents/10/tags")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tagIds": [] }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tagIds").value("At least one tag id is required"));

        verifyNoInteractions(documentService);
    }

    @Test
    void uploadFile_returnsDocumentWithFilePath() throws Exception {
        DocumentResponse withFile = new DocumentResponse(10L, "Passport", null, DocumentType.IDENTITY, null,
                "uploads/abc_passport.pdf", 1L, List.of());
        when(documentService.uploadFile(eq(10L), any(FileUploadRequest.class))).thenReturn(withFile);

        mockMvc.perform(post("/api/documents/10/file").contentType(MediaType.APPLICATION_JSON)
                .content("{\"filename\":\"passport.pdf\",\"contentBase64\":\"cGRm\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filePath").value("uploads/abc_passport.pdf"));
    }

    @Test
    void uploadFile_returns400ForInvalidFile() throws Exception {
        when(documentService.uploadFile(eq(10L), any(FileUploadRequest.class)))
                .thenThrow(new InvalidFileException("Cannot upload an empty file"));

        mockMvc.perform(post("/api/documents/10/file").contentType(MediaType.APPLICATION_JSON)
                .content("{\"filename\":\"passport.pdf\",\"contentBase64\":\"cGRm\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Cannot upload an empty file"));
    }

    @Test
    void uploadFile_returns413WhenFileIsTooLarge() throws Exception {
        when(documentService.uploadFile(eq(10L), any(FileUploadRequest.class)))
                .thenThrow(new MaxUploadSizeExceededException(10L));

        mockMvc.perform(post("/api/documents/10/file").contentType(MediaType.APPLICATION_JSON)
                .content("{\"filename\":\"passport.pdf\",\"contentBase64\":\"cGRm\"}"))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.detail").value("File is too large"));
    }

    @Test
    void uploadFile_returns400WhenFileIsMissing() throws Exception {
        mockMvc.perform(post("/api/documents/10/file").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(documentService);
    }

}
