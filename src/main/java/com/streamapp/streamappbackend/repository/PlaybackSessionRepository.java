package com.streamapp.streamappbackend.repository;

import com.streamapp.streamappbackend.entity.PlaybackSession;
import com.streamapp.streamappbackend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlaybackSessionRepository extends JpaRepository<PlaybackSession, String> {

    Optional<PlaybackSession> findByIdAndUser(String id, User user);

    Optional<PlaybackSession> findFirstByUserAndPathAndPlayerOrderByUpdatedAtDesc(User user, String path, String player);

    List<PlaybackSession> findAllByUser(User user);
}
