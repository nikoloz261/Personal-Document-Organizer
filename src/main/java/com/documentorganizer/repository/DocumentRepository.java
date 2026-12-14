package com.documentorganizer.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.documentorganizer.entity.Document;
import com.documentorganizer.entity.DocumentType;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {
    List<Document> findByTagsId(Long tagId);

    // ---------- Method-name queries: Spring builds the query from the method name ----------

    // Documents whose title contains the given text (case-insensitive)
    Page<Document> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    // Same as above, but only documents of the given type
    Page<Document> findByTitleContainingIgnoreCaseAndType(String title, DocumentType type, Pageable pageable);

    // All documents of one folder
    List<Document> findByFolderId(Long folderId);

    // Documents of one folder that have the given type
    List<Document> findByFolderIdAndType(Long folderId, DocumentType type);

    // ---------- Custom @Query methods: we write the JPQL ourselves ----------

    // Documents whose expiry date falls between the two dates (both included)
    @Query("SELECT d FROM Document d WHERE d.expiryDate BETWEEN :startDate AND :endDate")
    List<Document> findExpiringBetween(@Param("startDate") LocalDate startDate,
                                       @Param("endDate") LocalDate endDate,
                                       Sort sort);

    // Documents that have a tag with the given name (case-insensitive)
    @Query("SELECT DISTINCT d FROM Document d JOIN d.tags tag WHERE LOWER(tag.name) = LOWER(:tagName)")
    List<Document> findByTagName(@Param("tagName") String tagName);
}
