package com.documentorganizer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.documentorganizer.dto.FolderRequest;
import com.documentorganizer.dto.FolderResponse;
import com.documentorganizer.entity.Folder;
import com.documentorganizer.exception.ResourceNotFoundException;
import com.documentorganizer.repository.FolderRepository;

@ExtendWith(MockitoExtension.class)
class FolderServiceTest {

    @Mock
    private FolderRepository folderRepository;

    @InjectMocks
    private FolderService folderService;

    @Test
    void createFolder_savesAndReturnsFolder() {
        when(folderRepository.save(any(Folder.class))).thenAnswer(invocation -> {
            Folder saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        FolderResponse response = folderService.createFolder(new FolderRequest("Personal", "Private papers"));

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("Personal");
        assertThat(response.description()).isEqualTo("Private papers");
    }

    @Test
    void getAllFolders_returnsRequestedPage() {
        Pageable pageable = PageRequest.of(0, 5);
        when(folderRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(folder(1L)), pageable, 1));

        Page<FolderResponse> page = folderService.getAllFolders(pageable);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).extracting(FolderResponse::name).containsExactly("Personal");
    }

    @Test
    void getFolderById_returnsFolder() {
        when(folderRepository.findById(1L)).thenReturn(Optional.of(folder(1L)));

        FolderResponse response = folderService.getFolderById(1L);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("Personal");
    }

    @Test
    void getFolderById_throwsWhenFolderMissing() {
        when(folderRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> folderService.getFolderById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Folder not found with id 99");
    }

    @Test
    void updateFolder_changesNameAndDescription() {
        Folder folder = folder(1L);
        when(folderRepository.findById(1L)).thenReturn(Optional.of(folder));

        FolderResponse response = folderService.updateFolder(1L, new FolderRequest("New name", "New description"));

        assertThat(folder.getName()).isEqualTo("New name");
        assertThat(folder.getDescription()).isEqualTo("New description");
        assertThat(response.name()).isEqualTo("New name");
    }

    @Test
    void updateFolder_throwsWhenFolderMissing() {
        when(folderRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> folderService.updateFolder(99L, new FolderRequest("Name", null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteFolder_deletesExistingFolder() {
        Folder folder = folder(1L);
        when(folderRepository.findById(1L)).thenReturn(Optional.of(folder));

        folderService.deleteFolder(1L);

        verify(folderRepository).delete(folder);
    }

    @Test
    void deleteFolder_throwsWhenFolderMissing() {
        when(folderRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> folderService.deleteFolder(99L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(folderRepository, never()).delete(any());
    }

    private static Folder folder(Long id) {
        Folder folder = new Folder();
        folder.setId(id);
        folder.setName("Personal");
        folder.setDescription("Private papers");
        return folder;
    }
}
