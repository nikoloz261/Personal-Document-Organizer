package com.documentorganizer.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.documentorganizer.entity.Document;
import com.documentorganizer.entity.DocumentType;
import com.documentorganizer.entity.Folder;
import com.documentorganizer.entity.Tag;

// Runs the real queries against an in-memory H2 database
@DataJpaTest
class DocumentRepositoryTest {

    private static final LocalDate TODAY = LocalDate.now();

    private final DocumentRepository documentRepository;
    private final FolderRepository folderRepository;
    private final TagRepository tagRepository;
    private final TestEntityManager entityManager;

    private Long personalFolderId;

    @Autowired
    DocumentRepositoryTest(DocumentRepository documentRepository,
                           FolderRepository folderRepository,
                           TagRepository tagRepository,
                           TestEntityManager entityManager) {
        this.documentRepository = documentRepository;
        this.folderRepository = folderRepository;
        this.tagRepository = tagRepository;
        this.entityManager = entityManager;
    }

    @BeforeEach
    void setUp() {
        Folder personal = folderRepository.save(folder("Personal"));
        Folder work = folderRepository.save(folder("Work"));
        Tag tax = tagRepository.save(tag("tax"));
        Tag important = tagRepository.save(tag("important"));

        documentRepository.save(document(personal, "Passport", DocumentType.IDENTITY, TODAY.plusDays(10), important));
        documentRepository.save(document(personal, "Phone contract", DocumentType.CONTRACT, TODAY.plusDays(40), tax, important));
        documentRepository.save(document(personal, "Electricity invoice", DocumentType.INVOICE, TODAY.minusDays(5), tax));
        documentRepository.save(document(work, "Contract signing receipt", DocumentType.RECEIPT, null));
        personalFolderId = personal.getId();

        // Write everything to the database and forget cached entities, so the queries really hit the database
        entityManager.flush();
        entityManager.clear();
    }

    // ---------- Method-name queries ----------

    @Test
    void findByTitleContainingIgnoreCase_returnsMatchingDocumentsPageByPage() {
        Page<Document> firstPage = documentRepository.findByTitleContainingIgnoreCase(
                "CONTRACT", PageRequest.of(0, 1, Sort.by("title")));

        assertThat(firstPage.getTotalElements()).isEqualTo(2);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);
        assertThat(firstPage.getContent()).extracting(Document::getTitle).containsExactly("Contract signing receipt");
    }

    @Test
    void findByTitleContainingIgnoreCaseAndType_returnsOnlyDocumentsOfThatType() {
        Page<Document> page = documentRepository.findByTitleContainingIgnoreCaseAndType(
                "contract", DocumentType.CONTRACT, PageRequest.of(0, 10));

        assertThat(page.getContent()).extracting(Document::getTitle).containsExactly("Phone contract");
    }

    @Test
    void findByFolderId_returnsAllDocumentsOfFolder() {
        List<Document> documents = documentRepository.findByFolderId(personalFolderId);

        assertThat(documents).extracting(Document::getTitle)
                .containsExactlyInAnyOrder("Passport", "Phone contract", "Electricity invoice");
    }

    @Test
    void findByFolderIdAndType_returnsDocumentsOfFolderWithThatType() {
        List<Document> documents = documentRepository.findByFolderIdAndType(personalFolderId, DocumentType.INVOICE);

        assertThat(documents).extracting(Document::getTitle).containsExactly("Electricity invoice");
    }

    // ---------- Custom @Query methods ----------

    @Test
    void findExpiringBetween_returnsDocumentsExpiringInRange_soonestFirst() {
        List<Document> documents = documentRepository.findExpiringBetween(
                TODAY, TODAY.plusDays(60), Sort.by("expiryDate"));

        assertThat(documents).extracting(Document::getTitle).containsExactly("Passport", "Phone contract");
    }

    @Test
    void findExpiringBetween_ignoresDocumentsOutsideRange() {
        List<Document> documents = documentRepository.findExpiringBetween(
                TODAY, TODAY.plusDays(30), Sort.by("expiryDate"));

        assertThat(documents).extracting(Document::getTitle).containsExactly("Passport");
    }

    @Test
    void findByTagName_returnsDocumentsWithThatTag_ignoringCase() {
        List<Document> documents = documentRepository.findByTagName("TAX");

        assertThat(documents).extracting(Document::getTitle)
                .containsExactlyInAnyOrder("Phone contract", "Electricity invoice");
    }

    @Test
    void findByTagName_returnsEmptyListForUnknownTag() {
        assertThat(documentRepository.findByTagName("travel")).isEmpty();
    }

    // ---------- Sorting and relationships ----------

    @Test
    void findAll_withUnknownSortField_throwsPropertyReferenceException() {
        PageRequest sortedByUnknownField = PageRequest.of(0, 10, Sort.by("unknownField"));

        assertThatThrownBy(() -> documentRepository.findAll(sortedByUnknownField))
                .isInstanceOf(PropertyReferenceException.class);
    }

    @Test
    void deletingFolder_alsoDeletesItsDocuments() {
        folderRepository.delete(folderRepository.findById(personalFolderId).orElseThrow());
        entityManager.flush();

        assertThat(documentRepository.findAll()).extracting(Document::getTitle)
                .containsExactly("Contract signing receipt");
        assertThat(tagRepository.count()).isEqualTo(2);
    }

    // ---------- Test data helpers ----------

    private static Folder folder(String name) {
        Folder folder = new Folder();
        folder.setName(name);
        return folder;
    }

    private static Tag tag(String name) {
        Tag tag = new Tag();
        tag.setName(name);
        tag.setColor("#FF5733");
        return tag;
    }

    private static Document document(Folder folder, String title, DocumentType type, LocalDate expiryDate, Tag... tags) {
        Document document = new Document();
        document.setFolder(folder);
        document.setTitle(title);
        document.setType(type);
        document.setExpiryDate(expiryDate);
        document.setTags(new HashSet<>(List.of(tags)));
        return document;
    }
}
