package com.kobo.kobo.service;

import com.kobo.kobo.dto.MemberDTO;
import com.kobo.kobo.dto.ProfileUpdateDTO;
import com.kobo.kobo.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/*
 프로필(닉네임·소개글·사진·헤더 색) 저장을 맡음

 오류가 나면 IllegalArgumentException 의 메시지에 '화면 문구 키'(예: pf.err.nicknameTaken)를 담아 던짐
 컨트롤러가 그 키를 화면에 넘기면 kobo-i18n.js 가 한국어/일본어로 바꿔 보여줌
 (서버에 한국어 문장을 그대로 두면 일본어 화면에서도 한국어가 나와서)
 */

@Service
@RequiredArgsConstructor
public class ProfileService {

    private static final long MAX_IMAGE_BYTES = 2L * 1024 * 1024;   // 사진 최대 2MB
    private static final String DEFAULT_COVER = "strawberry";

    private final MemberMapper memberMapper;

    // application.properties 의 file.upload-dir (예: C:/kobo/uploads/)
    @Value("${file.upload-dir}")
    private String uploadDir;

    // 프로필을 저장하고, 저장된 최신 회원 정보를 돌려줌
    @Transactional
    public MemberDTO updateProfile(Long memberId, ProfileUpdateDTO form, MultipartFile image) {
        MemberDTO member = memberMapper.findById(memberId);
        if (member == null) {
            throw new IllegalArgumentException("pf.err.save");
        }

        // 1) 닉네임: 앞뒤 공백 제거 후, 나 말고 같은 닉네임이 있는지 확인
        String nickname = form.getNickname().trim();
        if (memberMapper.countByNicknameExceptMember(nickname, memberId) > 0) {
            throw new IllegalArgumentException("pf.err.nicknameTaken");
        }

        // 2) 소개글: 비어 있으면 null 로 저장. 줄바꿈은 \n 하나로 통일해서 글자 수를 화면과 맞춤
        String bio = form.getBio() == null ? "" : form.getBio().replace("\r\n", "\n").trim();

        // 3) 사진: 새 파일이 있으면 교체, 삭제 체크면 제거, 아니면 그대로
        String oldImage = member.getProfileImage();
        String newImage = oldImage;
        boolean hasNewFile = image != null && !image.isEmpty();
        if (hasNewFile) {
            newImage = saveImage(image);
        } else if (form.isRemoveImage()) {
            newImage = null;
        }

        member.setNickname(nickname);
        member.setBio(bio.isEmpty() ? null : bio);
        member.setProfileImage(newImage);
        member.setCoverColor(form.getCoverColor() == null ? DEFAULT_COVER : form.getCoverColor());
        memberMapper.updateProfile(member);

        // DB 저장이 끝난 뒤에 예전 사진 파일을 지움 (저장이 실패했는데 파일만 사라지는 일을 막기 위해)
        if (oldImage != null && !oldImage.equals(newImage)) {
            deleteImageQuietly(oldImage);
        }
        return member;
    }

    // 사진을 uploads/profiles/ 에 저장하고 파일명을 돌려줌
    private String saveImage(MultipartFile file) {
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("pf.err.imageSize");
        }
        try (InputStream in = file.getInputStream()) {
            // 브라우저가 알려주는 확장자·Content-Type 은 속일 수 있어서, 파일 맨 앞 바이트(시그니처)로 직접 확인
            byte[] head = in.readNBytes(12);
            String ext = detectImageExtension(head);
            if (ext == null) {
                throw new IllegalArgumentException("pf.err.imageType");
            }

            Path dir = profileDir();
            Files.createDirectories(dir);
            // 파일명은 무작위(UUID) + 확인한 확장자만 씀. 원본 파일명은 쓰지 않아서 경로 조작이 불가능
            String filename = UUID.randomUUID() + "." + ext;
            try (InputStream again = file.getInputStream()) {
                Files.copy(again, dir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
            }
            return filename;
        } catch (IOException e) {
            throw new IllegalArgumentException("pf.err.save");
        }
    }

    //파일 맨 앞 바이트로 jpg/png/gif/webp 인지 판별. 아니면 null.
    static String detectImageExtension(byte[] h) {
        if (h.length >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) return "jpg";
        if (h.length >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G') return "png";
        if (h.length >= 4 && h[0] == 'G' && h[1] == 'I' && h[2] == 'F' && h[3] == '8') return "gif";
        if (h.length >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') return "webp";
        return null;
    }

    private void deleteImageQuietly(String filename) {
        try {
            // 파일명에 경로 문자가 섞여 있으면 건드리지 않음 (DB 값이 이상해도 다른 폴더 파일을 지우지 않게)
            if (filename.contains("/") || filename.contains("\\") || filename.contains("..")) return;
            Files.deleteIfExists(profileDir().resolve(filename));
        } catch (IOException ignored) {
            // 파일 삭제 실패는 사용자 흐름을 막지 않음 (남은 파일은 나중에 정리하면 됨)
        }
    }

    private Path profileDir() {
        return Paths.get(uploadDir).resolve("profiles");
    }
}
