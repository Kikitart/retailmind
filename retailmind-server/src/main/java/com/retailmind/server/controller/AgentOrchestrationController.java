package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.dto.agent.AgentTaskDetailResponse;
import com.retailmind.server.dto.agent.AppendAgentOrchestrationStepRequest;
import com.retailmind.server.dto.agent.CompleteAgentTaskRequest;
import com.retailmind.server.dto.agent.FailAgentTaskRequest;
import com.retailmind.server.security.LoginUser;
import com.retailmind.server.service.AgentOrchestrationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agent-tasks/{taskId}")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class AgentOrchestrationController {

    private final AgentOrchestrationService service;

    @PostMapping("/orchestration-steps")
    public ApiResponse<AgentTaskDetailResponse> appendStep(
            @PathVariable Long taskId,
            @Valid @RequestBody AppendAgentOrchestrationStepRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(service.appendStep(taskId, request, loginUser));
    }

    @PostMapping("/complete")
    public ApiResponse<AgentTaskDetailResponse> complete(
            @PathVariable Long taskId,
            @Valid @RequestBody CompleteAgentTaskRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(service.complete(taskId, request, loginUser));
    }

    @PostMapping("/fail")
    public ApiResponse<AgentTaskDetailResponse> fail(
            @PathVariable Long taskId,
            @Valid @RequestBody FailAgentTaskRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(service.fail(taskId, request, loginUser));
    }
}
