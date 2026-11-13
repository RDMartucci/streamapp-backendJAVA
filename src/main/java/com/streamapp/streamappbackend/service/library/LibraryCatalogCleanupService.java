package com.streamapp.streamappbackend.service.library;

import com.streamapp.streamappbackend.entity.MediaItem;
import com.streamapp.streamappbackend.repository.FavoriteRepository;
import com.streamapp.streamappbackend.repository.MediaItemRepository;
import com.streamapp.streamappbackend.repository.PlaylistRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

@Service
public class LibraryCatalogCleanupService {

    private final MediaItemRepository mediaItemRepository;
    private final FavoriteRepository favoriteRepository;
    private final PlaylistRepository playlistRepository;

    public LibraryCatalogCleanupService(
            MediaItemRepository mediaItemRepository,
            FavoriteRepository favoriteRepository,
            PlaylistRepository playlistRepository) {
        this.mediaItemRepository = mediaItemRepository;
        this.favoriteRepository = favoriteRepository;
        this.playlistRepository = playlistRepository;
    }

    @Transactional
    public int removeMissingItems(List<Path> scannedRoots) {
        LinkedHashMap<Long, MediaItem> missingItems = new LinkedHashMap<>();
        for (Path root : scannedRoots) {
            String normalizedRoot = normalizePath(root);
            String prefix = normalizedRoot.endsWith("/") ? normalizedRoot : normalizedRoot + "/";
            String normalizedPrefix = prefix.toLowerCase(Locale.ROOT);
            for (MediaItem item : mediaItemRepository.findByNormalizedPathPrefix(prefix)) {
                String itemPath = item.getPath().replace('\\', '/').toLowerCase(Locale.ROOT);
                if (itemPath.startsWith(normalizedPrefix)
                        && !Files.isRegularFile(Path.of(item.getPath()))) {
                    missingItems.put(item.getId(), item);
                }
            }
        }

        if (missingItems.isEmpty()) return 0;

        List<MediaItem> items = List.copyOf(missingItems.values());
        List<Long> ids = items.stream().map(MediaItem::getId).toList();
        favoriteRepository.deleteByMediaItemIn(items);
        playlistRepository.deleteItemsByMediaItemIds(ids);
        mediaItemRepository.deleteAll(items);
        return items.size();
    }

    private String normalizePath(Path path) {
        return path.toAbsolutePath().normalize().toString().replace('\\', '/');
    }
}
