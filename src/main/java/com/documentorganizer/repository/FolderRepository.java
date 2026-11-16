package com.documentorganizer.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.documentorganizer.entity.Folder;

@Repository
public interface FolderRepository extends JpaRepository<Folder, Long> {
}
