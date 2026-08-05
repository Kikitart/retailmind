package com.retailmind.server.service;

import com.retailmind.server.common.enums.DemandForecastMethod;
import com.retailmind.server.domain.forecast.DemandForecastCalculator;
import com.retailmind.server.dto.forecast.DemandForecastCalculateRequest;
import com.retailmind.server.dto.forecast.DemandForecastResponse;
import com.retailmind.server.dto.sales.SalesTrendPointResponse;
import com.retailmind.server.entity.DemandForecast;
import com.retailmind.server.entity.Product;
import com.retailmind.server.entity.Store;
import com.retailmind.server.mapper.DemandForecastMapper;
import com.retailmind.server.mapper.ForecastEvaluationMapper;
import com.retailmind.server.mapper.ProductMapper;
import com.retailmind.server.mapper.SalesDailyMapper;
import com.retailmind.server.mapper.StoreMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DemandForecastServiceTest {

    @Mock
    private ProductMapper productMapper;
    @Mock
    private StoreMapper storeMapper;
    @Mock
    private SalesDailyMapper salesDailyMapper;
    @Mock
    private DemandForecastMapper demandForecastMapper;
    @Mock
    private ForecastEvaluationMapper forecastEvaluationMapper;

    private DemandForecastService service;

    @BeforeEach
    void setUp() {
        service = new DemandForecastService(
                productMapper,
                storeMapper,
                salesDailyMapper,
                demandForecastMapper,
                forecastEvaluationMapper,
                new DemandForecastCalculator()
        );
    }

    @Test
    void shouldPersistForecastResultIdempotently() {
        LocalDate forecastDate = LocalDate.now().plusDays(1);
        Product product = new Product();
        product.setId(1L);
        product.setProductCode("P001");
        product.setProductName("可乐500ml");
        product.setLaunchDate(forecastDate.minusDays(100));
        product.setEnabled(true);

        Store store = new Store();
        store.setId(1L);
        store.setStoreName("上海徐汇店");
        store.setEnabled(true);

        when(productMapper.selectById(1L)).thenReturn(product);
        when(storeMapper.selectById(1L)).thenReturn(store);
        when(salesDailyMapper.selectSalesTrend(
                eq(1L),
                eq(1L),
                eq(forecastDate.minusDays(14)),
                eq(forecastDate.minusDays(1))
        )).thenReturn(buildSalesPoints(forecastDate.minusDays(14), 14, 10));
        when(demandForecastMapper.selectOne(any())).thenReturn(null);
        doAnswer(invocation -> {
            DemandForecast entity = invocation.getArgument(0);
            entity.setId(99L);
            return 1;
        }).when(demandForecastMapper).insert(any(DemandForecast.class));

        DemandForecastResponse response = service.calculateAndSave(
                new DemandForecastCalculateRequest(
                        1L,
                        1L,
                        forecastDate,
                        7,
                        DemandForecastMethod.MOVING_AVERAGE.name()
                )
        );

        assertEquals(99L, response.id());
        assertEquals(70, response.forecastQuantity());
        assertTrue(response.persisted());
        verify(demandForecastMapper).insert(any(DemandForecast.class));
    }

    private List<SalesTrendPointResponse> buildSalesPoints(
            LocalDate startDate,
            int days,
            int quantity
    ) {
        List<SalesTrendPointResponse> points = new ArrayList<>();
        for (int index = 0; index < days; index++) {
            SalesTrendPointResponse point = new SalesTrendPointResponse();
            point.setSaleDate(startDate.plusDays(index));
            point.setSaleQuantity(quantity);
            point.setSaleAmount(BigDecimal.valueOf(quantity * 3L));
            points.add(point);
        }
        return points;
    }
}
