package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.dto.agent.AgentTaskDetailResponse;
import com.retailmind.server.dto.agent.AgentTaskListItemResponse;
import com.retailmind.server.dto.agent.AgentTaskQuery;
import com.retailmind.server.dto.agent.CancelAgentTaskRequest;
import com.retailmind.server.dto.agent.CreateAgentTaskRequest;
import com.retailmind.server.security.LoginUser;
import com.retailmind.server.service.AgentTaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/agent-tasks")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class AgentTaskController {

    private final AgentTaskService agentTaskService;

    @PostMapping
    public ApiResponse<AgentTaskDetailResponse> createTask(
            @Valid @RequestBody CreateAgentTaskRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(agentTaskService.createTask(request, loginUser));
    }

    @GetMapping
    public ApiResponse<PageResponse<AgentTaskListItemResponse>> queryTasks(
            @Valid @ModelAttribute AgentTaskQuery query,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(agentTaskService.queryTasks(query, loginUser));
    }

    @GetMapping("/{taskId}")
    public ApiResponse<AgentTaskDetailResponse> getTaskDetail(
            @PathVariable Long taskId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(agentTaskService.getTaskDetail(taskId, loginUser));
    }

    @PostMapping("/{taskId}/cancel")
    public ApiResponse<AgentTaskDetailResponse> cancelTask(
            @PathVariable Long taskId,
            @Valid @RequestBody(required = false) CancelAgentTaskRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(agentTaskService.cancelTask(
                taskId,
                request == null ? null : request.reason(),
                loginUser
        ));
    }

    @GetMapping(value = "/{taskId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(
            @PathVariable Long taskId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return agentTaskService.subscribe(taskId, loginUser);
    }
}
