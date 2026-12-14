package com.ffdev.showmethephoto.photo.api;

import org.springframework.data.domain.Page;

import java.util.List;

public record PhotoPageResponse(
        List<PhotoResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext) {
    public static PhotoPageResponse from(Page<PhotoResponse> page) {
        return new PhotoPageResponse(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.hasNext()
        );
    }
}
