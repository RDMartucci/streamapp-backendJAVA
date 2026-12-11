package com.streamapp.streamappbackend.controller;

import com.streamapp.streamappbackend.dto.PlaybackProgressRequest;
import com.streamapp.streamappbackend.dto.PlaybackReportRequest;
import com.streamapp.streamappbackend.dto.PlaybackStartRequest;
import com.streamapp.streamappbackend.dto.PlaybackStartResponse;
import com.streamapp.streamappbackend.dto.PlaybackStatsDto;
import com.streamapp.streamappbackend.entity.User;
import com.streamapp.streamappbackend.exception.NotFoundException;
import com.streamapp.streamappbackend.repository.UserRepository;
import com.streamapp.streamappbackend.service.playback.PlaybackService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/playback")
public class PlaybackController {

    private final PlaybackService playbackService;
    private final UserRepository userRepository;

    public PlaybackController(PlaybackService playbackService, UserRepository userRepository) {
        this.playbackService = playbackService;
        this.userRepository = userRepository;
    }

    @GetMapping("/stats")
    public List<PlaybackStatsDto> stats(Authentication authentication) {
        return playbackService.stats(currentUser(authentication));
    }

    @PostMapping("/browser/start")
    public PlaybackStartResponse startBrowser(Authentication authentication,
                                              @Valid @RequestBody PlaybackStartRequest request) {
        return playbackService.startBrowser(currentUser(authentication), request.path(), request.resume());
    }

    @PostMapping("/vlc/prepare")
    public PlaybackStartResponse prepareVlc(Authentication authentication,
                                            @Valid @RequestBody PlaybackStartRequest request) {
        return playbackService.prepareVlc(currentUser(authentication), request.path(), request.resume());
    }

    @PostMapping("/browser/progress")
    public void browserProgress(Authentication authentication,
                                @Valid @RequestBody PlaybackProgressRequest request) {
        playbackService.saveBrowserProgress(currentUser(authentication), request.sessionId(), request.positionSeconds());
    }

    @PostMapping("/report")
    public void report(@Valid @RequestBody PlaybackReportRequest request) {
        playbackService.reportVlc(request.reportToken(), request.event(), request.positionSeconds());
    }

    private User currentUser(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new NotFoundException("Usuario no encontrado"));
    }
}
