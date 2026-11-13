package com.streamapp.streamappbackend.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.streamapp.streamappbackend.dto.CastMemberDto;
import com.streamapp.streamappbackend.dto.TitleDetailDto;
import com.streamapp.streamappbackend.entity.MediaItem;
import com.streamapp.streamappbackend.repository.MediaItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Service
public class CastMetadataCacheService {

    private static final Logger log = LoggerFactory.getLogger(CastMetadataCacheService.class);
    private static final String LOCAL_IMAGE_PREFIX = "/api/tmdb/cast-images/";
    private static final int MAX_IMAGE_BYTES = 1_048_576;

    private final MediaItemRepository mediaItemRepository;
    private final ObjectMapper objectMapper;
    private final Path cacheDirectory;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public CastMetadataCacheService(
            MediaItemRepository mediaItemRepository,
            ObjectMapper objectMapper,
            @Value("${app.media.cast-image-cache-dir}") String cacheDirectory) {
        this.mediaItemRepository = mediaItemRepository;
        this.objectMapper = objectMapper;
        this.cacheDirectory = Path.of(cacheDirectory).toAbsolutePath().normalize();
    }

    public Optional<TitleDetailDto> findCachedDetails(String mediaPath, TitleDetailDto fallback) {
        return findMediaItem(mediaPath)
                .flatMap(item -> {
                    boolean manual = "manual".equalsIgnoreCase(item.getMetadataProvider());
                    if (!manual && (item.getCastMembers() == null || item.getCastMembers().isBlank())) {
                        return Optional.empty();
                    }
                    List<CastMemberDto> members = List.of();
                    try {
                        if (item.getCastMembers() != null && !item.getCastMembers().isBlank()) {
                            List<CastMemberDto> cachedMembers = objectMapper.readValue(
                                    item.getCastMembers(), new TypeReference<>() {});
                            members = cachedMembers == null ? List.of() : cachedMembers;
                        }
                    } catch (IOException e) {
                        log.warn("No se pudo leer el reparto en caché de {}", mediaPath, e);
                        if (!manual) return Optional.empty();
                    }
                    if (!manual && members.isEmpty()) return Optional.empty();
                    return Optional.of(new TitleDetailDto(
                            manual ? item.getTitle() : valueOrFallback(item.getTitle(), fallback.title()),
                            manual ? item.getTitleOriginal() : valueOrFallback(item.getTitleOriginal(), fallback.titleOriginal()),
                            manual ? item.getYear() : item.getYear() != null ? item.getYear() : fallback.year(),
                            manual ? item.getGenres() : valueOrFallback(item.getGenres(), fallback.genres()),
                            manual ? item.getOverview() : valueOrFallback(item.getOverview(), fallback.overview()),
                            manual ? item.getCast() : valueOrFallback(item.getCast(), fallback.cast()),
                            manual ? item.getDirectors() : valueOrFallback(item.getDirectors(), fallback.directors()),
                            fallback.trailerUrl(),
                            manual ? item.getPosterUrl() : item.getPosterUrl() != null ? item.getPosterUrl() : fallback.posterUrl(),
                            manual ? item.getMediaTypeDetail()
                                    : "series".equals(item.getMediaTypeDetail()) ? "series" : fallback.mediaType(),
                            item.getTmdbId() != null ? item.getTmdbId() : fallback.tmdbId(),
                            manual ? item.getVoteAverage()
                                    : item.getVoteAverage() != null ? item.getVoteAverage() : fallback.voteAverage(),
                            fallback.seasons(),
                            fallback.runtime(),
                            fallback.countries(),
                            fallback.studios(),
                            fallback.releaseDate(),
                            manual ? item.getBackdropUrl() : item.getBackdropUrl() != null ? item.getBackdropUrl() : fallback.backdropUrl(),
                            members));
                });
    }

