package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.dto.product.ProductListItemResponse;
import com.retailmind.server.dto.product.ProductQuery;
import com.retailmind.server.dto.sales.SalesTrendPointResponse;
import com.retailmind.server.dto.sales.SalesTrendResponse;
import com.retailmind.server.entity.Product;
import com.retailmind.server.entity.Store;
import com.retailmind.server.mapper.ProductMapper;
import com.retailmind.server.mapper.SalesDailyMapper;
import com.retailmind.server.mapper.StoreMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductMapper productMapper;
    private final StoreMapper storeMapper;
    private final SalesDailyMapper salesDailyMapper;

    public PageResponse<ProductListItemResponse> queryProducts(ProductQuery query) {
        String keyword = normalizeKeyword(query.getKeyword());

        Page<ProductListItemResponse> page = new Page<>(query.getPage(), query.getSize());
        IPage<ProductListItemResponse> result = productMapper.selectProductPage(
                page,
                query.getCategoryId(),
                keyword,
                query.getEnabled()
        );

        return PageResponse.of(
                result.getRecords(),
                result.getCurrent(),
                result.getSize(),
                result.getTotal()
        );
    }

    public SalesTrendResponse getSalesTrend(Long productId, Long storeId, int days) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "商品不存在");
        }

        Store store = storeMapper.selectById(storeId);
        if (store == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "门店不存在");
        }

        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(days - 1L);

        List<SalesTrendPointResponse> points = salesDailyMapper.selectSalesTrend(
                storeId,
                productId,
                startDate,
                endDate
        );

        int totalQuantity = points.stream()
                .map(SalesTrendPointResponse::getSaleQuantity)
                .filter(quantity -> quantity != null)
                .mapToInt(Integer::intValue)
                .sum();

        BigDecimal totalAmount = points.stream()
                .map(SalesTrendPointResponse::getSaleAmount)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal averageDailySales = BigDecimal.valueOf(totalQuantity)
                .divide(BigDecimal.valueOf(days), 2, RoundingMode.HALF_UP);

        return new SalesTrendResponse(
                storeId,
                store.getStoreName(),
                productId,
                product.getProductName(),
                days,
                startDate,
                endDate,
                totalQuantity,
                totalAmount,
                averageDailySales,
                points
        );
    }

    private String normalizeKeyword(String keyword) {
        return StringUtils.hasText(keyword) ? keyword.trim() : null;
    }
}
