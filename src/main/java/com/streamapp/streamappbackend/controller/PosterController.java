package com.streamapp.streamappbackend.controller;

import com.streamapp.streamappbackend.entity.MediaItem;
import com.streamapp.streamappbackend.entity.User;
import com.streamapp.streamappbackend.exception.NotFoundException;
import com.streamapp.streamappbackend.repository.UserRepository;
import com.streamapp.streamappbackend.service.TmdbService;
import com.streamapp.streamappbackend.service.explorer.TitleParser;
import com.streamapp.streamappbackend.service.media.MediaItemService;
import com.streamapp.streamappbackend.repository.MediaItemRepository;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;

@RestController
@RequestMapping("/api/poster")
public class PosterController {

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private TmdbService tmdbService;

    @Autowired
    private TitleParser titleParser;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MediaItemService mediaItemService;

    @Autowired
    private MediaItemRepository mediaItemRepository;

    @PostConstruct
    public void init() {
        if (entityManager == null) {
            // Fallback: intentar obtener el entityManager del contexto spring
            // (esto es solo para evitar errores en pruebas sin spring full context)
        }
    }

    /**
     * Busca un poster en TMDB por título.
     * Parámetro de consulta: q=título a buscar
     */
    @GetMapping
    public ResponseEntity<Map<String, String>> search(@RequestParam("q") String title) {
        String posterUrl = tmdbService.searchPoster(title);
        java.util.Map<String, String> result = new java.util.HashMap<>();
        if (posterUrl != null) {
            result.put("posterUrl", posterUrl);
            result.put("found", "true");
        } else {
            result.put("found", "false");
        }
        return ResponseEntity.ok(result);
    }