    public TitleDetailDto cacheCastImages(String mediaPath, TitleDetailDto detail) {
        if (detail.castMembers() == null || detail.castMembers().isEmpty()) return detail;
        List<CastMemberDto> members = detail.castMembers().stream()
                .map(this::cacheImage)
                .toList();
        findMediaItem(mediaPath).ifPresent(item -> {
            try {
                item.setCast(detail.cast());
                item.setCastMembers(objectMapper.writeValueAsString(members));
                mediaItemRepository.save(item);
            } catch (IOException e) {
                log.warn("No se pudo guardar el reparto en caché para {}", mediaPath, e);
            }
        });
        return new TitleDetailDto(
                detail.title(), detail.titleOriginal(), detail.year(), detail.genres(), detail.overview(),
                detail.cast(), detail.directors(), detail.trailerUrl(), detail.posterUrl(), detail.mediaType(),
                detail.tmdbId(), detail.voteAverage(), detail.seasons(), detail.runtime(), detail.countries(),
                detail.studios(), detail.releaseDate(), detail.backdropUrl(), members);
    }

    public Optional<Path> findCachedImage(String key) {
        if (key == null || !key.matches("[a-f0-9]{64}")) return Optional.empty();
        for (String extension : List.of(".jpg", ".jpeg", ".png", ".webp")) {
            Path image = cacheDirectory.resolve(key + extension).normalize();
            if (image.startsWith(cacheDirectory) && Files.isRegularFile(image)) return Optional.of(image);
        }
        return Optional.empty();
    }

    private CastMemberDto cacheImage(CastMemberDto member) {
        if (member.profileUrl() == null || member.profileUrl().startsWith(LOCAL_IMAGE_PREFIX)) return member;
        try {
            URI uri = URI.create(member.profileUrl());
            if (!"https".equals(uri.getScheme()) || !"image.tmdb.org".equalsIgnoreCase(uri.getHost())) return member;
            String extension = extension(uri.getPath());
            if (extension == null) return member;
            String key = sha256(uri.getPath());
            Path image = cacheDirectory.resolve(key + extension).normalize();
            if (!image.startsWith(cacheDirectory)) return member;
            if (!Files.isRegularFile(image)) download(uri, image);
            if (Files.isRegularFile(image)) {
                return new CastMemberDto(member.name(), member.character(), LOCAL_IMAGE_PREFIX + key);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Se interrumpió la descarga de la foto de {}", member.name());
        } catch (IOException | IllegalArgumentException | NoSuchAlgorithmException e) {
            log.warn("No se pudo guardar la foto de {} para uso sin conexión: {}", member.name(), e.getMessage());
        }
        return member;
    }

    private void download(URI uri, Path destination) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(8))
                .header("Accept", "image/jpeg,image/png,image/webp")
                .GET()
                .build();
        HttpResponse<java.io.InputStream> response = httpClient.send(
                request, HttpResponse.BodyHandlers.ofInputStream());
        try (java.io.InputStream body = response.body()) {
            if (response.statusCode() != 200) return;
            String contentType = response.headers().firstValue("Content-Type").orElse("");
            if (!contentType.startsWith("image/")) return;
            byte[] bytes = body.readNBytes(MAX_IMAGE_BYTES + 1);
            if (bytes.length > MAX_IMAGE_BYTES) {
                log.warn("Se omitió una foto de reparto mayor a {} bytes", MAX_IMAGE_BYTES);
                return;
            }
            Files.createDirectories(cacheDirectory);
            Path temporary = Files.createTempFile(cacheDirectory, "cast-", ".tmp");
            try {
                Files.write(temporary, bytes);
                try {
                    Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
        }
    }

    private Optional<MediaItem> findMediaItem(String mediaPath) {
        if (mediaPath == null || mediaPath.isBlank()) return Optional.empty();
        String normalized = mediaPath.replace('\\', '/');
        return mediaItemRepository.findByNormalizedPath(normalized)
                .or(() -> mediaItemRepository.findByPath(mediaPath));
    }

    private String valueOrFallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String extension(String path) {
        String lower = path.toLowerCase(java.util.Locale.ROOT);
        for (String extension : List.of(".jpeg", ".jpg", ".png", ".webp")) {
            if (lower.endsWith(extension)) return extension;
        }
        return null;
    }

    private String sha256(String value) throws NoSuchAlgorithmException {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }
}
