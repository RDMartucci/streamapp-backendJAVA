package com.streamapp.streamappbackend.repository;

import com.streamapp.streamappbackend.entity.RootFolderScan;
import com.streamapp.streamappbackend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RootFolderScanRepository extends JpaRepository<RootFolderScan, Long> {

    Optional<RootFolderScan> findByUserAndRootPath(User user, String rootPath);

    List<RootFolderScan> findAllByUser(User user);
}
