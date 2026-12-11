package com.streamapp.streamappbackend.service.streaming;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PlaybackReportTokenServiceTest {

    @Test
    void tokenIsBoundToUserAndSessionWithoutEmbeddingMediaPath() {
        PlaybackReportTokenService service = new PlaybackReportTokenService(
                "A sufficiently long development secret used only by this test");

        String token = service.generate("alice", "session-123");
        PlaybackReportTokenService.ReportToken report = service.parse(token);
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);

        assertEquals("alice", report.username());
        assertEquals("session-123", report.sessionId());
        assertFalse(payload.contains("\"path\""));
    }

    @Test
    void rejectsTokensNotSignedForPlaybackReports() {
        PlaybackReportTokenService service = new PlaybackReportTokenService(
                "A sufficiently long development secret used only by this test");

        assertThrows(IllegalArgumentException.class, () -> service.parse("not-a-token"));
    }
}
