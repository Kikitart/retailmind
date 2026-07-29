package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.retailmind.server.dto.basic.ProductCategoryResponse;
import com.retailmind.server.dto.basic.StoreResponse;
import com.retailmind.server.entity.ProductCategory;
import com.retailmind.server.entity.Store;
import com.retailmind.server.mapper.ProductCategoryMapper;
import com.retailmind.server.mapper.StoreMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BasicDataService {

    private final StoreMapper storeMapper;
    private final ProductCategoryMapper productCategoryMapper;

    public List<StoreResponse> listEnabledStores() {
        return storeMapper.selectList(
                        new LambdaQueryWrapper<Store>()
                                .eq(Store::getEnabled, true)
                                .orderByAsc(Store::getId)
                )
                .stream()
                .map(StoreResponse::from)
                .toList();
    }

    public List<ProductCategoryResponse> listEnabledCategories() {
        return productCategoryMapper.selectList(
                        new LambdaQueryWrapper<ProductCategory>()
                                .eq(ProductCategory::getEnabled, true)
                                .orderByAsc(ProductCategory::getSortOrder)
                                .orderByAsc(ProductCategory::getId)
                )
                .stream()
                .map(ProductCategoryResponse::from)
                .toList();
    }
}
