package com.retailmind.server.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retailmind.server.common.enums.AgentErrorCode;
import com.retailmind.server.common.enums.AgentStepStatus;
import com.retailmind.server.common.enums.AgentStepType;
import com.retailmind.server.common.enums.AgentTaskStatus;
import com.retailmind.server.common.enums.AgentToolCallStatus;
import com.retailmind.server.common.enums.AgentToolName;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.agent.AgentTaskRules;
import com.retailmind.server.entity.AgentStepLog;
import com.retailmind.server.entity.AgentTask;
import com.retailmind.server.entity.AgentToolCallLog;
import com.retailmind.server.mapper.AgentStepLogMapper;
import com.retailmind.server.mapper.AgentTaskMapper;
import com.retailmind.server.mapper.AgentToolCallLogMapper;
import com.retailmind.server.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AgentToolAuditService {

    private final AgentTaskMapper agentTaskMapper;
    private final AgentStepLogMapper agentStepLogMapper;
    private final AgentToolCallLogMapper agentToolCallLogMapper;
    private final AgentTaskRules rules;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public CallContext beginCall(
            Long taskId,
            AgentToolName tool,
            Object request,
            String idempotencyKey,
            LoginUser loginUser
    ) {
        AgentTask task = agentTaskMapper.selectForUpdate(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Agent任务不存在");
        }
        rules.requireOwner(task.getUserId(), loginUser.getUserId(), false);
        rules.requireExecutable(task.getStatus());
        rules.requireToolCapacity(task.getToolCallCount(), task.getMaxToolCalls());

        LocalDateTime now = LocalDateTime.now();
        int stepNo = agentStepLogMapper.selectMaxStepNo(taskId) + 1;
        String requestJson = writeJson(request);

        AgentStepLog step = new AgentStepLog();
        step.setTaskId(taskId);
        step.setStepNo(stepNo);
        step.setNodeName(tool.getCode());
        step.setStepType(AgentStepType.TOOL.name());
        step.setStatus(AgentStepStatus.STARTED.name());
        step.setRequestJson(requestJson);
        step.setStartedAt(now);
        step.setCreatedAt(now);
        step.setUpdatedAt(now);
        agentStepLogMapper.insert(step);

        AgentToolCallLog call = new AgentToolCallLog();
        call.setTaskId(taskId);
        call.setStepId(step.getId());
        call.setUserId(loginUser.getUserId());
        call.setToolName(tool.getCode());
        call.setToolCategory(tool.getCategory().name());
        call.setStatus(AgentToolCallStatus.RUNNING.name());
        call.setIdempotencyKey(idempotencyKey);
        call.setRequestJson(requestJson);
        call.setStartedAt(now);
        call.setCreatedAt(now);
        call.setUpdatedAt(now);
        agentToolCallLogMapper.insert(call);

        task.setStatus(AgentTaskStatus.RUNNING.name());
        task.setToolCallCount(valueOrZero(task.getToolCallCount()) + 1);
        if (task.getStartedAt() == null) {
            task.setStartedAt(now);
        }
        task.setErrorCode(null);
        task.setErrorMessage(null);
        task.setUpdatedAt(now);
        agentTaskMapper.updateById(task);

        return new CallContext(taskId, call.getId(), step.getId(), tool, now);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public CallContext beginConfirmedWriteCall(
            Long taskId,
            AgentToolName tool,
            Object request,
            String idempotencyKey,
            LoginUser loginUser
    ) {
        AgentTask task = agentTaskMapper.selectForUpdate(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Agent任务不存在");
        }
        rules.requireOwner(task.getUserId(), loginUser.getUserId(), false);
        rules.requireWaitingConfirmation(task.getStatus());
        rules.requireToolCapacity(task.getToolCallCount(), task.getMaxToolCalls());

        LocalDateTime now = LocalDateTime.now();
        int stepNo = agentStepLogMapper.selectMaxStepNo(taskId) + 1;
        String requestJson = writeJson(request);

        AgentStepLog step = new AgentStepLog();
        step.setTaskId(taskId);
        step.setStepNo(stepNo);
        step.setNodeName(tool.getCode());
        step.setStepType(AgentStepType.TOOL.name());
        step.setStatus(AgentStepStatus.STARTED.name());
        step.setRequestJson(requestJson);
        step.setStartedAt(now);
        step.setCreatedAt(now);
        step.setUpdatedAt(now);
        agentStepLogMapper.insert(step);

        AgentToolCallLog call = new AgentToolCallLog();
        call.setTaskId(taskId);
        call.setStepId(step.getId());
        call.setUserId(loginUser.getUserId());
        call.setToolName(tool.getCode());
        call.setToolCategory(tool.getCategory().name());
        call.setStatus(AgentToolCallStatus.RUNNING.name());
        call.setIdempotencyKey(idempotencyKey);
        call.setRequestJson(requestJson);
        call.setStartedAt(now);
        call.setCreatedAt(now);
        call.setUpdatedAt(now);
        agentToolCallLogMapper.insert(call);

        task.setStatus(AgentTaskStatus.RUNNING.name());
        task.setToolCallCount(valueOrZero(task.getToolCallCount()) + 1);
        if (task.getStartedAt() == null) {
            task.setStartedAt(now);
        }
        task.setErrorCode(null);
        task.setErrorMessage(null);
        task.setUpdatedAt(now);
        agentTaskMapper.updateById(task);
        return new CallContext(taskId, call.getId(), step.getId(), tool, now);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Long markSuccess(CallContext context, Object response) {
        LocalDateTime now = LocalDateTime.now();
        String responseJson = writeJson(response);
        long durationMs = Math.max(0L, Duration.between(context.startedAt(), now).toMillis());

        AgentToolCallLog call = agentToolCallLogMapper.selectById(context.callId());
        if (call != null) {
            call.setStatus(AgentToolCallStatus.SUCCEEDED.name());
            call.setResponseJson(responseJson);
            call.setDurationMs(durationMs);
            call.setFinishedAt(now);
            call.setUpdatedAt(now);
            agentToolCallLogMapper.updateById(call);
        }

        AgentStepLog step = agentStepLogMapper.selectById(context.stepId());
        if (step != null) {
            step.setStatus(AgentStepStatus.SUCCEEDED.name());
            step.setResponseJson(responseJson);
            step.setFinishedAt(now);
            step.setUpdatedAt(now);
            agentStepLogMapper.updateById(step);
        }
        return durationMs;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Long markFailure(CallContext context, Throwable throwable) {
        LocalDateTime now = LocalDateTime.now();
        long durationMs = Math.max(0L, Duration.between(context.startedAt(), now).toMillis());
        String errorCode = resolveErrorCode(throwable);
        String errorMessage = truncate(throwable.getMessage(), 1000);

        AgentToolCallLog call = agentToolCallLogMapper.selectById(context.callId());
        if (call != null) {
            call.setStatus(AgentToolCallStatus.FAILED.name());
            call.setErrorCode(errorCode);
            call.setErrorMessage(errorMessage);
            call.setDurationMs(durationMs);
            call.setFinishedAt(now);
            call.setUpdatedAt(now);
            agentToolCallLogMapper.updateById(call);
        }

        AgentStepLog step = agentStepLogMapper.selectById(context.stepId());
        if (step != null) {
            step.setStatus(AgentStepStatus.FAILED.name());
            step.setErrorCode(errorCode);
            step.setErrorMessage(errorMessage);
            step.setFinishedAt(now);
            step.setUpdatedAt(now);
            agentStepLogMapper.updateById(step);
        }

        AgentTask task = agentTaskMapper.selectById(context.taskId());
        if (task != null && !AgentTaskStatus.valueOf(task.getStatus()).isTerminal()) {
            task.setErrorCode(errorCode);
            task.setErrorMessage(errorMessage);
            task.setUpdatedAt(now);
            agentTaskMapper.updateById(task);
        }
        return durationMs;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markTaskSucceeded(Long taskId, Object result) {
        AgentTask task = agentTaskMapper.selectForUpdate(taskId);
        if (task == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        task.setStatus(AgentTaskStatus.SUCCEEDED.name());
        task.setResultJson(writeJson(result));
        task.setErrorCode(null);
        task.setErrorMessage(null);
        task.setFinishedAt(now);
        task.setUpdatedAt(now);
        agentTaskMapper.updateById(task);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "工具参数或结果无法序列化");
        }
    }

    private String resolveErrorCode(Throwable throwable) {
        if (throwable instanceof BusinessException businessException) {
            return businessException.getResultCode().name();
        }
        return AgentErrorCode.TOOL_EXECUTION_FAILED.name();
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return "未知工具执行错误";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    public record CallContext(
            Long taskId,
            Long callId,
            Long stepId,
            AgentToolName tool,
            LocalDateTime startedAt
    ) {
    }
}
