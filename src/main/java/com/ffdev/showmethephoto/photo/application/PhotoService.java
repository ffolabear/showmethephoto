package com.ffdev.showmethephoto.photo.application;

import com.ffdev.showmethephoto.photo.api.PhotoPageResponse;
import com.ffdev.showmethephoto.photo.api.PhotoResponse;
import com.ffdev.showmethephoto.photo.domain.Photo;
import com.ffdev.showmethephoto.photo.repository.PhotoRepository;
import com.ffdev.showmethephoto.user.domain.User;
import com.ffdev.showmethephoto.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.UUID;

@Service
public class PhotoService {

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png"
    );

    private final PhotoRepository photoRepository;
    private final UserRepository userRepository;
    private final Path photoDirectory;

    public PhotoService(PhotoRepository photoRepository, UserRepository userRepository, @Value("${app.storage.photo-dir}") String photoDirectory) {
        this.photoRepository = photoRepository;
        this.userRepository = userRepository;
        this.photoDirectory = Paths.get(photoDirectory).toAbsolutePath().normalize();
    }

    @Transactional(readOnly = true)
    public PhotoPageResponse findAll(UUID userId, int page, int size) {

        // 1. 페이지 번호와 크기 검증
        if (page < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "페이지 번호는 0 이상이어야 합니다"
            );
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "페이지 크기는 1 이상 100 이하여야 합니다."
            );
        }

        // 2. PageRequest 생성
        Pageable pageable = PageRequest.of(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")
        );

        // 3. Repository를 통해 사진 조회
        Page<Photo> photoPage = photoRepository.findAllByUserId(userId, pageable);

        // 4. Photo Entity를 PhotoResponse로 변환
        Page<PhotoResponse> responsePage = photoPage.map(PhotoResponse::from);

        // 5. PhotoPageResponse 반환
        return PhotoPageResponse.from(responsePage);
    }

    @Transactional(readOnly = true)
    public PhotoResponse findById(UUID userId, UUID photoId) {

        Photo photo = photoRepository
                .findByIdAndUserId(photoId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "사진을 찾을 수 없습니다."
                ));

        return PhotoResponse.from(photo);
    }

    public PhotoResponse upload(UUID userId, MultipartFile file) throws IOException {
        userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "사용자를 찾을 수 없습니다."
                ));
        validateImage(file);
        String contentType = file.getContentType();
        String storageKey = UUID.randomUUID() + EXTENSIONS.get(contentType);
        Path target = photoDirectory.resolve(storageKey).normalize();

        if (!target.startsWith(photoDirectory)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "잘못된 파일 경로입니다."
            );
        }

        try {
            Files.createDirectories(photoDirectory);
            Files.copy(file.getInputStream(), target);

            Photo photo = Photo.create(
                    userId,
                    file.getOriginalFilename() == null
                            ? "unamed"
                            : file.getOriginalFilename(),
                    storageKey,
                    contentType,
                    file.getSize()
            );
            Photo savedPhoto = photoRepository.saveAndFlush(photo);
            return PhotoResponse.from(savedPhoto);
        } catch (IOException e) {
            deleteFileIfExists(target);
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "파일 저장에 실패했습니다.",
                    e
            );
        } catch (RuntimeException e) {
            deleteFileIfExists(target);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public Resource getPhotoFile(UUID userId, UUID photoId) {

        // 1. 사진 조회 및 소유권 검증
        Photo photo = photoRepository
                .findByIdAndUserId(photoId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "사진을 찾을 수 없습니다."
                ));

        // 2. storageKey를 이용하여 파일 경로 생성
        Path target = photoDirectory.resolve(photo.getStorageKey()).normalize();

        // 3. 파일 경로의 안전성 검증
        if (!target.startsWith(photoDirectory)) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "잘못된 파일 경로입니다."
            );
        }

        // 4. Resource 객체 생성
        try {
            Resource resource = new UrlResource(target.toUri());

            // 5. 파일 존재 여부 및 읽기 가능 여부 검증
            if (!Files.isRegularFile(target)
                    || !resource.exists()
                    || !resource.isReadable()
            ) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "사진 파일을 찾을 수 없습니다"
                );
            }
            // 6. Resource 반환
            return resource;
        } catch (MalformedURLException e) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "파일 경로 처리에 실패했습니다."
            );
        }
    }


    private void deleteFileIfExists(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }

    private void validateImage(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "업로드할 파일을 선택하세요."
            );
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "파일 크기는 50MB 이하여야 합니다."
            );
        }

        String contentType = file.getContentType();

        if (!EXTENSIONS.containsKey(contentType)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "JPEG 또는 PNG 파일만 업로드할 수 있습니다."
            );
        }

        try (InputStream inputStream = file.getInputStream()) {
            if (ImageIO.read(inputStream) == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "올바른 이미지 파일이 아닙니다."
                );
            }
        } catch (IOException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "이미지 파일을 읽을 수 없습니다."
            );
        }
    }
}
