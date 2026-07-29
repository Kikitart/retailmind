package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.retailmind.server.dto.product.ProductListItemResponse;
import com.retailmind.server.entity.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProductMapper extends BaseMapper<Product> {

    IPage<ProductListItemResponse> selectProductPage(
            Page<ProductListItemResponse> page,
            @Param("categoryId") Long categoryId,
            @Param("keyword") String keyword,
            @Param("enabled") Boolean enabled
    );
}
