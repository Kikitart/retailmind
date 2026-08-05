package com.retailmind.server.dto.agent;

public record AgentDraftPreparationResponse(
        AgentWriteConfirmationResponse confirmation,
        String nextAction
) {
}
