package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/test")
public class RoleTestController {

    @GetMapping("/operator")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<String> operatorOnly() {
        return ApiResponse.success("OPERATOR access granted");
    }

    @GetMapping("/purchaser")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<String> purchaserOnly() {
        return ApiResponse.success("PURCHASER access granted");
    }
}
