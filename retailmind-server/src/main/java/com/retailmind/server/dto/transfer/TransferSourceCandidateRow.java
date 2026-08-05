package com.retailmind.server.dto.transfer;

import lombok.Data;

@Data
public class TransferSourceCandidateRow {
    private Long storeId;
    private String storeName;
    private String city;
    private Integer currentQuantity;
    private Integer inTransitQuantity;
    private Integer reservedQuantity;
}
