package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.dto.transfer.TransferSuggestionResponse;
import com.retailmind.server.service.TransferSuggestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transfer-suggestions")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class TransferSuggestionController {

    private final TransferSuggestionService transferSuggestionService;

    @GetMapping
    public ApiResponse<TransferSuggestionResponse> suggest(
            @RequestParam Long targetStoreId,
            @RequestParam Long productId,
            @RequestParam Integer requestedQuantity,
            @RequestParam(required = false) Integer horizonDays,
            @RequestParam(required = false) String forecastMethod
    ) {
        return ApiResponse.success(transferSuggestionService.suggest(
                targetStoreId,
                productId,
                requestedQuantity,
                horizonDays,
                forecastMethod
        ));
    }
}
