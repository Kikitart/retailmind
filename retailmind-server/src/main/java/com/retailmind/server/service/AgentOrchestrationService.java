package com.retailmind.server.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retailmind.server.common.enums.AgentStepStatus;
import com.retailmind.server.common.enums.AgentStepType;
import com.retailmind.server.common.enums.AgentTaskStatus;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.agent.AgentTaskRules;
import com.retailmind.server.dto.agent.AgentTaskDetailResponse;
import com.retailmind.server.dto.agent.AgentTaskEventResponse;
import com.retailmind.server.dto.agent.AppendAgentOrchestrationStepRequest;
import com.retailmind.server.dto.agent.CompleteAgentTaskRequest;
import com.retailmind.server.dto.agent.FailAgentTaskRequest;
import com.retailmind.server.entity.AgentStepLog;
import com.retailmind.server.entity.AgentTask;
import com.retailmind.server.mapper.AgentStepLogMapper;
import com.retailmind.server.mapper.AgentTaskMapper;
import com.retailmind.server.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AgentOrchestrationService {

    private final AgentTaskMapper taskMapper;
    private final AgentStepLogMapper stepMapper;
    private final AgentTaskRules rules;
    private final AgentTaskService taskService;
    private final AgentTaskSseService sseService;
    private final ObjectMapper objectMapper;

    @Transactional
    public AgentTaskDetailResponse appendStep(
            Long taskId,
            AppendAgentOrchestrationStepRequest request,
            LoginUser loginUser
    ) {
        AgentTask task = requireOwnedTask(taskId, loginUser);
        if (AgentTaskStatus.valueOf(task.getStatus()).isTerminal()) {
            return taskService.getTaskDetail(taskId, loginUser);
        }
        AgentStepType stepType = parseStepType(request.stepType());
        AgentStepStatus stepStatus = parseStepStatus(request.status());
        LocalDateTime now = LocalDateTime.now();

        AgentStepLog step = new AgentStepLog();
        step.setTaskId(taskId);
        step.setStepNo(stepMapper.selectMaxStepNo(taskId) + 1);
        step.setNodeName(request.nodeName().trim());
        step.setStepType(stepType.name());
        step.setStatus(stepStatus.name());
        step.setRequestJson(writeJson(request.request() == null ? Map.of() : request.request()));
        step.setResponseJson(writeJson(request.response() == null ? Map.of() : request.response()));
        step.setErrorCode(request.errorCode());
        step.setErrorMessage(request.errorMessage());
        step.setStartedAt(now);
        if (stepStatus != AgentStepStatus.STARTED && stepStatus != AgentStepStatus.WAITING) {
            step.setFinishedAt(now);
        }
        step.setCreatedAt(now);
        step.setUpdatedAt(now);
        stepMapper.insert(step);

        if (AgentTaskStatus.CREATED.name().equals(task.getStatus())) {
            task.setStatus(AgentTaskStatus.RUNNING.name());
            task.setStartedAt(now);
        }
        task.setUpdatedAt(now);
        taskMapper.updateById(task);
        sseService.send(new AgentTaskEventResponse(
                taskId,
                "orchestration_step",
                task.getStatus(),
                step.getNodeName(),
                step.getNodeName() + " 已记录",
                request.response() == null ? Map.of() : request.response(),
                now
        ));
        return taskService.getTaskDetail(taskId, loginUser);
    }

    @Transactional
    public AgentTaskDetailResponse complete(
            Long taskId,
            CompleteAgentTaskRequest request,
            LoginUser loginUser
    ) {
        AgentTask task = requireOwnedTask(taskId, loginUser);
        if (AgentTaskStatus.SUCCEEDED.name().equals(task.getStatus())) {
            return taskService.getTaskDetail(taskId, loginUser);
        }
        if (AgentTaskStatus.WAITING_CONFIRMATION.name().equals(task.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "等待人工确认的任务不能直接完成");
        }
        if (AgentTaskStatus.valueOf(task.getStatus()).isTerminal()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "终态Agent任务不能再次完成");
        }
        LocalDateTime now = LocalDateTime.now();
        task.setStatus(AgentTaskStatus.SUCCEEDED.name());
        task.setResultJson(writeJson(request.result()));
        task.setErrorCode(null);
        task.setErrorMessage(null);
        task.setFinishedAt(now);
        task.setUpdatedAt(now);
        taskMapper.updateById(task);
        sseService.send(new AgentTaskEventResponse(
                taskId,
                "task_succeeded",
                task.getStatus(),
                "python_agent_complete",
                "Python Agent任务已完成",
                request.result(),
                now
        ));
        return taskService.getTaskDetail(taskId, loginUser);
    }

    @Transactional
    public AgentTaskDetailResponse fail(
            Long taskId,
            FailAgentTaskRequest request,
            LoginUser loginUser
    ) {
        AgentTask task = requireOwnedTask(taskId, loginUser);
        if (AgentTaskStatus.valueOf(task.getStatus()).isTerminal()) {
            return taskService.getTaskDetail(taskId, loginUser);
        }
        LocalDateTime now = LocalDateTime.now();
        task.setStatus(AgentTaskStatus.FAILED.name());
        task.setErrorCode(request.errorCode().trim());
        task.setErrorMessage(request.errorMessage().trim());
        task.setFinishedAt(now);
        task.setUpdatedAt(now);
        taskMapper.updateById(task);
        sseService.send(new AgentTaskEventResponse(
                taskId,
                "task_failed",
                task.getStatus(),
                "python_agent_failed",
                task.getErrorMessage(),
                Map.of("errorCode", task.getErrorCode()),
                now
        ));
        return taskService.getTaskDetail(taskId, loginUser);
    }

    private AgentTask requireOwnedTask(Long taskId, LoginUser loginUser) {
        AgentTask task = taskMapper.selectForUpdate(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Agent任务不存在");
        }
        rules.requireOwner(task.getUserId(), loginUser.getUserId(), false);
        return task;
    }

    private AgentStepType parseStepType(String value) {
        try {
            return AgentStepType.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的Agent步骤类型");
        }
    }

    private AgentStepStatus parseStepStatus(String value) {
        try {
            return AgentStepStatus.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的Agent步骤状态");
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "Agent编排数据无法序列化");
        }
    }
}
