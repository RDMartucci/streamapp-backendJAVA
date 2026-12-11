package com.streamapp.streamappbackend.service.library;

import com.streamapp.streamappbackend.dto.TitleDetailDto;
import com.streamapp.streamappbackend.entity.MediaItem;
import com.streamapp.streamappbackend.entity.User;
import com.streamapp.streamappbackend.repository.MediaItemRepository;
import com.streamapp.streamappbackend.service.TitleDetailsService;
import com.streamapp.streamappbackend.service.explorer.MediaTypeResolver;
import com.streamapp.streamappbackend.service.explorer.ExplorerFolderMetricsService;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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

    @Mock
    private ExplorerFolderMetricsService folderMetricsService;

    @Test
    void scanPreservesManuallyEditedTitleAndMediaType() throws Exception {
        Path mediaFile = Files.createFile(root.resolve("original-name.mkv"));
        Files.createDirectory(root.resolve("season-one"));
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
                libraryCatalogCleanupService,
                folderMetricsService);

        service.scan(user);

        assertEquals("Título editado manualmente", item.getTitle());
        assertEquals("series", item.getMediaTypeDetail());
        verify(mediaItemRepository).save(item);
        verify(folderMetricsService).recordScannedFolderCount(user, root.toString(), 2);
        verify(libraryCatalogCleanupService).removeMissingItems(List.of(root.toAbsolutePath().normalize()));
    }

    @Test
    void scanStoresOriginalTitleWhenCatalogMetadataIsAlreadyComplete() throws Exception {
        Path mediaFile = Files.createFile(root.resolve("localized-title.mkv"));
        String normalizedPath = mediaFile.toAbsolutePath().normalize().toString().replace('\\', '/');
        MediaItem item = new MediaItem();
        item.setId(2L);
        item.setPath(normalizedPath);
        item.setTitle("Título local");
        item.setMetadataProvider("tmdb");
        item.setMediaType(MediaItem.MediaType.VIDEO);
        item.setMediaTypeDetail("movie");
        item.setTmdbId(42L);
        item.setYear(2020);
        item.setGenres("Drama");
        item.setCast("Actor");
        item.setDirectors("Director");
        item.setVoteAverage(8.0);
        User user = new User();
        user.setUsername("test");
        when(userRootsService.getRoots(user)).thenReturn(List.of(root.toString()));
        when(mediaItemRepository.findByPath(normalizedPath)).thenReturn(Optional.of(item));
        when(mediaItemRepository.findByNormalizedPath(normalizedPath)).thenReturn(Optional.of(item));
        when(mediaItemRepository.findByNormalizedPathPrefix(normalizedPath.substring(0, normalizedPath.lastIndexOf('/'))))
                .thenReturn(List.of(item));
        when(titleDetailsService.getMovieDetails(eq(42), any(java.util.function.BooleanSupplier.class)))
                .thenReturn(new TitleDetailDto(
                        "Título local", "Original title", 2020, "Drama", "Overview", "Actor", "Director",
                        "", null, "movie", 42L, 8.0, List.of(), 120, "", "", "", null, List.of()));

        LibraryCatalogService service = new LibraryCatalogService(
                userRootsService,
                new MediaTypeResolver(),
                new TitleParser(),
                mediaItemRepository,
                mediaItemDtoMapper,
                titleDetailsService,
                libraryCatalogCleanupService,
                folderMetricsService);

        service.scan(user);

        assertEquals("Original title", item.getTitleOriginal());
    }
}
