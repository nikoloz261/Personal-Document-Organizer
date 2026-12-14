package com.documentorganizer.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.core.TypeInformation;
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

import com.documentorganizer.dto.DocumentRequest;
import com.documentorganizer.dto.DocumentResponse;
import com.documentorganizer.dto.FolderRequest;
import com.documentorganizer.dto.FolderResponse;
import com.documentorganizer.entity.DocumentType;
import com.documentorganizer.entity.Folder;
import com.documentorganizer.exception.ResourceNotFoundException;
import com.documentorganizer.service.DocumentService;
import com.documentorganizer.service.FolderService;

@WebMvcTest(FolderController.class)
@Import(SecurityConfig.class)
@WithMockUser
class FolderControllerTest {

    private static final FolderResponse FOLDER =
            new FolderResponse(1L, "Personal", "Private papers", LocalDateTime.of(2026, 11, 10, 12, 30, 15));

    private static final DocumentResponse DOCUMENT = new DocumentResponse(
            10L, "Passport", null, DocumentType.IDENTITY, LocalDate.of(2027, 6, 30), null, 1L, List.of());

    @MockitoBean
    private FolderService folderService;

    @MockitoBean
    private DocumentService documentService;

    private final MockMvc mockMvc;

    @Autowired
    FolderControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    // ---------- Folders ----------

    @Test
    void createFolder_returns201WithCreatedFolder() throws Exception {
        when(folderService.createFolder(new FolderRequest("Personal", "Private papers"))).thenReturn(FOLDER);

        mockMvc.perform(post("/api/folders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Personal", "description": "Private papers" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Personal"))
                .andExpect(jsonPath("$.description").value("Private papers"))
                .andExpect(jsonPath("$.createdAt").value("2026-11-10T12:30:15"));
    }

    @Test
    void createFolder_returns400WhenNameIsBlank() throws Exception {
        mockMvc.perform(post("/api/folders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": " " }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                .andExpect(jsonPath("$.errors.name").value("Folder name is required"));

        verifyNoInteractions(folderService);
    }

    @Test
    void getAllFolders_usesPageSizeAndSortFromRequest() throws Exception {
        when(folderService.getAllFolders(any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(List.of(FOLDER), invocation.getArgument(0), 6));

        mockMvc.perform(get("/api/folders")
                        .param("page", "1")
                        .param("size", "5")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Personal"))
                .andExpect(jsonPath("$.page.number").value(1))
                .andExpect(jsonPath("$.page.size").value(5))
                .andExpect(jsonPath("$.page.totalElements").value(6))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        assertThat(capturedPageable()).isEqualTo(PageRequest.of(1, 5, Sort.by("name")));
    }

    @Test
    void getAllFolders_usesNewestFirstByDefault() throws Exception {
        when(folderService.getAllFolders(any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(List.of(FOLDER), invocation.getArgument(0), 1));

        mockMvc.perform(get("/api/folders"))
                .andExpect(status().isOk());

        assertThat(capturedPageable()).isEqualTo(PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @Test
    void getAllFolders_returns400ForUnknownSortField() throws Exception {
        when(folderService.getAllFolders(any(Pageable.class)))
                .thenThrow(new PropertyReferenceException("unknown", TypeInformation.of(Folder.class), List.of()));

        mockMvc.perform(get("/api/folders").param("sort", "unknown"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getFolderById_returnsFolder() throws Exception {
        when(folderService.getFolderById(1L)).thenReturn(FOLDER);

        mockMvc.perform(get("/api/folders/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Personal"));
    }

    @Test
    void getFolderById_returns404WhenFolderMissing() throws Exception {
        when(folderService.getFolderById(99L)).thenThrow(new ResourceNotFoundException("Folder", 99L));

        mockMvc.perform(get("/api/folders/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Folder not found with id 99"));
    }

    @Test
    void updateFolder_returnsUpdatedFolder() throws Exception {
        FolderResponse updated = new FolderResponse(1L, "New name", null, FOLDER.createdAt());
        when(folderService.updateFolder(1L, new FolderRequest("New name", null))).thenReturn(updated);

        mockMvc.perform(put("/api/folders/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "New name" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New name"));
    }

    @Test
    void updateFolder_returns400WhenNameIsTooLong() throws Exception {
        String longName = "a".repeat(101);

        mockMvc.perform(put("/api/folders/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"" + longName + "\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("Folder name must be at most 100 characters"));

        verifyNoInteractions(folderService);
    }

    @Test
    void deleteFolder_returns204() throws Exception {
        mockMvc.perform(delete("/api/folders/1"))
                .andExpect(status().isNoContent());

        verify(folderService).deleteFolder(1L);
    }

    // ---------- Documents inside a folder ----------

    @Test
    void createDocument_returns201WithCreatedDocument() throws Exception {
        DocumentRequest request = new DocumentRequest("Passport", null, DocumentType.IDENTITY, LocalDate.of(2027, 6, 30));
        when(documentService.createDocument(1L, request)).thenReturn(DOCUMENT);

        mockMvc.perform(post("/api/folders/1/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Passport", "type": "IDENTITY", "expiryDate": "2027-06-30" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.folderId").value(1))
                .andExpect(jsonPath("$.expiryDate").value("2027-06-30"));
    }

    @Test
    void createDocument_returns400WhenTypeIsMissing() throws Exception {
        mockMvc.perform(post("/api/folders/1/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Passport" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.type")
                        .value("Type is required (INVOICE, RECEIPT, CONTRACT, CERTIFICATE, IDENTITY or OTHER)"));

        verifyNoInteractions(documentService);
    }

    @Test
    void getFolderDocuments_passesTypeFilterToService() throws Exception {
        when(documentService.getFolderDocuments(1L, DocumentType.IDENTITY)).thenReturn(List.of(DOCUMENT));

        mockMvc.perform(get("/api/folders/1/documents").param("type", "IDENTITY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Passport"));
    }

    @Test
    void getFolderDocuments_withoutType_passesNoFilter() throws Exception {
        when(documentService.getFolderDocuments(1L, null)).thenReturn(List.of(DOCUMENT));

        mockMvc.perform(get("/api/folders/1/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getFolderDocuments_returns400ForUnknownType() throws Exception {
        mockMvc.perform(get("/api/folders/1/documents").param("type", "WRONG"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(documentService);
    }

    private Pageable capturedPageable() {
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(folderService).getAllFolders(pageableCaptor.capture());
        return pageableCaptor.getValue();
    }
}
