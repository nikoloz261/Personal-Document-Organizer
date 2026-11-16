package com.documentorganizer.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.documentorganizer.dto.FolderRequest;
import com.documentorganizer.dto.FolderResponse;
import com.documentorganizer.entity.Folder;
import com.documentorganizer.exception.ResourceNotFoundException;
import com.documentorganizer.repository.FolderRepository;

@Service
public class FolderService {

    private final FolderRepository folderRepository;

    public FolderService(FolderRepository folderRepository) {
        this.folderRepository = folderRepository;
    }

    @Transactional
    public FolderResponse createFolder(FolderRequest request) {
        Folder folder = new Folder();
        folder.setName(request.name());
        folder.setDescription(request.description());
        return FolderResponse.from(folderRepository.save(folder));
    }

    @Transactional(readOnly = true)
    public Page<FolderResponse> getAllFolders(Pageable pageable) {
        return folderRepository.findAll(pageable).map(FolderResponse::from);
    }

    @Transactional(readOnly = true)
    public FolderResponse getFolderById(Long id) {
        return FolderResponse.from(findFolder(id));
    }

    @Transactional
    public FolderResponse updateFolder(Long id, FolderRequest request) {
        Folder folder = findFolder(id);
        folder.setName(request.name());
        folder.setDescription(request.description());
        // No save() needed: changes to a loaded entity are written when the transaction commits
        return FolderResponse.from(folder);
    }

    @Transactional
    public void deleteFolder(Long id) {
        // The folder's documents are deleted too (cascade on Folder.documents)
        folderRepository.delete(findFolder(id));
    }

    private Folder findFolder(Long id) {
        return folderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Folder", id));
    }
}
