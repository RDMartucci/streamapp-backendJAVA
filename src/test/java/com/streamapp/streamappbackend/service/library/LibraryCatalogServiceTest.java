package com.streamapp.streamappbackend.service.library;

import com.streamapp.streamappbackend.entity.MediaItem;
import com.streamapp.streamappbackend.entity.User;
import com.streamapp.streamappbackend.repository.MediaItemRepository;
import com.streamapp.streamappbackend.service.TitleDetailsService;
import com.streamapp.streamappbackend.service.explorer.MediaTypeResolver;
import com.streamapp.streamappbackend.service.explorer.TitleParser;
import com.streamapp.streamappbackend.service.explorer.UserRootsService;
import com.streamapp.streamappbackend.service.media.MediaItemDtoMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LibraryCatalogServiceTest {

    @TempDir
    Path root;

    @Mock
    private UserRootsService userRootsService;

    @Mock
    private MediaItemRepository mediaItemRepository;

    @Mock
    private MediaItemDtoMapper mediaItemDtoMapper;

    @Mock
    private TitleDetailsService titleDetailsService;

    @Mock
    private LibraryCatalogCleanupService libraryCatalogCleanupService;

    @Test
    void scanPreservesManuallyEditedTitleAndMediaType() throws Exception {
        Path mediaFile = Files.createFile(root.resolve("original-name.mkv"));
        String normalizedPath = mediaFile.toAbsolutePath().normalize().toString().replace('\\', '/');
        MediaItem item = new MediaItem();
        item.setId(1L);
        item.setPath(normalizedPath);
        item.setTitle("Título editado manualmente");
        item.setMetadataProvider("manual");
        item.setMediaTypeDetail("series");
        User user = new User();
        user.setUsername("test");
        when(userRootsService.getRoots(user)).thenReturn(List.of(root.toString()));
        when(mediaItemRepository.findByPath(normalizedPath)).thenReturn(Optional.of(item));
        when(mediaItemRepository.findByNormalizedPath(normalizedPath)).thenReturn(Optional.of(item));
        when(mediaItemRepository.findByNormalizedPathPrefix(normalizedPath.substring(0, normalizedPath.lastIndexOf('/'))))
                .thenReturn(List.of(item));

        LibraryCatalogService service = new LibraryCatalogService(
                userRootsService,
                new MediaTypeResolver(),
                new TitleParser(),
                mediaItemRepository,
                mediaItemDtoMapper,
                titleDetailsService,
                libraryCatalogCleanupService);

        service.scan(user);

        assertEquals("Título editado manualmente", item.getTitle());
        assertEquals("series", item.getMediaTypeDetail());
        verify(mediaItemRepository).save(item);
        verify(libraryCatalogCleanupService).removeMissingItems(List.of(root.toAbsolutePath().normalize()));
    }
}
