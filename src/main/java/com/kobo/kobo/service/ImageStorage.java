package com.kobo.kobo.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/*
 공개되는 이미지(대표 이미지·미리보기)를 안전하게 저장하는 도우미

 파일 이름(.jpg 등)만 믿으면 이미지가 아닌 파일(.html 등)도 올라와서 웹에서 그대로 열릴 수 있음
 그래서 프로필 사진과 같은 방식으로 직접 확인
  - 파일 맨 앞 바이트(시그니처)로 jpg/png/gif/webp 인지 직접 확인
  - 파일명은 무작위(UUID) + 확인한 확장자
  - 크기 제한
 오류는 IllegalArgumentException 의 메시지에 '화면 문구 키'를 담아 던짐 (한/일 화면에서 각각 번역됨)
 */

@Component
public class ImageStorage {

    public static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;   // 이미지 한 장 최대 5MB

    @Value("${file.upload-dir}")
    private String uploadDir;

    // subDir(thumbnails / previews)에 저장하고 파일명을 돌려줌
    public String save(MultipartFile file, String subDir) {
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("pe.err.imageSize");
        }
        try (InputStream in = file.getInputStream()) {
            String ext = ProfileService.detectImageExtension(in.readNBytes(12));
            if (ext == null) {
                throw new IllegalArgumentException("pe.err.imageType");
            }
            Path dir = Paths.get(uploadDir).resolve(subDir);
            Files.createDirectories(dir);
            String filename = UUID.randomUUID() + "." + ext;
            try (InputStream again = file.getInputStream()) {
                Files.copy(again, dir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
            }
            return filename;
        } catch (IOException e) {
            throw new IllegalArgumentException("pe.err.save");
        }
    }

    // DB에 저장된 공개 주소(/uploads/{subDir}/파일명)에 해당하는 파일을 조용히 지움. 다른 폴더·경로 조작은 무시
    public void deleteByUrl(String url, String subDir) {
        String prefix = "/uploads/" + subDir + "/";
        if (url == null || !url.startsWith(prefix)) return;
        String name = url.substring(prefix.length());
        if (name.isEmpty() || name.contains("/") || name.contains("\\") || name.contains("..")) return;
        try {
            Files.deleteIfExists(Paths.get(uploadDir).resolve(subDir).resolve(name));
        } catch (IOException ignored) {
            // 지우지 못해도 사용자 흐름은 막지 않음
        }
    }
}
