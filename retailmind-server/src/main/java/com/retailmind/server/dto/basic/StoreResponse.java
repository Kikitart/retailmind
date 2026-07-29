package com.retailmind.server.dto.basic;

import com.retailmind.server.entity.Store;

public record StoreResponse(
        Long id,
        String storeCode,
        String storeName,
        String city,
        String address
) {
    public static StoreResponse from(Store store) {
        return new StoreResponse(
                store.getId(),
                store.getStoreCode(),
                store.getStoreName(),
                store.getCity(),
                store.getAddress()
        );
    }
}
