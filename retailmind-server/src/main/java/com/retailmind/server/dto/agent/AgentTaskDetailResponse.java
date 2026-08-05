package com.retailmind.server.dto.agent;

import java.util.List;

public record AgentTaskDetailResponse(
        AgentTaskListItemResponse task,
        String contextJson,
        String resultJson,
        List<AgentStepResponse> steps,
        List<AgentToolCallResponse> toolCalls,
        List<AgentWriteConfirmationResponse> confirmations
) {
}
