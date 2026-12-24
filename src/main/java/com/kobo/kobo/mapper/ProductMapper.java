package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.ProductDTO;
import com.kobo.kobo.dto.ProductImageDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface ProductMapper {
    // 상품 등록
    void insertProduct(ProductDTO product);

    // 마켓 상품 목록 조회 (카테고리 필터링 포함)
    List<ProductDTO> findOnSaleProducts(@Param("category") String category);

    // 검색 + 정렬 + 페이지 나누기 목록
    //   patterns : '%단어%' 형태로 미리 만들고 특수문자를 이스케이프한 검색어들 (단어끼리 AND)
    //   sort     : latest | priceAsc | priceDesc  (XML 에서 고정된 ORDER BY 로만 연결)
    List<ProductDTO> searchOnSaleProducts(@Param("category") String category,
                                          @Param("patterns") List<String> patterns,
                                          @Param("sort") String sort,
                                          @Param("limit") int limit,
                                          @Param("offset") int offset);

    // 위 검색 조건에 맞는 전체 개수 (페이지 수 계산용)
    int countOnSaleProducts(@Param("category") String category,
                            @Param("patterns") List<String> patterns);

    // 상품 상세 조회
    ProductDTO findById(Long productId);

    // 크리에이터 본인 등록 상품 목록 조회
    List<ProductDTO> findBySellerId(Long sellerId);

    // 상품 상태 변경 (ON_SALE / HIDDEN)
    // 작품 삭제(DELETED 로 표시). 바뀐 행 수(1=삭제됨, 0=대상 아님)
    int softDeleteProduct(@Param("productId") Long productId, @Param("sellerId") Long sellerId);

    void updateStatus(@Param("productId") Long productId, @Param("sellerId") Long sellerId, @Param("status") String status);

    // 작품 수정 (seller_id 가 맞는 작품만 바뀜. 바뀐 행 수를 돌려줌: 0이면 내 작품이 아님)
    int updateProduct(ProductDTO product);

    // 미리보기 이미지
    List<ProductImageDTO> findPreviews(@Param("productId") Long productId);
    void insertPreview(@Param("productId") Long productId, @Param("imageUrl") String imageUrl, @Param("sortOrder") int sortOrder);
    int countPreviews(@Param("productId") Long productId);
    List<ProductImageDTO> findPreviewsByIds(@Param("productId") Long productId, @Param("imageIds") List<Long> imageIds);
    void deletePreviewsByIds(@Param("productId") Long productId, @Param("imageIds") List<Long> imageIds);

    // 새 작품이 올라오면 팔로워에게 알림을 한 번에 만듦
    void insertNewProductNotifications(@Param("productId") Long productId, @Param("sellerId") Long sellerId);

    // 크리에이터 공개 프로필: 판매 중인 작품 목록
    List<ProductDTO> findOnSaleBySellerId(@Param("sellerId") Long sellerId);
}
