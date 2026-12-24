package com.kobo.kobo.dto;

import lombok.Data;

@Data
public class DownloadFileDTO {
    private Long orderItemId;
    private Long buyerId;
    private String itemStatus;
    private String productTitle;
    private String filePath;
}