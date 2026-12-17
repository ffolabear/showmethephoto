package com.ffdev.showmethephoto.photo.api;


import com.ffdev.showmethephoto.photo.application.PhotoService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/photos")
@RequiredArgsConstructor
public class PhotoController {

    private final PhotoService photoService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    // TODO 1. HTTP 201 상태 코드 지정
    public PhotoResponse upload(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam("file") MultipartFile file
    ) throws IOException {

        UUID userId = UUID.fromString(jwt.getSubject());
        // TODO 2. Service 호출 결과를 바로 반환
        return photoService.upload(userId, file);
    }

    @GetMapping
    public PhotoPageResponse findAll(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return photoService.findAll(userId, page, size);
    }

    @GetMapping("/{id}")
    public PhotoResponse findById(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") UUID id
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return photoService.findById(userId, id);
    }

}