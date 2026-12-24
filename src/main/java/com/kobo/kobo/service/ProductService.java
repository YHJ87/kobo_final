package com.kobo.kobo.service;

import com.kobo.kobo.dto.ProductDTO;
import com.kobo.kobo.dto.ProductImageDTO;
import com.kobo.kobo.dto.ProductPageDTO;
import com.kobo.kobo.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductMapper productMapper;
    private final ImageStorage imageStorage;   // 이미지 저장·검사

    @Value("${file.upload-dir}")
    private String uploadDir;

    // ---------------------------------------------------------------------
    // 작품 등록: 한/일 제목 · 이용 범위 · 미리보기 여러 장 · 안전한 이미지 저장 · 팔로워 알림
    //   오류는 IllegalArgumentException 의 메시지에 '화면 문구 키'(pe.err.*)를 담아 던짐 → 한/일 화면에서 각각 번역됨
    // ---------------------------------------------------------------------
    public static final int MAX_PREVIEWS = 5;   // 미리보기 최대 장수

    @Transactional
    public void registerProduct(ProductDTO dto, MultipartFile thumbnailFile, MultipartFile assetFile,
                                List<MultipartFile> previewFiles) {
        normalizeTitles(dto);
        if (thumbnailFile == null || thumbnailFile.isEmpty()) {
            throw new IllegalArgumentException("pe.err.thumbRequired");
        }
        if (assetFile == null || assetFile.isEmpty()) {
            throw new IllegalArgumentException("pe.err.assetRequired");
        }
        List<MultipartFile> previews = nonEmpty(previewFiles);
        if (previews.size() > MAX_PREVIEWS) {
            throw new IllegalArgumentException("pe.err.previewMax");
        }

        // 저장 중 하나라도 실패하면, 이미 저장한 파일은 지워서 찌꺼기가 남지 않게 함
        List<String> savedThumbs = new ArrayList<>();
        List<String> savedPreviews = new ArrayList<>();
        String savedAsset = null;
        try {
            // 1) 대표 이미지 (이미지 형식 검사 포함)
            String thumb = imageStorage.save(thumbnailFile, "thumbnails");
            savedThumbs.add(thumb);
            dto.setThumbnailUrl("/uploads/thumbnails/" + thumb);

            // 2) 판매할 원본 파일 (공개되지 않는 폴더)
            savedAsset = saveFile(assetFile, "files");
            dto.setFilePath(uploadDir + "files/" + savedAsset);

            // 3) 미리보기들
            for (MultipartFile pf : previews) {
                savedPreviews.add(imageStorage.save(pf, "previews"));
            }

            // 4) DB 저장
            productMapper.insertProduct(dto);
            for (int i = 0; i < savedPreviews.size(); i++) {
                productMapper.insertPreview(dto.getProductId(), "/uploads/previews/" + savedPreviews.get(i), i);
            }

            // 5) 이 크리에이터를 팔로우한 회원들에게 '신작' 알림
            productMapper.insertNewProductNotifications(dto.getProductId(), dto.getSellerId());
        } catch (IOException | RuntimeException e) {
            savedThumbs.forEach(n -> imageStorage.deleteByUrl("/uploads/thumbnails/" + n, "thumbnails"));
            savedPreviews.forEach(n -> imageStorage.deleteByUrl("/uploads/previews/" + n, "previews"));
            if (savedAsset != null) deleteAssetQuietly(uploadDir + "files/" + savedAsset);
            if (e instanceof RuntimeException re) throw re;
            throw new IllegalArgumentException("pe.err.save");
        }
    }

    /** 수정 화면에 채울 작품 (내 작품이 아니면 null). 미리보기 목록도 같이 붙임 */
    public ProductDTO getMyProductForEdit(Long productId, Long sellerId) {
        ProductDTO p = productMapper.findById(productId);
        if (p == null || !p.getSellerId().equals(sellerId)) {
            return null;
        }
        p.setPreviews(productMapper.findPreviews(productId));
        return p;
    }

    /**
     * 작품 수정 (내 작품만)
     *  - 대표 이미지·원본 파일은 새 파일을 올렸을 때만 교체 (안 올리면 그대로)
     *  - 미리보기는 체크한 것만 삭제하고, 새로 올린 것을 뒤에 붙임. 총 {MAX_PREVIEWS}장까지
     *  - 교체되어 쓸모없어진 예전 파일은 DB 저장이 끝난 뒤에 지움
     *  - 원본 파일을 교체하면, 이미 구매한 사람도 새 파일을 내려받아요(다운로드는 항상 현재 파일 기준)
     */
    @Transactional
    public void updateProduct(Long productId, Long sellerId, ProductDTO dto,
                              MultipartFile thumbnailFile, MultipartFile assetFile,
                              List<MultipartFile> previewFiles, List<Long> removePreviewIds) {
        ProductDTO current = productMapper.findById(productId);
        if (current == null || !current.getSellerId().equals(sellerId) || "DELETED".equals(current.getStatus())) {
            throw new IllegalArgumentException("pe.err.notFound");
        }
        normalizeTitles(dto);

        List<MultipartFile> newPreviews = nonEmpty(previewFiles);
        List<Long> removeIds = removePreviewIds == null ? List.of() : removePreviewIds;
        List<ProductImageDTO> toRemove = removeIds.isEmpty() ? List.of()
                : productMapper.findPreviewsByIds(productId, removeIds);   // 이 작품의 이미지만 걸러짐
        int remaining = productMapper.countPreviews(productId) - toRemove.size();
        if (remaining + newPreviews.size() > MAX_PREVIEWS) {
            throw new IllegalArgumentException("pe.err.previewMax");
        }

        List<String> savedThumbs = new ArrayList<>();
        List<String> savedPreviews = new ArrayList<>();
        String savedAsset = null;
        try {
            dto.setThumbnailUrl(null);   // null 이면 쿼리가 기존 값을 그대로 둠
            dto.setFilePath(null);
            if (thumbnailFile != null && !thumbnailFile.isEmpty()) {
                String thumb = imageStorage.save(thumbnailFile, "thumbnails");
                savedThumbs.add(thumb);
                dto.setThumbnailUrl("/uploads/thumbnails/" + thumb);
            }
            if (assetFile != null && !assetFile.isEmpty()) {
                savedAsset = saveFile(assetFile, "files");
                dto.setFilePath(uploadDir + "files/" + savedAsset);
            }
            for (MultipartFile pf : newPreviews) {
                savedPreviews.add(imageStorage.save(pf, "previews"));
            }

            dto.setProductId(productId);
            dto.setSellerId(sellerId);
            if (productMapper.updateProduct(dto) == 0) {
                throw new IllegalArgumentException("pe.err.notFound");
            }
            if (!toRemove.isEmpty()) {
                productMapper.deletePreviewsByIds(productId, toRemove.stream().map(ProductImageDTO::getImageId).toList());
            }
            for (int i = 0; i < savedPreviews.size(); i++) {
                productMapper.insertPreview(productId, "/uploads/previews/" + savedPreviews.get(i), remaining + i);
            }
        } catch (IOException | RuntimeException e) {
            // 실패하면 이번에 새로 저장한 파일만 지움 (예전 파일은 그대로 두어야 함)
            savedThumbs.forEach(n -> imageStorage.deleteByUrl("/uploads/thumbnails/" + n, "thumbnails"));
            savedPreviews.forEach(n -> imageStorage.deleteByUrl("/uploads/previews/" + n, "previews"));
            if (savedAsset != null) deleteAssetQuietly(uploadDir + "files/" + savedAsset);
            if (e instanceof RuntimeException re) throw re;
            throw new IllegalArgumentException("pe.err.save");
        }

        // DB 반영이 끝난 뒤에야 예전 파일을 지움
        if (!savedThumbs.isEmpty()) imageStorage.deleteByUrl(current.getThumbnailUrl(), "thumbnails");
        if (savedAsset != null) deleteAssetQuietly(current.getFilePath());
        toRemove.forEach(r -> imageStorage.deleteByUrl(r.getImageUrl(), "previews"));
    }

    /** 제목 정리: 앞뒤 공백 제거, 한/일 중 하나만 적어도 통과(없는 쪽은 다른 쪽으로 대체해서 title 은 항상 채움) */
    private void normalizeTitles(ProductDTO dto) {
        String ko = dto.getTitle() == null ? "" : dto.getTitle().trim();
        String ja = dto.getTitleJa() == null ? "" : dto.getTitleJa().trim();
        if (ko.isEmpty() && ja.isEmpty()) {
            throw new IllegalArgumentException("pe.err.titleRequired");
        }
        dto.setTitle(ko.isEmpty() ? ja : ko);
        dto.setTitleJa(ja.isEmpty() ? null : ja);
    }

    private List<MultipartFile> nonEmpty(List<MultipartFile> files) {
        List<MultipartFile> result = new ArrayList<>();
        if (files != null) {
            for (MultipartFile f : files) {
                if (f != null && !f.isEmpty()) result.add(f);
            }
        }
        return result;
    }

    /** 원본 파일 삭제. 업로드 폴더(files) 밖의 경로는 건드리지 않음 */
    private void deleteAssetQuietly(String path) {
        if (path == null) return;
        try {
            Path target = Paths.get(path).toAbsolutePath().normalize();
            Path root = Paths.get(uploadDir).resolve("files").toAbsolutePath().normalize();
            if (target.startsWith(root)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException | RuntimeException ignored) {
            // 삭제 실패는 사용자 흐름을 막지 않음
        }
    }

    private String saveFile(MultipartFile file, String subDir) throws IOException {
        File dir = new File(uploadDir + subDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        String originalFilename = file.getOriginalFilename();
        String ext = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            ext = originalFilename.substring(originalFilename.lastIndexOf("."));
            // 확장자에는 영문·숫자만 허용 (파일명에 섞인 경로 문자 등으로 다른 위치에 저장되는 것을 막음)
            if (!ext.matches("\\.[A-Za-z0-9]{1,10}")) {
                ext = "";
            }
        }

        String savedName = UUID.randomUUID() + ext;
        file.transferTo(new File(dir, savedName));
        return savedName;
    }

    // ---------------------------------------------------------------------
    // 마켓 목록: 검색 + 카테고리 + 정렬 + 페이지 나누기
    //   화면에서 넘어온 값은 전부 여기서 한 번 정리해요(허용된 값만 통과, 길이 제한)
    // ---------------------------------------------------------------------
    private static final int PAGE_SIZE = 12;                 // 한 페이지 작품 수 (4열×3줄)
    private static final int MAX_KEYWORD_LENGTH = 50;        // 검색어 최대 길이
    private static final int MAX_TERMS = 5;                  // 검색어 단어 최대 개수 (너무 많으면 쿼리가 무거워짐)
    private static final Set<String> CATEGORIES = Set.of("CHARACTER", "BACKGROUND", "COSTUME", "OTHER");   // 캐릭터/배경/의상/기타
    private static final Set<String> SORTS = Set.of("latest", "popular", "priceAsc", "priceDesc");   // popular(인기순) 추가

    public ProductPageDTO searchMarketProducts(String category, String keyword, String sort, String pageParam) {
        String safeCategory = CATEGORIES.contains(category) ? category : "ALL";
        String safeSort = SORTS.contains(sort) ? sort : "latest";

        // 앞뒤 공백 제거 + 연속 공백 하나로 + 길이 제한
        String safeKeyword = keyword == null ? "" : keyword.trim().replaceAll("\\s+", " ");
        if (safeKeyword.length() > MAX_KEYWORD_LENGTH) {
            safeKeyword = safeKeyword.substring(0, MAX_KEYWORD_LENGTH).trim();
        }
        List<String> patterns = toLikePatterns(safeKeyword);

        int total = productMapper.countOnSaleProducts(safeCategory, patterns);
        int totalPages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        // 없는 페이지(예: 주소에 page=999)는 마지막 페이지로 맞춤
        int page = Math.min(Math.max(parsePage(pageParam), 1), totalPages);

        ProductPageDTO result = new ProductPageDTO();
        result.setItems(total == 0 ? List.of()
                : productMapper.searchOnSaleProducts(safeCategory, patterns, safeSort, PAGE_SIZE, (page - 1) * PAGE_SIZE));
        result.setTotalCount(total);
        result.setPage(page);
        result.setSize(PAGE_SIZE);
        result.setTotalPages(totalPages);
        result.setCategory(safeCategory);
        result.setKeyword(safeKeyword);
        result.setSort(safeSort);
        return result;
    }

    /** "손글씨 폰트" → ["%손글씨%", "%폰트%"]. 단어 속 ! % _ 는 앞에 ! 를 붙여서 글자 그대로 찾게 함 */
    private List<String> toLikePatterns(String keyword) {
        List<String> patterns = new ArrayList<>();
        if (keyword.isEmpty()) {
            return patterns;
        }
        for (String term : keyword.split(" ")) {
            if (patterns.size() >= MAX_TERMS) break;
            String escaped = term.replace("!", "!!").replace("%", "!%").replace("_", "!_");
            patterns.add("%" + escaped + "%");
        }
        return patterns;
    }

    private int parsePage(String pageParam) {
        try {
            return Integer.parseInt(pageParam == null ? "1" : pageParam.trim());
        } catch (NumberFormatException e) {
            return 1;   // page=abc 같은 값은 1페이지로
        }
    }

    public List<ProductDTO> getMarketProducts(String category) {
        return productMapper.findOnSaleProducts(category);
    }

    public ProductDTO getProductDetail(Long productId) {
        ProductDTO product = productMapper.findById(productId);
        if (product != null) {
            product.setPreviews(productMapper.findPreviews(productId));   // 미리보기 갤러리
        }
        return product;
    }

    // 크리에이터 본인 목록: 작품별 판매 수(salesCount)는 쿼리에서 내려오고, 인기 배지도 같이 붙임
    public List<ProductDTO> getMyProducts(Long sellerId) {
        List<ProductDTO> mine = productMapper.findBySellerId(sellerId);
        return mine;
    }

    /** 작품 삭제(숨김 처리). 지워지지 않고 DELETED 가 되어 마켓·내 목록에서만 사라짐. 구매자는 계속 받을 수 있음 */
    @Transactional
    public boolean deleteProduct(Long productId, Long sellerId) {
        return productMapper.softDeleteProduct(productId, sellerId) == 1;
    }

    public void toggleStatus(Long productId, Long sellerId, String status) {
        // 허용된 두 값 외에는 무시 (임의의 값이 DB에 들어가지 않게)
        if (!"ON_SALE".equals(status) && !"HIDDEN".equals(status)) {
            return;
        }
        productMapper.updateStatus(productId, sellerId, status);
    }
}