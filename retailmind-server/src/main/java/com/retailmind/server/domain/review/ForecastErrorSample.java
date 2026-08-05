package com.retailmind.server.domain.review;

import java.math.BigDecimal;

public record ForecastErrorSample(
        int absoluteError,
        BigDecimal percentageError
) {
    public ForecastErrorSample {
        if (absoluteError < 0) {
            throw new IllegalArgumentException("absoluteError不能小于0");
        }
    }
}
