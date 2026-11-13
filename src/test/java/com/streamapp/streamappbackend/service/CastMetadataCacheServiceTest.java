package com.streamapp.streamappbackend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.streamapp.streamappbackend.dto.CastMemberDto;
import com.streamapp.streamappbackend.dto.TitleDetailDto;
import com.streamapp.streamappbackend.entity.MediaItem;
import com.streamapp.streamappbackend.repository.MediaItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CastMetadataCacheServiceTest {

    @TempDir
    Path cacheDirectory;

    @Mock
    MediaItemRepository mediaItemRepository;

    private CastMetadataCacheService cacheService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        cacheService = new CastMetadataCacheService(mediaItemRepository, new ObjectMapper(), cacheDirectory.toString());
    }

    @Test
    void persistsCastMembersAndReadsThemBackWithoutTmdb() {
        MediaItem item = new MediaItem();
        item.setTitle("Película");
        item.setCast("Actriz");
        when(mediaItemRepository.findByNormalizedPath("C:/media/pelicula.mp4")).thenReturn(Optional.of(item));
        TitleDetailDto detail = detailWithCast();

        TitleDetailDto persisted = cacheService.cacheCastImages("C:\\media\\pelicula.mp4", detail);
        TitleDetailDto offline = cacheService.findCachedDetails(
                "C:\\media\\pelicula.mp4", detail).orElseThrow();

        assertEquals("/api/tmdb/cast-images/" + "a".repeat(64), persisted.castMembers().get(0).profileUrl());
        assertEquals(persisted.castMembers(), offline.castMembers());
        verify(mediaItemRepository).save(item);
    }

    @Test
    void resolvesOnlyHashedImagesInsideCacheDirectory() throws Exception {
        String key = "b".repeat(64);
        Path image = cacheDirectory.resolve(key + ".jpg");
        Files.write(image, new byte[] { 1, 2, 3 });

        assertEquals(image, cacheService.findCachedImage(key).orElseThrow());
        assertTrue(cacheService.findCachedImage(".." + key).isEmpty());
    }

    @Test
    void returnsManuallySavedMetadataWithoutCastMembers() {
        MediaItem item = new MediaItem();
        item.setTitle("Título editado");
        item.setTitleOriginal("Título original editado");
        item.setYear(2024);
        item.setGenres("Drama");
        item.setOverview("Sinopsis editada");
        item.setCast("Actriz editada");
        item.setDirectors("Director editado");
        item.setMediaTypeDetail("movie");
        item.setMetadataProvider("manual");
        when(mediaItemRepository.findByNormalizedPath("C:/media/pelicula.mp4")).thenReturn(Optional.of(item));

        TitleDetailDto cached = cacheService.findCachedDetails(
                "C:\\media\\pelicula.mp4", detailWithCast()).orElseThrow();

        assertEquals("Título editado", cached.title());
        assertEquals("Título original editado", cached.titleOriginal());
        assertEquals(2024, cached.year());
        assertEquals("Drama", cached.genres());
        assertEquals("Sinopsis editada", cached.overview());
        assertEquals("Actriz editada", cached.cast());
        assertEquals("Director editado", cached.directors());
        assertTrue(cached.castMembers().isEmpty());
    }

    private TitleDetailDto detailWithCast() {
        return new TitleDetailDto(
                "Película", "Película", 2026, "", "", "Actriz", "", null, null, "movie",
                1L, null, null, null, null, null, null, null,
                List.of(new CastMemberDto("Actriz", "Personaje", "/api/tmdb/cast-images/" + "a".repeat(64))));
    }
}
