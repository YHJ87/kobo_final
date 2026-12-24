package com.kobo.kobo.dto;

import lombok.Data;
import java.util.List;

//관리자 회원 상세 화면에 필요한 것 한 묶음
@Data
public class AdminMemberViewDTO {
    private AdminMemberDetailDTO detail;
    private List<AdminOrderDTO> orders;
    private List<AdminProductDTO> products;
    private List<InquiryDTO> inquiries;
    private List<AdminReviewDTO> reviews;
    private List<AuditLogDTO> audit;
}
