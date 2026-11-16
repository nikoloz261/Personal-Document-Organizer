package com.documentorganizer.service;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.documentorganizer.dto.DocumentRequest;
import com.documentorganizer.dto.DocumentResponse;
import com.documentorganizer.entity.Document;
import com.documentorganizer.entity.DocumentType;
import com.documentorganizer.entity.Folder;
import com.documentorganizer.entity.Tag;
import com.documentorganizer.exception.ResourceNotFoundException;
import com.documentorganizer.repository.DocumentRepository;
import com.documentorganizer.repository.FolderRepository;
import com.documentorganizer.repository.TagRepository;

@Service
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final FolderRepository folderRepository;
    private final TagRepository tagRepository;
    private final FileStorageService fileStorageService;

    public DocumentService(DocumentRepository documentRepository,
                           FolderRepository folderRepository,
                           TagRepository tagRepository,
                           FileStorageService fileStorageService) {
        this.documentRepository = documentRepository;
        this.folderRepository = folderRepository;
        this.tagRepository = tagRepository;
        this.fileStorageService = fileStorageService;
    }

    // ---------- Create / read / update / delete ----------

    @Transactional
    public DocumentResponse createDocument(Long folderId, DocumentRequest request) {
        Folder folder = folderRepository.findById(folderId)
                .orElseThrow(() -> new ResourceNotFoundException("Folder", folderId));

        Document document = new Document();
        document.setFolder(folder);
        copyRequestToDocument(request, document);
        return DocumentResponse.from(documentRepository.save(document));
    }

    @Transactional(readOnly = true)
    public Page<DocumentResponse> getAllDocuments(Pageable pageable) {
        return documentRepository.findAll(pageable).map(DocumentResponse::from);
    }

    @Transactional(readOnly = true)
    public DocumentResponse getDocumentById(Long id) {
        return DocumentResponse.from(findDocument(id));
    }

    @Transactional
    public DocumentResponse updateDocument(Long id, DocumentRequest request) {
        Document document = findDocument(id);
        copyRequestToDocument(request, document);
        // No save() needed: changes to a loaded entity are written when the transaction commits
        return DocumentResponse.from(document);
    }

    @Transactional
    public void deleteDocument(Long id) {
        documentRepository.delete(findDocument(id));
    }

    // ---------- Search and filters ----------

    // Type is optional: without it, only the title is used
    @Transactional(readOnly = true)
    public Page<DocumentResponse> searchDocuments(String title, DocumentType type, Pageable pageable) {
        Page<Document> documents = (type == null)
                ? documentRepository.findByTitleContainingIgnoreCase(title, pageable)
                : documentRepository.findByTitleContainingIgnoreCaseAndType(title, type, pageable);
        return documents.map(DocumentResponse::from);
    }

    // Type is optional: without it, all documents of the folder are returned
    @Transactional(readOnly = true)
    public List<DocumentResponse> getFolderDocuments(Long folderId, DocumentType type) {
        if (!folderRepository.existsById(folderId)) {
            throw new ResourceNotFoundException("Folder", folderId);
        }

        List<Document> documents = (type == null)
                ? documentRepository.findByFolderId(folderId)
                : documentRepository.findByFolderIdAndType(folderId, type);
        return toResponses(documents);
    }

    // Documents that expire between today and "days" days from now, soonest first
    @Transactional(readOnly = true)
    public List<DocumentResponse> getExpiringDocuments(int days) {
        LocalDate today = LocalDate.now();
        List<Document> documents = documentRepository.findExpiringBetween(
                today, today.plusDays(days), Sort.by("expiryDate"));
        return toResponses(documents);
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> getDocumentsByTagName(String tagName) {
        return toResponses(documentRepository.findByTagName(tagName));
    }

    // ---------- Tags and file ----------

    // Replaces the document's tags with the given ones
    @Transactional
    public DocumentResponse assignTags(Long documentId, Set<Long> tagIds) {
        Document document = findDocument(documentId);

        List<Tag> tags = tagRepository.findAllById(tagIds);
        if (tags.size() != tagIds.size()) {
            throw new ResourceNotFoundException("One or more tags were not found: " + tagIds);
        }

        document.setTags(new HashSet<>(tags));
        return DocumentResponse.from(document);
    }

    // Saves the file on disk and remembers its path in the database
    @Transactional
    public DocumentResponse uploadFile(Long documentId, MultipartFile file) {
        Document document = findDocument(documentId);
        document.setFilePath(fileStorageService.store(file));
        return DocumentResponse.from(document);
    }

    // ---------- Helpers ----------

    private Document findDocument(Long id) {
        return documentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Document", id));
    }

    private void copyRequestToDocument(DocumentRequest request, Document document) {
        document.setTitle(request.title());
        document.setDescription(request.description());
        document.setType(request.type());
        document.setExpiryDate(request.expiryDate());
    }

    private List<DocumentResponse> toResponses(List<Document> documents) {
        return documents.stream()
                .map(DocumentResponse::from)
                .toList();
    }
}
