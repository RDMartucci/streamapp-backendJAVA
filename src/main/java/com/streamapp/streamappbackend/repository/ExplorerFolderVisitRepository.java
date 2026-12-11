package com.streamapp.streamappbackend.repository;

import com.streamapp.streamappbackend.entity.ExplorerFolderVisit;
import com.streamapp.streamappbackend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExplorerFolderVisitRepository extends JpaRepository<ExplorerFolderVisit, Long> {

    Optional<ExplorerFolderVisit> findByUserAndFolderPath(User user, String folderPath);

    long countByUserAndRootPath(User user, String rootPath);
}
