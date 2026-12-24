package com.kobo.kobo.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class ProductDTO {
    private Long productId;
    private Long sellerId;

    @NotBlank(message = "카테고리를 선택해 주세요.")
    // 카테고리는 정해진 4개만 받음. (폼을 거치지 않고 아무 값이나 보내도 여기서 막힘)
    @Pattern(regexp = "CHARACTER|BACKGROUND|COSTUME|OTHER", message = "카테고리를 선택해 주세요.")
    private String category; // CHARACTER, BACKGROUND, COSTUME, OTHER

    // 한국어 제목. 한국어·일본어 중 하나만 적어도 돼서 @NotBlank 는 안 붙임
    //   둘 다 비었는지는 ProductService 가 검사. (한국어가 비어 있으면 일본어 제목을 title 로 씀)
    @Size(max = 100, message = "작품명은 100자 이내로 입력해 주세요.")
    private String title;

    // 일본어 제목 (선택). 비어 있으면 일본어 화면에서도 title 을 보여줌
    @Size(max = 100, message = "작품명은 100자 이내로 입력해 주세요.")
    private String titleJa;

    @NotBlank(message = "상품 설명을 입력해 주세요.")
    private String description;

    @NotNull(message = "가격을 입력해 주세요.")
    @Min(value = 0, message = "가격은 0원 이상이어야 합니다.")
    private Integer price;

    private String thumbnailUrl;
    private String filePath;
    private String status; // ON_SALE, HIDDEN
    private LocalDateTime createdAt;

    // 조인 조회용 (판매자 닉네임)
    private String sellerNickname;

    // 판매 수 — '내 작품 관리'(크리에이터 본인 목록)에서만 채움
    //   마켓 목록·상세 조회는 이 값을 채우지 않아서(null) 구매자에게는 판매 수가 노출되지 않음
    private Integer salesCount;

    // 이용 범위. 개인 이용은 항상 가능, 재배포·재판매는 항상 불가라서 따로 저장하지 않음
    //   기본값 false = '불가'. 체크박스를 체크하면 true.
    private boolean licenseCommercial;   // 상업적 이용 가능
    private boolean licenseModify;       // 수정·가공 가능
    private boolean licenseCredit;       // 이용 시 크레딧(출처) 표기 필요

    // 미리보기 이미지들 (상세 화면 갤러리용). 서비스가 채워 줌
    private List<ProductImageDTO> previews;
}
