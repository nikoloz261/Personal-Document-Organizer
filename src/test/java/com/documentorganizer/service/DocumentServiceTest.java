package com.documentorganizer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockMultipartFile;

import com.documentorganizer.dto.DocumentRequest;
import com.documentorganizer.dto.DocumentResponse;
import com.documentorganizer.dto.TagResponse;
import com.documentorganizer.entity.Document;
import com.documentorganizer.entity.DocumentType;
import com.documentorganizer.entity.Folder;
import com.documentorganizer.entity.Tag;
import com.documentorganizer.exception.ResourceNotFoundException;
import com.documentorganizer.repository.DocumentRepository;
import com.documentorganizer.repository.FolderRepository;
import com.documentorganizer.repository.TagRepository;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    private static final LocalDate EXPIRY_DATE = LocalDate.of(2027, 6, 30);

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private FolderRepository folderRepository;

    @Mock
    private TagRepository tagRepository;

    @Mock
    private FileStorageService fileStorageService;

    @InjectMocks
    private DocumentService documentService;

    private final Folder personal = folder(1L);

    // ---------- Create / read / update / delete ----------

    @Test
    void createDocument_savesDocumentInsideFolder() {
        when(folderRepository.findById(1L)).thenReturn(Optional.of(personal));
        when(documentRepository.save(any(Document.class))).thenAnswer(invocation -> {
            Document saved = invocation.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        DocumentResponse response = documentService.createDocument(1L, documentRequest("Passport", DocumentType.IDENTITY));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.title()).isEqualTo("Passport");
        assertThat(response.description()).isEqualTo("Scan of my passport");
        assertThat(response.type()).isEqualTo(DocumentType.IDENTITY);
        assertThat(response.expiryDate()).isEqualTo(EXPIRY_DATE);
        assertThat(response.folderId()).isEqualTo(1L);
        assertThat(response.tags()).isEmpty();
    }

    @Test
    void createDocument_throwsWhenFolderMissing() {
        when(folderRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.createDocument(99L, documentRequest("Passport", DocumentType.IDENTITY)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Folder not found with id 99");
        verify(documentRepository, never()).save(any());
    }

    @Test
    void getAllDocuments_returnsRequestedPage() {
        Pageable pageable = PageRequest.of(0, 5, Sort.by("expiryDate"));
        when(documentRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(document(10L, "Passport")), pageable, 1));

        Page<DocumentResponse> page = documentService.getAllDocuments(pageable);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).extracting(DocumentResponse::title).containsExactly("Passport");
    }

    @Test
    void getDocumentById_returnsDocument() {
        when(documentRepository.findById(10L)).thenReturn(Optional.of(document(10L, "Passport")));

        DocumentResponse response = documentService.getDocumentById(10L);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.title()).isEqualTo("Passport");
    }

    @Test
    void getDocumentById_throwsWhenDocumentMissing() {
        when(documentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.getDocumentById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Document not found with id 99");
    }

    @Test
    void updateDocument_changesAllFields() {
        Document document = document(10L, "Old title");
        when(documentRepository.findById(10L)).thenReturn(Optional.of(document));

        DocumentResponse response = documentService.updateDocument(10L, documentRequest("New title", DocumentType.CONTRACT));

        assertThat(document.getTitle()).isEqualTo("New title");
        assertThat(document.getDescription()).isEqualTo("Scan of my passport");
        assertThat(document.getType()).isEqualTo(DocumentType.CONTRACT);
        assertThat(document.getExpiryDate()).isEqualTo(EXPIRY_DATE);
        assertThat(response.title()).isEqualTo("New title");
    }

    @Test
    void updateDocument_throwsWhenDocumentMissing() {
        when(documentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.updateDocument(99L, documentRequest("Title", DocumentType.OTHER)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteDocument_deletesExistingDocument() {
        Document document = document(10L, "Passport");
        when(documentRepository.findById(10L)).thenReturn(Optional.of(document));

        documentService.deleteDocument(10L);

        verify(documentRepository).delete(document);
    }

    @Test
    void deleteDocument_throwsWhenDocumentMissing() {
        when(documentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.deleteDocument(99L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(documentRepository, never()).delete(any());
    }

    // ---------- Search and filters ----------

    @Test
    void searchDocuments_withoutType_searchesByTitleOnly() {
        Pageable pageable = PageRequest.of(0, 10);
        when(documentRepository.findByTitleContainingIgnoreCase("pass", pageable))
                .thenReturn(new PageImpl<>(List.of(document(10L, "Passport")), pageable, 1));

        Page<DocumentResponse> page = documentService.searchDocuments("pass", null, pageable);

        assertThat(page.getContent()).extracting(DocumentResponse::title).containsExactly("Passport");
        verify(documentRepository, never()).findByTitleContainingIgnoreCaseAndType(any(), any(), any());
    }

    @Test
    void searchDocuments_withType_searchesByTitleAndType() {
        Pageable pageable = PageRequest.of(0, 10);
        when(documentRepository.findByTitleContainingIgnoreCaseAndType("pass", DocumentType.IDENTITY, pageable))
                .thenReturn(new PageImpl<>(List.of(document(10L, "Passport")), pageable, 1));

        Page<DocumentResponse> page = documentService.searchDocuments("pass", DocumentType.IDENTITY, pageable);

        assertThat(page.getContent()).extracting(DocumentResponse::title).containsExactly("Passport");
        verify(documentRepository, never()).findByTitleContainingIgnoreCase(any(), any());
    }

    @Test
    void getFolderDocuments_withoutType_returnsAllDocumentsOfFolder() {
        when(folderRepository.existsById(1L)).thenReturn(true);
        when(documentRepository.findByFolderId(1L))
                .thenReturn(List.of(document(10L, "Passport"), document(11L, "Electricity invoice")));

        List<DocumentResponse> documents = documentService.getFolderDocuments(1L, null);

        assertThat(documents).extracting(DocumentResponse::title).containsExactly("Passport", "Electricity invoice");
        verify(documentRepository, never()).findByFolderIdAndType(any(), any());
    }

    @Test
    void getFolderDocuments_withType_filtersByType() {
        when(folderRepository.existsById(1L)).thenReturn(true);
        when(documentRepository.findByFolderIdAndType(1L, DocumentType.INVOICE))
                .thenReturn(List.of(document(11L, "Electricity invoice")));

        List<DocumentResponse> documents = documentService.getFolderDocuments(1L, DocumentType.INVOICE);

        assertThat(documents).extracting(DocumentResponse::title).containsExactly("Electricity invoice");
        verify(documentRepository, never()).findByFolderId(any());
    }

    @Test
    void getFolderDocuments_throwsWhenFolderMissing() {
        when(folderRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> documentService.getFolderDocuments(99L, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Folder not found with id 99");
        verifyNoInteractions(documentRepository);
    }

    @Test
    void getExpiringDocuments_searchesFromTodayUntilTheGivenDays_soonestFirst() {
        when(documentRepository.findExpiringBetween(any(LocalDate.class), any(LocalDate.class), eq(Sort.by("expiryDate"))))
                .thenReturn(List.of(document(10L, "Passport")));
        LocalDate before = LocalDate.now();

        List<DocumentResponse> documents = documentService.getExpiringDocuments(30);

        ArgumentCaptor<LocalDate> fromCaptor = ArgumentCaptor.forClass(LocalDate.class);
        ArgumentCaptor<LocalDate> toCaptor = ArgumentCaptor.forClass(LocalDate.class);
        verify(documentRepository).findExpiringBetween(fromCaptor.capture(), toCaptor.capture(), eq(Sort.by("expiryDate")));
        assertThat(fromCaptor.getValue()).isBetween(before, LocalDate.now());
        assertThat(toCaptor.getValue()).isEqualTo(fromCaptor.getValue().plusDays(30));
        assertThat(documents).extracting(DocumentResponse::title).containsExactly("Passport");
    }

    @Test
    void getDocumentsByTagName_returnsMatchingDocuments() {
        when(documentRepository.findByTagName("tax")).thenReturn(List.of(document(11L, "Electricity invoice")));

        List<DocumentResponse> documents = documentService.getDocumentsByTagName("tax");

        assertThat(documents).extracting(DocumentResponse::title).containsExactly("Electricity invoice");
    }

    // ---------- Tags and file ----------

    @Test
    void assignTags_replacesTagsOfDocument() {
        Document document = document(10L, "Passport");
        document.getTags().add(tag(5L, "old"));
        Set<Long> tagIds = Set.of(1L, 2L);
        when(documentRepository.findById(10L)).thenReturn(Optional.of(document));
        when(tagRepository.findAllById(tagIds)).thenReturn(List.of(tag(1L, "tax"), tag(2L, "important")));

        DocumentResponse response = documentService.assignTags(10L, tagIds);

        assertThat(document.getTags()).extracting(Tag::getName).containsExactlyInAnyOrder("tax", "important");
        assertThat(response.tags()).extracting(TagResponse::name).containsExactlyInAnyOrder("tax", "important");
    }

    @Test
    void assignTags_throwsWhenSomeTagIsMissing() {
        Document document = document(10L, "Passport");
        Set<Long> tagIds = Set.of(1L, 99L);
        when(documentRepository.findById(10L)).thenReturn(Optional.of(document));
        when(tagRepository.findAllById(tagIds)).thenReturn(List.of(tag(1L, "tax")));

        assertThatThrownBy(() -> documentService.assignTags(10L, tagIds))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageStartingWith("One or more tags were not found");
        assertThat(document.getTags()).isEmpty();
    }

    @Test
    void assignTags_throwsWhenDocumentMissing() {
        when(documentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.assignTags(99L, Set.of(1L)))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(tagRepository);
    }

    @Test
    void uploadFile_storesFileAndSavesItsPath() {
        Document document = document(10L, "Passport");
        MockMultipartFile file = new MockMultipartFile("file", "passport.pdf", "application/pdf", "pdf".getBytes());
        when(documentRepository.findById(10L)).thenReturn(Optional.of(document));
        when(fileStorageService.store(file)).thenReturn("uploads/abc_passport.pdf");

        DocumentResponse response = documentService.uploadFile(10L, file);

        assertThat(document.getFilePath()).isEqualTo("uploads/abc_passport.pdf");
        assertThat(response.filePath()).isEqualTo("uploads/abc_passport.pdf");
    }

    @Test
    void uploadFile_throwsWhenDocumentMissing() {
        MockMultipartFile file = new MockMultipartFile("file", "passport.pdf", "application/pdf", "pdf".getBytes());
        when(documentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.uploadFile(99L, file))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(fileStorageService);
    }

    // ---------- Test data helpers ----------

    private static DocumentRequest documentRequest(String title, DocumentType type) {
        return new DocumentRequest(title, "Scan of my passport", type, EXPIRY_DATE);
    }

    private Document document(Long id, String title) {
        Document document = new Document();
        document.setId(id);
        document.setTitle(title);
        document.setType(DocumentType.OTHER);
        document.setFolder(personal);
        return document;
    }

    private static Folder folder(Long id) {
        Folder folder = new Folder();
        folder.setId(id);
        folder.setName("Personal");
        return folder;
    }

    private static Tag tag(Long id, String name) {
        Tag tag = new Tag();
        tag.setId(id);
        tag.setName(name);
        tag.setColor("#FF5733");
        return tag;
    }
}
