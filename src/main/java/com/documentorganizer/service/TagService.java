package com.documentorganizer.service;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.documentorganizer.dto.TagRequest;
import com.documentorganizer.dto.TagResponse;
import com.documentorganizer.entity.Tag;
import com.documentorganizer.repository.TagRepository;
import com.documentorganizer.repository.DocumentRepository;
import com.documentorganizer.exception.ResourceNotFoundException;

@Service
public class TagService {

    private final TagRepository tagRepository;
    private final DocumentRepository documentRepository;

    public TagService(TagRepository tagRepository, DocumentRepository documentRepository) {
        this.tagRepository = tagRepository;
        this.documentRepository = documentRepository;
    }

    @Transactional
    public TagResponse createTag(TagRequest request) {
        Tag tag = new Tag();
        tag.setName(request.name());
        tag.setColor(request.color());
        return TagResponse.from(tagRepository.save(tag));
    }

    // All tags in alphabetical order
    @Transactional(readOnly = true)
    public List<TagResponse> getAllTags() {
        return tagRepository.findAll(Sort.by("name")).stream()
                .map(TagResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public TagResponse getTagById(Long id) {
        return TagResponse.from(findTag(id));
    }

    @Transactional
    public TagResponse updateTag(Long id, TagRequest request) {
        Tag tag = findTag(id);
        tag.setName(request.name());
        tag.setColor(request.color());
        return TagResponse.from(tag);
    }

    @Transactional
    public void deleteTag(Long id) {
        Tag tag = findTag(id);
        // Documents own the join table. Remove associations before deleting the tag.
        documentRepository.findByTagsId(id).forEach(document -> document.getTags().remove(tag));
        tagRepository.delete(tag);
    }

    private Tag findTag(Long id) {
        return tagRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Tag", id));
    }
}
