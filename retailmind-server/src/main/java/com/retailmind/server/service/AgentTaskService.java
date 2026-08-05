package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.common.enums.AgentErrorCode;
import com.retailmind.server.common.enums.AgentStepStatus;
import com.retailmind.server.common.enums.AgentStepType;
import com.retailmind.server.common.enums.AgentTaskStatus;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.agent.AgentTaskRules;
import com.retailmind.server.dto.agent.AgentStepResponse;
import com.retailmind.server.dto.agent.AgentTaskDetailResponse;
import com.retailmind.server.dto.agent.AgentTaskEventResponse;
import com.retailmind.server.dto.agent.AgentTaskListItemResponse;
import com.retailmind.server.dto.agent.AgentTaskQuery;
import com.retailmind.server.dto.agent.AgentToolCallResponse;
import com.retailmind.server.dto.agent.AgentWriteConfirmationResponse;
import com.retailmind.server.dto.agent.CreateAgentTaskRequest;
import com.retailmind.server.entity.AgentStepLog;
import com.retailmind.server.entity.AgentTask;
import com.retailmind.server.entity.AgentToolCallLog;
import com.retailmind.server.entity.AgentWriteConfirmation;
import com.retailmind.server.entity.SysUser;
import com.retailmind.server.mapper.AgentStepLogMapper;
import com.retailmind.server.mapper.AgentTaskMapper;
import com.retailmind.server.mapper.AgentToolCallLogMapper;
import com.retailmind.server.mapper.AgentWriteConfirmationMapper;
import com.retailmind.server.mapper.SysUserMapper;
import com.retailmind.server.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AgentTaskService {

    private static final int DEFAULT_MAX_TOOL_CALLS = 12;
    private static final DateTimeFormatter TASK_NO_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmssSSS");

    private final AgentTaskMapper agentTaskMapper;
    private final AgentStepLogMapper agentStepLogMapper;
    private final AgentToolCallLogMapper agentToolCallLogMapper;
    private final AgentWriteConfirmationMapper agentWriteConfirmationMapper;
    private final SysUserMapper sysUserMapper;
    private final AgentTaskRules rules;
    private final AgentTaskSseService sseService;
    private final ObjectMapper objectMapper;

    @Transactional
    public AgentTaskDetailResponse createTask(
            CreateAgentTaskRequest request,
            LoginUser loginUser
    ) {
        String idempotencyKey = normalizeRequired(request.idempotencyKey(), "幂等键不能为空");
        AgentTask existing = agentTaskMapper.selectOne(
                new LambdaQueryWrapper<AgentTask>()
                        .eq(AgentTask::getUserId, loginUser.getUserId())
                        .eq(AgentTask::getIdempotencyKey, idempotencyKey)
                        .last("LIMIT 1")
        );
        if (existing != null) {
            return getTaskDetail(existing.getId(), loginUser);
        }

        LocalDateTime now = LocalDateTime.now();
        AgentTask task = new AgentTask();
        task.setTaskNo(generateTaskNo());
        task.setThreadId(UUID.randomUUID().toString());
        task.setUserId(loginUser.getUserId());
        task.setQuestion(normalizeRequired(request.question(), "用户问题不能为空"));
        task.setIntent(normalizeOptional(request.intent()));
        task.setContextJson(writeJson(request.context() == null ? Map.of() : request.context()));
        task.setStatus(AgentTaskStatus.CREATED.name());
        task.setMaxToolCalls(request.maxToolCalls() == null
                ? DEFAULT_MAX_TOOL_CALLS
                : request.maxToolCalls());
        task.setToolCallCount(0);
        task.setIdempotencyKey(idempotencyKey);
        task.setCreatedAt(now);
        task.setUpdatedAt(now);
        agentTaskMapper.insert(task);

        AgentStepLog step = new AgentStepLog();
        step.setTaskId(task.getId());
        step.setStepNo(1);
        step.setNodeName("task_created");
        step.setStepType(AgentStepType.TASK.name());
        step.setStatus(AgentStepStatus.SUCCEEDED.name());
        step.setRequestJson(writeJson(Map.of(
                "question", task.getQuestion(),
                "intent", task.getIntent() == null ? "" : task.getIntent()
        )));
        step.setResponseJson(writeJson(Map.of(
                "taskNo", task.getTaskNo(),
                "threadId", task.getThreadId(),
                "status", task.getStatus()
        )));
        step.setStartedAt(now);
        step.setFinishedAt(now);
        step.setCreatedAt(now);
        step.setUpdatedAt(now);
        agentStepLogMapper.insert(step);

        sseService.send(new AgentTaskEventResponse(
                task.getId(),
                "task_created",
                task.getStatus(),
                "task_created",
                "Agent任务已创建，等待受控工具调用",
                Map.of("taskNo", task.getTaskNo(), "threadId", task.getThreadId()),
                now
        ));
        return getTaskDetail(task.getId(), loginUser);
    }

    public PageResponse<AgentTaskListItemResponse> queryTasks(
            AgentTaskQuery query,
            LoginUser loginUser
    ) {
        boolean purchaser = isPurchaser(loginUser);
        Long requestedUserId = purchaser ? query.getUserId() : loginUser.getUserId();
        String status = normalizeStatus(query.getStatus());
        String intent = normalizeOptional(query.getIntent());

        Page<AgentTask> page = new Page<>(query.getPage(), query.getSize());
        IPage<AgentTask> result = agentTaskMapper.selectPage(
                page,
                new LambdaQueryWrapper<AgentTask>()
                        .eq(requestedUserId != null, AgentTask::getUserId, requestedUserId)
                        .eq(StringUtils.hasText(status), AgentTask::getStatus, status)
                        .eq(StringUtils.hasText(intent), AgentTask::getIntent, intent)
                        .orderByDesc(AgentTask::getCreatedAt)
                        .orderByDesc(AgentTask::getId)
        );

        List<AgentTaskListItemResponse> records = result.getRecords().stream()
                .map(this::toListResponse)
                .toList();
        return PageResponse.of(records, result.getCurrent(), result.getSize(), result.getTotal());
    }

    public AgentTaskDetailResponse getTaskDetail(Long taskId, LoginUser loginUser) {
        AgentTask task = requireTask(taskId);
        rules.requireOwner(task.getUserId(), loginUser.getUserId(), isPurchaser(loginUser));

        List<AgentStepResponse> steps = agentStepLogMapper.selectList(
                        new LambdaQueryWrapper<AgentStepLog>()
                                .eq(AgentStepLog::getTaskId, taskId)
                                .orderByAsc(AgentStepLog::getStepNo)
                                .orderByAsc(AgentStepLog::getId)
                )
                .stream()
                .map(this::toStepResponse)
                .toList();

        List<AgentToolCallResponse> toolCalls = agentToolCallLogMapper.selectList(
                        new LambdaQueryWrapper<AgentToolCallLog>()
                                .eq(AgentToolCallLog::getTaskId, taskId)
                                .orderByAsc(AgentToolCallLog::getId)
                )
                .stream()
                .map(this::toToolCallResponse)
                .toList();

        List<AgentWriteConfirmationResponse> confirmations =
                agentWriteConfirmationMapper.selectList(
                                new LambdaQueryWrapper<AgentWriteConfirmation>()
                                        .eq(AgentWriteConfirmation::getTaskId, taskId)
                                        .orderByAsc(AgentWriteConfirmation::getId)
                        )
                        .stream()
                        .map(this::toConfirmationResponse)
                        .toList();

        return new AgentTaskDetailResponse(
                toListResponse(task),
                task.getContextJson(),
                task.getResultJson(),
                steps,
                toolCalls,
                confirmations
        );
    }

    @Transactional
    public AgentTaskDetailResponse cancelTask(
            Long taskId,
            String reason,
            LoginUser loginUser
    ) {
        AgentTask task = agentTaskMapper.selectForUpdate(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Agent任务不存在");
        }
        rules.requireOwner(task.getUserId(), loginUser.getUserId(), isPurchaser(loginUser));
        rules.requireCancellable(task.getStatus());

        LocalDateTime now = LocalDateTime.now();
        task.setStatus(AgentTaskStatus.CANCELLED.name());
        task.setErrorCode(AgentErrorCode.USER_REJECTED.name());
        task.setErrorMessage(StringUtils.hasText(reason) ? reason.trim() : "用户取消任务");
        task.setFinishedAt(now);
        task.setUpdatedAt(now);
        agentTaskMapper.updateById(task);

        List<AgentWriteConfirmation> pendingConfirmations =
                agentWriteConfirmationMapper.selectList(
                        new LambdaQueryWrapper<AgentWriteConfirmation>()
                                .eq(AgentWriteConfirmation::getTaskId, taskId)
                                .eq(AgentWriteConfirmation::getStatus, "PENDING")
                );
        for (AgentWriteConfirmation confirmation : pendingConfirmations) {
            confirmation.setStatus("REJECTED");
            confirmation.setRejectedAt(now);
            confirmation.setUpdatedAt(now);
            agentWriteConfirmationMapper.updateById(confirmation);
        }

        int nextStepNo = agentStepLogMapper.selectMaxStepNo(taskId) + 1;
        AgentStepLog step = new AgentStepLog();
        step.setTaskId(taskId);
        step.setStepNo(nextStepNo);
        step.setNodeName("task_cancelled");
        step.setStepType(AgentStepType.TASK.name());
        step.setStatus(AgentStepStatus.REJECTED.name());
        step.setRequestJson(writeJson(Map.of("reason", task.getErrorMessage())));
        step.setResponseJson(writeJson(Map.of("status", task.getStatus())));
        step.setStartedAt(now);
        step.setFinishedAt(now);
        step.setCreatedAt(now);
        step.setUpdatedAt(now);
        agentStepLogMapper.insert(step);

        sseService.send(new AgentTaskEventResponse(
                taskId,
                "task_cancelled",
                task.getStatus(),
                "task_cancelled",
                task.getErrorMessage(),
                null,
                now
        ));
        return getTaskDetail(taskId, loginUser);
    }

    public SseEmitter subscribe(Long taskId, LoginUser loginUser) {
        AgentTask task = requireTask(taskId);
        rules.requireOwner(task.getUserId(), loginUser.getUserId(), isPurchaser(loginUser));
        return sseService.subscribe(taskId);
    }

    public AgentTask requireTask(Long taskId) {
        AgentTask task = agentTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Agent任务不存在");
        }
        return task;
    }

    public AgentWriteConfirmationResponse toConfirmationResponse(
            AgentWriteConfirmation confirmation
    ) {
        return new AgentWriteConfirmationResponse(
                confirmation.getId(),
                confirmation.getTaskId(),
                confirmation.getToolName(),
                confirmation.getIdempotencyKey(),
                confirmation.getSummary(),
                confirmation.getStatus(),
                confirmation.getResultBusinessType(),
                confirmation.getResultBusinessId(),
                confirmation.getConfirmedAt(),
                confirmation.getExecutedAt(),
                confirmation.getRejectedAt(),
                confirmation.getCreatedAt()
        );
    }

    private AgentTaskListItemResponse toListResponse(AgentTask task) {
        SysUser user = sysUserMapper.selectById(task.getUserId());
        AgentTaskStatus status = parseTaskStatus(task.getStatus());
        return new AgentTaskListItemResponse(
                task.getId(),
                task.getTaskNo(),
                task.getThreadId(),
                task.getUserId(),
                user == null ? null : user.getUsername(),
                user == null ? null : user.getRealName(),
                task.getQuestion(),
                task.getIntent(),
                task.getStatus(),
                status.getDisplayName(),
                task.getMaxToolCalls(),
                task.getToolCallCount(),
                task.getErrorCode(),
                task.getErrorMessage(),
                task.getStartedAt(),
                task.getFinishedAt(),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }

    private AgentStepResponse toStepResponse(AgentStepLog step) {
        return new AgentStepResponse(
                step.getId(),
                step.getStepNo(),
                step.getNodeName(),
                step.getStepType(),
                step.getStatus(),
                step.getRequestJson(),
                step.getResponseJson(),
                step.getErrorCode(),
                step.getErrorMessage(),
                step.getStartedAt(),
                step.getFinishedAt(),
                step.getCreatedAt()
        );
    }

    private AgentToolCallResponse toToolCallResponse(AgentToolCallLog call) {
        return new AgentToolCallResponse(
                call.getId(),
                call.getStepId(),
                call.getToolName(),
                call.getToolCategory(),
                call.getStatus(),
                call.getIdempotencyKey(),
                call.getRequestJson(),
                call.getResponseJson(),
                call.getErrorCode(),
                call.getErrorMessage(),
                call.getDurationMs(),
                call.getStartedAt(),
                call.getFinishedAt()
        );
    }

    private AgentTaskStatus parseTaskStatus(String value) {
        try {
            return AgentTaskStatus.valueOf(value);
        } catch (Exception exception) {
            return AgentTaskStatus.FAILED;
        }
    }

    private String normalizeStatus(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        try {
            AgentTaskStatus.valueOf(normalized);
            return normalized;
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的Agent任务状态：" + value);
        }
    }

    private String generateTaskNo() {
        return "AT-" + LocalDateTime.now().format(TASK_NO_TIME_FORMAT)
                + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private boolean isPurchaser(LoginUser loginUser) {
        return "PURCHASER".equals(loginUser.getRoleCode());
    }

    private String normalizeRequired(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, message);
        }
        return value.trim();
    }

    private String normalizeOptional(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "Agent任务参数无法序列化");
        }
    }
}