    /**
     * Asigna un posterUrl manual a un MediaItem.
     * Body JSON: { "posterUrl": "https://..." }
     */
    @PutMapping("/media/{id}")
    @Transactional
    public ResponseEntity<MediaItem> setPoster(@PathVariable Long id, @RequestBody java.util.Map<String, String> body) {
        String posterUrl = body.get("posterUrl");
        if (posterUrl == null || posterUrl.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        MediaItem item = entityManager.find(MediaItem.class, id);
        if (item == null) {
            throw new NotFoundException("MediaItem no encontrado id=" + id);
        }

        item.setPosterUrl(posterUrl);
        entityManager.merge(item);
        return ResponseEntity.ok(item);
    }

    /**
     * Quita el poster de un MediaItem (lo pone en null).
     */
    @DeleteMapping("/media/{id}")
    @Transactional
    public ResponseEntity<Void> removePoster(@PathVariable Long id) {
        MediaItem item = entityManager.find(MediaItem.class, id);
        if (item == null) {
            throw new NotFoundException("MediaItem no encontrado id=" + id);
        }

        item.setPosterUrl(null);
        entityManager.merge(item);
        return ResponseEntity.ok().build();
    }

    /**
     * Guarda el posterUrl para un archivo por su path absoluto.
     * Body JSON: { "path": "C:/media/...mkv", "posterUrl": "https://..." }
     * Si el MediaItem no existe aún, lo crea.
     */
    @PutMapping("/by-path")
    @Transactional(rollbackFor = Exception.class)
    public ResponseEntity<Map<String, String>> setPosterByPath(Authentication authentication, @RequestBody Map<String, String> body) {
        String path = body.get("path");
        String posterUrl = body.get("posterUrl");
        if (path == null || path.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        try {
            String normalized = path.replace('\\', '/');
            MediaItem item = mediaItemRepository.findByPath(normalized)
                    .orElseGet(() -> mediaItemRepository.findByPath(path)
                            .orElseGet(() -> mediaItemRepository.findByNormalizedPath(normalized)
                                    .orElse(null)));
            if (item == null) {
                if (authentication != null) {
                    User user = userRepository.findByUsername(authentication.getName()).orElse(null);
                    if (user != null) {
                        Path p = Paths.get(path);
                        item = mediaItemService.findOrCreate(p);
                    } else {
                        return ResponseEntity.status(404).body(Map.of("error", "Usuario no encontrado"));
                    }
                } else {
                    return ResponseEntity.status(404).body(Map.of("error", "MediaItem no encontrado para path: " + path));
                }
            }
            String metadataProvider = body.get("metadataProvider");
            if ("manual".equalsIgnoreCase(item.getMetadataProvider())
                    && !"manual".equalsIgnoreCase(metadataProvider)) {
                return ResponseEntity.ok(Map.of("posterUrl", item.getPosterUrl() == null ? "" : item.getPosterUrl()));
            }
            Long tmdbId = parseTmdbId(body.get("tmdbId"));
            if (tmdbId != null) item.setTmdbId(tmdbId);
            if (posterUrl != null && !posterUrl.isBlank()) {
                item.setPosterUrl(posterUrl);
            }
            String yearStr = body.get("year");
            if (yearStr != null && !yearStr.isBlank()) try { item.setYear(Integer.parseInt(yearStr)); } catch (NumberFormatException ignored) {}
            if (body.get("genres") != null) item.setGenres(body.get("genres"));
            String voteStr = body.get("voteAverage");
            if (voteStr != null && !voteStr.isBlank()) try { item.setVoteAverage(Double.parseDouble(voteStr)); } catch (NumberFormatException ignored) {}
            if (body.get("titleOriginal") != null) item.setTitleOriginal(body.get("titleOriginal"));
            if (body.get("title") != null && !body.get("title").isBlank()) item.setTitle(body.get("title"));
            if (body.get("overview") != null) item.setOverview(body.get("overview"));
            if (body.get("cast") != null) item.setCast(body.get("cast"));
            if (body.get("castMembers") != null) item.setCastMembers(body.get("castMembers"));
            if (body.get("directors") != null) item.setDirectors(body.get("directors"));
            if (body.get("mediaType") != null) item.setMediaTypeDetail(body.get("mediaType"));
            if (body.containsKey("backdropUrl")) {
                item.setBackdropUrl(body.get("backdropUrl"));
            }
            if (metadataProvider != null && !metadataProvider.isBlank()) {
                item.setMetadataProvider(metadataProvider);
            }
            java.time.Instant updatedAt = java.time.Instant.now();
            item.setMetadataUpdatedAt(updatedAt);
            mediaItemRepository.saveAndFlush(item);
            if (tmdbId != null && posterUrl != null && !posterUrl.isBlank()
                    && item.getMediaTypeDetail() != null) {
                for (MediaItem copy : mediaItemRepository.findAllByTmdbIdAndMediaTypeDetail(
                        tmdbId, item.getMediaTypeDetail())) {
                    if (copy.getId().equals(item.getId())) continue;
                    copy.setPosterUrl(item.getPosterUrl());
                    copy.setTitleOriginal(item.getTitleOriginal());
                    copy.setYear(item.getYear());
                    copy.setGenres(item.getGenres());
                    copy.setVoteAverage(item.getVoteAverage());
                    copy.setOverview(item.getOverview());
                    copy.setCast(item.getCast());
                    copy.setCastMembers(item.getCastMembers());
                    copy.setDirectors(item.getDirectors());
                    copy.setBackdropUrl(item.getBackdropUrl());
                    copy.setMetadataProvider(item.getMetadataProvider());
                    copy.setMetadataUpdatedAt(updatedAt);
                }
            }
            return ResponseEntity.ok(Map.of("posterUrl", posterUrl == null ? "" : posterUrl));
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(409).body(Map.of("error", "Conflicto de datos: " + e.getMessage()));
        } catch (Exception e) {
            System.err.println("Error updating poster for path " + path + ": " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(500).body(Map.of("error", "Error interno: " + e.getMessage()));
        }
    }

    private Long parseTmdbId(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            long tmdbId = Long.parseLong(value);
            return tmdbId > 0 ? tmdbId : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}