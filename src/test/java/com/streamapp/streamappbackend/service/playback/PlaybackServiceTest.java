package com.streamapp.streamappbackend.service.playback;

import com.streamapp.streamappbackend.entity.PlaybackSession;
import com.streamapp.streamappbackend.entity.User;
import com.streamapp.streamappbackend.repository.PlaybackSessionRepository;
import com.streamapp.streamappbackend.service.explorer.PathAccessValidator;
import com.streamapp.streamappbackend.service.streaming.PlaybackReportTokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlaybackServiceTest {

    @TempDir
    Path root;

    @Mock
    private PlaybackSessionRepository sessionRepository;

    @Mock
    private PathAccessValidator pathAccessValidator;

    @Mock
    private PlaybackReportTokenService reportTokenService;

    @Test
    void startBrowserUsesSavedPositionAndCreatesStartedSession() throws Exception {
        Path mediaFile = Files.createFile(root.resolve("movie.mp4"));
        String normalizedPath = normalize(mediaFile);
        User user = user();
        PlaybackSession previous = session("BROWSER", mediaFile, user, 83, true);
        when(pathAccessValidator.resolveWithinRoots(user, mediaFile.toString())).thenReturn(mediaFile);
        when(sessionRepository.findFirstByUserAndPathAndPlayerOrderByUpdatedAtDesc(
                user, normalizedPath, "BROWSER")).thenReturn(Optional.of(previous));

        PlaybackService service = new PlaybackService(sessionRepository, pathAccessValidator, reportTokenService);
        var response = service.startBrowser(user, mediaFile.toString(), true);

        assertEquals(83, response.resumePositionSeconds());
        assertNotNull(response.sessionId());
        ArgumentCaptor<PlaybackSession> sessionCaptor = ArgumentCaptor.forClass(PlaybackSession.class);
        verify(sessionRepository).save(sessionCaptor.capture());
        assertTrue(sessionCaptor.getValue().isStarted());
        assertEquals(83, sessionCaptor.getValue().getPositionSeconds());
    }

    @Test
    void startBrowserWithoutResumeResetsTheSavedPosition() throws Exception {
        Path mediaFile = Files.createFile(root.resolve("movie.mp4"));
        User user = user();
        when(pathAccessValidator.resolveWithinRoots(user, mediaFile.toString())).thenReturn(mediaFile);

        PlaybackService service = new PlaybackService(sessionRepository, pathAccessValidator, reportTokenService);
        service.startBrowser(user, mediaFile.toString(), false);

        ArgumentCaptor<PlaybackSession> sessionCaptor = ArgumentCaptor.forClass(PlaybackSession.class);
        verify(sessionRepository).save(sessionCaptor.capture());
        assertEquals(0, sessionCaptor.getValue().getPositionSeconds());
    }

    @Test
    void prepareVlcCreatesUncountedSessionAndSignedReportToken() throws Exception {
        Path mediaFile = Files.createFile(root.resolve("movie.mp4"));
        User user = user();
        when(pathAccessValidator.resolveWithinRoots(user, mediaFile.toString())).thenReturn(mediaFile);
        when(reportTokenService.generate(eq("test"), org.mockito.ArgumentMatchers.any()))
                .thenReturn("signed-report-token");

        PlaybackService service = new PlaybackService(sessionRepository, pathAccessValidator, reportTokenService);
        var response = service.prepareVlc(user, mediaFile.toString(), false);

        assertEquals("signed-report-token", response.reportToken());
        ArgumentCaptor<PlaybackSession> sessionCaptor = ArgumentCaptor.forClass(PlaybackSession.class);
        verify(sessionRepository).save(sessionCaptor.capture());
        assertFalse(sessionCaptor.getValue().isStarted());
        assertEquals("VLC", sessionCaptor.getValue().getPlayer());
    }

    @Test
    void vlcStartReportCountsOnePlaybackAndPersistsPosition() {
        User user = user();
        Path mediaFile = root.resolve("movie.mp4");
        PlaybackSession session = session("VLC", mediaFile, user, 0, false);
        when(reportTokenService.parse("signed-report-token"))
                .thenReturn(new PlaybackReportTokenService.ReportToken("test", session.getId()));
        when(sessionRepository.findById(session.getId())).thenReturn(Optional.of(session));

        PlaybackService service = new PlaybackService(sessionRepository, pathAccessValidator, reportTokenService);
        service.reportVlc("signed-report-token", "started", 121);

        assertTrue(session.isStarted());
        assertEquals(121, session.getPositionSeconds());
    }

    private static User user() {
        User user = new User();
        user.setUsername("test");
        return user;
    }

    private static PlaybackSession session(String player, Path path, User user, long position, boolean started) {
        PlaybackSession session = new PlaybackSession();
        session.setId("session-" + player);
        session.setUser(user);
        session.setPath(path.toString());
        session.setPlayer(player);
        session.setPositionSeconds(position);
        session.setStarted(started);
        return session;
    }

    private static String normalize(Path path) {
        return path.toString().replace('\\', '/');
    }
}
