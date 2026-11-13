package com.streamapp.streamappbackend.service;

import com.streamapp.streamappbackend.entity.MediaItem;
import com.streamapp.streamappbackend.repository.FavoriteRepository;
import com.streamapp.streamappbackend.repository.MediaItemRepository;
import com.streamapp.streamappbackend.repository.PlaylistRepository;
import com.streamapp.streamappbackend.service.library.LibraryCatalogCleanupService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LibraryCatalogCleanupServiceTest {

    @TempDir
    Path root;

    @Mock
    private MediaItemRepository mediaItemRepository;

    @Mock
    private FavoriteRepository favoriteRepository;

    @Mock
    private PlaylistRepository playlistRepository;

    @Test
    void removesOnlyMissingFilesAndTheirReferencesAfterSuccessfulScan() throws Exception {
        Path existingFile = Files.createFile(root.resolve("existing.mkv"));
        MediaItem existing = mediaItem(1L, existingFile);
        MediaItem missing = mediaItem(2L, root.resolve("deleted.mkv"));
        String rootPrefix = root.toAbsolutePath().normalize().toString().replace('\\', '/') + "/";
        when(mediaItemRepository.findByNormalizedPathPrefix(rootPrefix)).thenReturn(List.of(existing, missing));

        LibraryCatalogCleanupService cleanupService = new LibraryCatalogCleanupService(
                mediaItemRepository, favoriteRepository, playlistRepository);

        assertEquals(1, cleanupService.removeMissingItems(List.of(root)));

        verify(favoriteRepository).deleteByMediaItemIn(List.of(missing));
        verify(playlistRepository).deleteItemsByMediaItemIds(List.of(2L));
        verify(mediaItemRepository).deleteAll(List.of(missing));
    }

    @Test
    void doesNotQueryOrDeleteWhenNoRootWasCompletelyScanned() {
        LibraryCatalogCleanupService cleanupService = new LibraryCatalogCleanupService(
                mediaItemRepository, favoriteRepository, playlistRepository);

        assertEquals(0, cleanupService.removeMissingItems(List.of()));

        verifyNoInteractions(mediaItemRepository, favoriteRepository, playlistRepository);
    }

    private MediaItem mediaItem(Long id, Path path) {
        MediaItem item = new MediaItem();
        item.setId(id);
        item.setPath(path.toAbsolutePath().normalize().toString());
        return item;
    }
}
