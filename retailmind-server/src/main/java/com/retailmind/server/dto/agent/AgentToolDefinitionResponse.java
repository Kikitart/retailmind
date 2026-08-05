package com.retailmind.server.dto.agent;

import java.util.List;

public record AgentToolDefinitionResponse(
        String name,
        String category,
        String description,
        boolean humanConfirmationRequired,
        List<String> allowedRoles
) {
}
