package com.streamapp.streamappbackend.service.explorer;

import com.streamapp.streamappbackend.dto.ExplorerRootStatsDto;
import com.streamapp.streamappbackend.entity.ExplorerFolderVisit;
import com.streamapp.streamappbackend.entity.RootFolderScan;
import com.streamapp.streamappbackend.entity.User;
import com.streamapp.streamappbackend.repository.ExplorerFolderVisitRepository;
import com.streamapp.streamappbackend.repository.RootFolderScanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ExplorerFolderMetricsService {

    private final UserRootsService userRootsService;
    private final ExplorerFolderVisitRepository visitRepository;
    private final RootFolderScanRepository scanRepository;

    public ExplorerFolderMetricsService(UserRootsService userRootsService,
                                        ExplorerFolderVisitRepository visitRepository,
                                        RootFolderScanRepository scanRepository) {
        this.userRootsService = userRootsService;
        this.visitRepository = visitRepository;
        this.scanRepository = scanRepository;
    }

    @Transactional
    public void recordScannedFolderCount(User user, String rootPath, long folderCount) {
        String normalizedRoot = normalize(rootPath);
        RootFolderScan scan = scanRepository.findByUserAndRootPath(user, normalizedRoot)
                .orElseGet(() -> {
                    RootFolderScan created = new RootFolderScan();
                    created.setUser(user);
                    created.setRootPath(normalizedRoot);
                    created.setRootPathHash(hash(normalizedRoot));
                    return created;
                });
        scan.setFolderCount(folderCount);
        scanRepository.save(scan);
    }

    @Transactional
    public void recordVisit(User user, Path folderPath) {
        Path normalizedFolder = folderPath.toAbsolutePath().normalize();
        String normalizedFolderValue = normalize(normalizedFolder.toString());
        String rootPath = userRootsService.getRoots(user).stream()
                .map(ExplorerFolderMetricsService::normalize)
                .filter(root -> normalizedFolderValue.equals(root) || normalizedFolderValue.startsWith(root + "/"))
                .max((left, right) -> Integer.compare(left.length(), right.length()))
                .orElseThrow(() -> new IllegalArgumentException("La carpeta no pertenece a una raíz configurada"));

        ExplorerFolderVisit visit = visitRepository.findByUserAndFolderPath(user, normalizedFolderValue)
                .orElseGet(() -> {
                    ExplorerFolderVisit created = new ExplorerFolderVisit();
                    created.setUser(user);
                    created.setFolderPath(normalizedFolderValue);
                    created.setFolderPathHash(hash(normalizedFolderValue));
                    return created;
                });
        visit.setRootPath(rootPath);
        visitRepository.save(visit);
    }

    @Transactional(readOnly = true)
    public List<ExplorerRootStatsDto> list(User user) {
        Map<String, RootFolderScan> scans = scanRepository.findAllByUser(user).stream()
                .collect(Collectors.toMap(RootFolderScan::getRootPath, Function.identity()));
        return userRootsService.getRoots(user).stream()
                .map(root -> {
                    String normalizedRoot = normalize(root);
                    RootFolderScan scan = scans.get(normalizedRoot);
                    return new ExplorerRootStatsDto(
                            root,
                            scan == null ? 0 : scan.getFolderCount(),
                            visitRepository.countByUserAndRootPath(user, normalizedRoot),
                            scan == null ? null : scan.getScannedAt());
                })
                .toList();
    }

    private static String normalize(String path) {
        String normalized = Path.of(path).toAbsolutePath().normalize().toString()
                .replace('\\', '/').replaceAll("/+$", "");
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")
                ? normalized.toLowerCase(Locale.ROOT)
                : normalized;
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("No se pudo calcular la clave de la ruta", e);
        }
    }
}
