package com.ffdev.showmethephoto.photo.repository;

import com.ffdev.showmethephoto.photo.domain.Photo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PhotoRepository extends JpaRepository<Photo, UUID> {

    Page<Photo> findAllByUserId(UUID userId, Pageable pageable);

}