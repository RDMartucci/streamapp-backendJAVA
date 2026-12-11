package com.streamapp.streamappbackend.service.playback;

import com.streamapp.streamappbackend.dto.PlaybackStartResponse;
import com.streamapp.streamappbackend.dto.PlaybackStatsDto;
import com.streamapp.streamappbackend.entity.PlaybackSession;
import com.streamapp.streamappbackend.entity.User;
import com.streamapp.streamappbackend.exception.NotFoundException;
import com.streamapp.streamappbackend.repository.PlaybackSessionRepository;
import com.streamapp.streamappbackend.service.explorer.PathAccessValidator;
import com.streamapp.streamappbackend.service.streaming.PlaybackReportTokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PlaybackService {

    private static final String BROWSER = "BROWSER";
    private static final String VLC = "VLC";
    private static final long MAX_POSITION_SECONDS = 2_592_000;

    private final PlaybackSessionRepository sessionRepository;
    private final PathAccessValidator pathAccessValidator;
    private final PlaybackReportTokenService reportTokenService;

    public PlaybackService(PlaybackSessionRepository sessionRepository,
                           PathAccessValidator pathAccessValidator,
                           PlaybackReportTokenService reportTokenService) {
        this.sessionRepository = sessionRepository;
        this.pathAccessValidator = pathAccessValidator;
        this.reportTokenService = reportTokenService;
    }

    @Transactional
    public PlaybackStartResponse startBrowser(User user, String rawPath, boolean resume) {
        return createSession(user, rawPath, BROWSER, true, resume);
    }

    @Transactional
    public PlaybackStartResponse prepareVlc(User user, String rawPath, boolean resume) {
        return createSession(user, rawPath, VLC, false, resume);
    }

    private PlaybackStartResponse createSession(User user, String rawPath, String player, boolean started, boolean resume) {
        Path file = resolveMediaPath(user, rawPath);
        String path = file.toString().replace('\\', '/');
        long resumePosition = resume
                ? sessionRepository.findFirstByUserAndPathAndPlayerOrderByUpdatedAtDesc(user, path, player)
                    .map(PlaybackSession::getPositionSeconds)
                    .orElse(0L)
                : 0L;
        PlaybackSession session = new PlaybackSession();
        session.setId(UUID.randomUUID().toString());
        session.setUser(user);
        session.setPath(path);
        session.setPlayer(player);
        session.setStarted(started);
        session.setPositionSeconds(resumePosition);
        sessionRepository.save(session);
        String reportToken = VLC.equals(player)
                ? reportTokenService.generate(user.getUsername(), session.getId())
                : null;
        return new PlaybackStartResponse(session.getId(), resumePosition, reportToken);
    }

    @Transactional
    public void saveBrowserProgress(User user, String sessionId, long positionSeconds) {
        PlaybackSession session = sessionRepository.findByIdAndUser(sessionId, user)
                .orElseThrow(() -> new NotFoundException("Sesión de reproducción no encontrada"));
        if (!BROWSER.equals(session.getPlayer())) {
            throw new IllegalArgumentException("La sesión no corresponde al reproductor del navegador");
        }
        session.setPositionSeconds(clampPosition(positionSeconds));
    }

    @Transactional
    public void reportVlc(String token, String event, long positionSeconds) {
        PlaybackReportTokenService.ReportToken report = reportTokenService.parse(token);
        PlaybackSession session = sessionRepository.findById(report.sessionId())
                .orElseThrow(() -> new NotFoundException("Sesión VLC no encontrada"));
        if (!VLC.equals(session.getPlayer())
                || !report.username().equals(session.getUser().getUsername())) {
            throw new IllegalArgumentException("Token de reporte no corresponde a esta sesión VLC");
        }
        if ("started".equals(event)) {
            session.setStarted(true);
        } else if (!"progress".equals(event) && !"stopped".equals(event)) {
            throw new IllegalArgumentException("Evento de reproducción no válido");
        }
        session.setPositionSeconds(clampPosition(positionSeconds));
    }

    @Transactional(readOnly = true)
    public List<PlaybackStatsDto> stats(User user) {
        Map<String, MutableStats> byPath = new HashMap<>();
        for (PlaybackSession session : sessionRepository.findAllByUser(user)) {
            MutableStats stats = byPath.computeIfAbsent(session.getPath(), ignored -> new MutableStats());
            boolean browser = BROWSER.equals(session.getPlayer());
            if (session.isStarted()) {
                if (browser) stats.browserPlayCount++;
                else stats.vlcPlayCount++;
            }
            if (session.getUpdatedAt() != null
                    && (browser ? stats.browserUpdatedAt == null || session.getUpdatedAt().isAfter(stats.browserUpdatedAt)
                    : stats.vlcUpdatedAt == null || session.getUpdatedAt().isAfter(stats.vlcUpdatedAt))) {
                if (browser) {
                    stats.browserUpdatedAt = session.getUpdatedAt();
                    stats.browserPositionSeconds = session.getPositionSeconds();
                } else {
                    stats.vlcUpdatedAt = session.getUpdatedAt();
                    stats.vlcPositionSeconds = session.getPositionSeconds();
                }
            }
        }
        List<PlaybackStatsDto> result = new ArrayList<>();
        byPath.forEach((path, stats) -> result.add(new PlaybackStatsDto(
                path,
                stats.browserPlayCount,
                stats.vlcPlayCount,
                stats.browserPositionSeconds,
                stats.vlcPositionSeconds)));
        return result;
    }

    private Path resolveMediaPath(User user, String rawPath) {
        Path path = pathAccessValidator.resolveWithinRoots(user, rawPath);
        if (!Files.isRegularFile(path)) {
            throw new NotFoundException("El archivo ya no existe: " + rawPath);
        }
        return path;
    }

    private long clampPosition(long positionSeconds) {
        return Math.min(positionSeconds, MAX_POSITION_SECONDS);
    }

    private static class MutableStats {
        long browserPlayCount;
        long vlcPlayCount;
        long browserPositionSeconds;
        long vlcPositionSeconds;
        java.time.Instant browserUpdatedAt;
        java.time.Instant vlcUpdatedAt;
    }
}
