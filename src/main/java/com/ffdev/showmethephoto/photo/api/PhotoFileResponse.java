package com.ffdev.showmethephoto.photo.api;

import org.springframework.core.io.Resource;

public record PhotoFileResponse(
        Resource resource,
        String contentType,
        String originalFilename
) {
}