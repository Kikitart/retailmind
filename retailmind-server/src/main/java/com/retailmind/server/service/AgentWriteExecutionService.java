package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retailmind.server.common.enums.AgentConfirmationStatus;
import com.retailmind.server.common.enums.AgentErrorCode;
import com.retailmind.server.common.enums.AgentStepStatus;
import com.retailmind.server.common.enums.AgentStepType;
import com.retailmind.server.common.enums.AgentTaskStatus;
import com.retailmind.server.common.enums.AgentToolName;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.agent.AgentTaskRules;
import com.retailmind.server.dto.agent.AgentDraftPreparationResponse;
import com.retailmind.server.dto.agent.AgentTaskEventResponse;
import com.retailmind.server.dto.agent.AgentWriteConfirmationResponse;
import com.retailmind.server.dto.agent.PrepareReplenishmentDraftToolRequest;
import com.retailmind.server.dto.replenishment.CreateReplenishmentPlanRequest;
import com.retailmind.server.dto.replenishment.ReplenishmentPlanDetailResponse;
import com.retailmind.server.entity.AgentStepLog;
import com.retailmind.server.entity.AgentTask;
import com.retailmind.server.entity.AgentWriteConfirmation;
import com.retailmind.server.mapper.AgentStepLogMapper;
import com.retailmind.server.mapper.AgentTaskMapper;
import com.retailmind.server.mapper.AgentWriteConfirmationMapper;
import com.retailmind.server.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AgentWriteExecutionService {

    private final AgentTaskMapper agentTaskMapper;
    private final AgentStepLogMapper agentStepLogMapper;
    private final AgentWriteConfirmationMapper confirmationMapper;
    private final AgentTaskRules rules;
    private final ReplenishmentPlanService replenishmentPlanService;
    private final AgentTaskService agentTaskService;
    private final AgentTaskSseService sseService;
    private final ObjectMapper objectMapper;

    @Transactional
    public AgentDraftPreparationResponse prepareDraft(
            PrepareReplenishmentDraftToolRequest request,
            LoginUser loginUser
    ) {
        requireOperator(loginUser);
        AgentTask task = agentTaskMapper.selectForUpdate(request.taskId());
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Agent任务不存在");
        }
        rules.requireOwner(task.getUserId(), loginUser.getUserId(), false);

        CreateReplenishmentPlanRequest draftRequest = new CreateReplenishmentPlanRequest(
                request.storeId(),
                request.remark(),
                request.items()
        );
        String requestJson = writeJson(draftRequest);
        String idempotencyKey = request.idempotencyKey().trim();

        AgentWriteConfirmation existing = confirmationMapper.selectOne(
                new LambdaQueryWrapper<AgentWriteConfirmation>()
                        .eq(AgentWriteConfirmation::getTaskId, request.taskId())
                        .eq(AgentWriteConfirmation::getIdempotencyKey, idempotencyKey)
                        .last("LIMIT 1")
        );
        if (existing != null) {
            if (!Objects.equals(existing.getRequestJson(), requestJson)) {
                throw new BusinessException(
                        ResultCode.BUSINESS_ERROR,
                        AgentErrorCode.DUPLICATE_WRITE_REQUEST.name()
                                + "：相同幂等键对应的写参数不一致"
                );
            }
            return new AgentDraftPreparationResponse(
                    agentTaskService.toConfirmationResponse(existing),
                    nextAction(existing.getStatus())
            );
        }

        rules.requireExecutable(task.getStatus());
        LocalDateTime now = LocalDateTime.now();
        AgentWriteConfirmation confirmation = new AgentWriteConfirmation();
        confirmation.setTaskId(request.taskId());
        confirmation.setUserId(loginUser.getUserId());
        confirmation.setToolName(AgentToolName.CREATE_REPLENISHMENT_DRAFT.getCode());
        confirmation.setIdempotencyKey(idempotencyKey);
        confirmation.setRequestJson(requestJson);
        confirmation.setSummary(buildSummary(request));
        confirmation.setStatus(AgentConfirmationStatus.PENDING.name());
        confirmation.setCreatedAt(now);
        confirmation.setUpdatedAt(now);
        confirmationMapper.insert(confirmation);

        int stepNo = agentStepLogMapper.selectMaxStepNo(task.getId()) + 1;
        AgentStepLog step = new AgentStepLog();
        step.setTaskId(task.getId());
        step.setStepNo(stepNo);
        step.setNodeName("human_confirm:create_replenishment_draft");
        step.setStepType(AgentStepType.HUMAN_CONFIRMATION.name());
        step.setStatus(AgentStepStatus.WAITING.name());
        step.setRequestJson(requestJson);
        step.setResponseJson(writeJson(Map.of(
                "confirmationId", confirmation.getId(),
                "summary", confirmation.getSummary()
        )));
        step.setStartedAt(now);
        step.setCreatedAt(now);
        step.setUpdatedAt(now);
        agentStepLogMapper.insert(step);

        task.setStatus(AgentTaskStatus.WAITING_CONFIRMATION.name());
        task.setErrorCode(null);
        task.setErrorMessage(null);
        task.setUpdatedAt(now);
        agentTaskMapper.updateById(task);

        sseService.send(new AgentTaskEventResponse(
                task.getId(),
                "waiting_confirmation",
                task.getStatus(),
                step.getNodeName(),
                confirmation.getSummary(),
                Map.of("confirmationId", confirmation.getId()),
                now
        ));

        return new AgentDraftPreparationResponse(
                agentTaskService.toConfirmationResponse(confirmation),
                "调用 POST /api/agent-tools/create-replenishment-draft/confirm/"
                        + confirmation.getId() + " 完成人工确认并执行写工具"
        );
    }

    @Transactional
    public ReplenishmentPlanDetailResponse executeDraft(
            Long confirmationId,
            LoginUser loginUser
    ) {
        requireOperator(loginUser);
        AgentWriteConfirmation confirmation = confirmationMapper.selectForUpdate(confirmationId);
        if (confirmation == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "人工确认记录不存在");
        }
        if (!confirmation.getUserId().equals(loginUser.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能确认自己的Agent写操作");
        }
        if (!AgentToolName.CREATE_REPLENISHMENT_DRAFT.getCode()
                .equals(confirmation.getToolName())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该确认记录不是补货草稿写工具");
        }
        if (AgentConfirmationStatus.REJECTED.name().equals(confirmation.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该写操作已被拒绝");
        }
        if (AgentConfirmationStatus.EXECUTED.name().equals(confirmation.getStatus())) {
            return replenishmentPlanService.getPlanDetail(confirmation.getResultBusinessId());
        }

        AgentTask task = agentTaskMapper.selectForUpdate(confirmation.getTaskId());
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Agent任务不存在");
        }
        rules.requireOwner(task.getUserId(), loginUser.getUserId(), false);

        CreateReplenishmentPlanRequest request = readDraftRequest(confirmation.getRequestJson());
        ReplenishmentPlanDetailResponse result = replenishmentPlanService.createPlanFromAgent(
                task.getId(),
                request,
                loginUser
        );

        LocalDateTime now = LocalDateTime.now();
        confirmation.setStatus(AgentConfirmationStatus.EXECUTED.name());
        confirmation.setConfirmedAt(now);
        confirmation.setExecutedAt(now);
        confirmation.setResultBusinessType("REPLENISHMENT_PLAN");
        confirmation.setResultBusinessId(result.plan().getId());
        confirmation.setUpdatedAt(now);
        confirmationMapper.updateById(confirmation);

        updateHumanConfirmationStep(
                task.getId(),
                AgentStepStatus.SUCCEEDED,
                writeJson(Map.of(
                        "confirmationId", confirmation.getId(),
                        "planId", result.plan().getId(),
                        "planNo", result.plan().getPlanNo()
                )),
                null,
                now
        );
        return result;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void restoreWaitingAfterFailure(Long confirmationId, String message) {
        AgentWriteConfirmation confirmation = confirmationMapper.selectForUpdate(confirmationId);
        if (confirmation == null
                || !AgentConfirmationStatus.PENDING.name().equals(confirmation.getStatus())) {
            return;
        }
        AgentTask task = agentTaskMapper.selectForUpdate(confirmation.getTaskId());
        if (task == null || AgentTaskStatus.valueOf(task.getStatus()).isTerminal()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        task.setStatus(AgentTaskStatus.WAITING_CONFIRMATION.name());
        task.setErrorCode(AgentErrorCode.TOOL_EXECUTION_FAILED.name());
        task.setErrorMessage(truncate(message, 1000));
        task.setUpdatedAt(now);
        agentTaskMapper.updateById(task);
    }

    @Transactional
    public AgentWriteConfirmationResponse reject(
            Long confirmationId,
            String reason,
            LoginUser loginUser
    ) {
        requireOperator(loginUser);
        AgentWriteConfirmation confirmation = confirmationMapper.selectForUpdate(confirmationId);
        if (confirmation == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "人工确认记录不存在");
        }
        if (!confirmation.getUserId().equals(loginUser.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能拒绝自己的Agent写操作");
        }
        if (AgentConfirmationStatus.EXECUTED.name().equals(confirmation.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "写操作已执行，不能拒绝");
        }
        if (AgentConfirmationStatus.REJECTED.name().equals(confirmation.getStatus())) {
            return agentTaskService.toConfirmationResponse(confirmation);
        }

        AgentTask task = agentTaskMapper.selectForUpdate(confirmation.getTaskId());
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Agent任务不存在");
        }
        rules.requireOwner(task.getUserId(), loginUser.getUserId(), false);

        LocalDateTime now = LocalDateTime.now();
        String resolvedReason = StringUtils.hasText(reason)
                ? reason.trim()
                : "用户拒绝创建补货草稿";
        confirmation.setStatus(AgentConfirmationStatus.REJECTED.name());
        confirmation.setRejectedAt(now);
        confirmation.setUpdatedAt(now);
        confirmationMapper.updateById(confirmation);

        task.setStatus(AgentTaskStatus.CANCELLED.name());
        task.setErrorCode(AgentErrorCode.USER_REJECTED.name());
        task.setErrorMessage(resolvedReason);
        task.setFinishedAt(now);
        task.setUpdatedAt(now);
        agentTaskMapper.updateById(task);

        updateHumanConfirmationStep(
                task.getId(),
                AgentStepStatus.REJECTED,
                writeJson(Map.of("reason", resolvedReason)),
                AgentErrorCode.USER_REJECTED.name(),
                now
        );
        sseService.send(new AgentTaskEventResponse(
                task.getId(),
                "confirmation_rejected",
                task.getStatus(),
                "human_confirm:create_replenishment_draft",
                resolvedReason,
                Map.of("confirmationId", confirmationId),
                now
        ));
        return agentTaskService.toConfirmationResponse(confirmation);
    }

    public AgentWriteConfirmation requireConfirmation(Long confirmationId, LoginUser loginUser) {
        AgentWriteConfirmation confirmation = confirmationMapper.selectById(confirmationId);
        if (confirmation == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "人工确认记录不存在");
        }
        if (!confirmation.getUserId().equals(loginUser.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能访问自己的Agent写操作");
        }
        return confirmation;
    }

    private void updateHumanConfirmationStep(
            Long taskId,
            AgentStepStatus status,
            String responseJson,
            String errorCode,
            LocalDateTime now
    ) {
        AgentStepLog step = agentStepLogMapper.selectOne(
                new LambdaQueryWrapper<AgentStepLog>()
                        .eq(AgentStepLog::getTaskId, taskId)
                        .eq(AgentStepLog::getNodeName, "human_confirm:create_replenishment_draft")
                        .eq(AgentStepLog::getStatus, AgentStepStatus.WAITING.name())
                        .orderByDesc(AgentStepLog::getId)
                        .last("LIMIT 1")
        );
        if (step == null) {
            return;
        }
        step.setStatus(status.name());
        step.setResponseJson(responseJson);
        step.setErrorCode(errorCode);
        step.setErrorMessage(errorCode == null ? null : responseJson);
        step.setFinishedAt(now);
        step.setUpdatedAt(now);
        agentStepLogMapper.updateById(step);
    }

    private CreateReplenishmentPlanRequest readDraftRequest(String json) {
        try {
            return objectMapper.readValue(json, CreateReplenishmentPlanRequest.class);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(ResultCode.INTERNAL_SERVER_ERROR, "待确认补货草稿参数无法解析");
        }
    }

    private String buildSummary(PrepareReplenishmentDraftToolRequest request) {
        int totalQuantity = request.items().stream()
                .mapToInt(item -> item.requestedQuantity() == null ? 0 : item.requestedQuantity())
                .sum();
        return "确认由Agent为门店ID " + request.storeId()
                + " 创建补货草稿，共 " + request.items().size()
                + " 个商品、申请 " + totalQuantity + " 件。";
    }

    private String nextAction(String status) {
        if (AgentConfirmationStatus.PENDING.name().equals(status)) {
            return "该写操作仍待人工确认";
        }
        if (AgentConfirmationStatus.EXECUTED.name().equals(status)) {
            return "该写操作已执行，可直接查看已生成补货草稿";
        }
        return "该写操作已被拒绝";
    }

    private void requireOperator(LoginUser loginUser) {
        if (!"OPERATOR".equals(loginUser.getRoleCode())) {
            throw new BusinessException(
                    ResultCode.FORBIDDEN,
                    AgentErrorCode.TOOL_PERMISSION_DENIED.name()
                            + "：只有运营人员可以创建Agent补货草稿"
            );
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "写工具参数无法序列化");
        }
    }

    private String truncate(String value, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return "Agent写工具执行失败";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
