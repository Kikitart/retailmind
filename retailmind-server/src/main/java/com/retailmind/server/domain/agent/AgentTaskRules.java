package com.retailmind.server.domain.agent;

import com.retailmind.server.common.enums.AgentErrorCode;
import com.retailmind.server.common.enums.AgentTaskStatus;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import org.springframework.stereotype.Component;

@Component
public class AgentTaskRules {

    public void requireOwner(Long ownerUserId, Long currentUserId, boolean purchaser) {
        if (!purchaser && (ownerUserId == null || !ownerUserId.equals(currentUserId))) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权访问其他用户的Agent任务");
        }
    }

    public void requireExecutable(String status) {
        AgentTaskStatus taskStatus = parseStatus(status);
        if (taskStatus.isTerminal()) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    AgentErrorCode.TASK_NOT_EXECUTABLE.name() + "：任务已结束，不能继续调用工具"
            );
        }
        if (taskStatus == AgentTaskStatus.WAITING_CONFIRMATION) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    AgentErrorCode.TASK_NOT_EXECUTABLE.name() + "：任务正在等待人工确认"
            );
        }
    }

    public void requireCancellable(String status) {
        AgentTaskStatus taskStatus = parseStatus(status);
        if (taskStatus.isTerminal()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "任务已结束，不能重复取消");
        }
    }

    public void requireToolCapacity(Integer currentCount, Integer maxCount) {
        int current = currentCount == null ? 0 : currentCount;
        int max = maxCount == null ? 12 : maxCount;
        if (current >= max) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    AgentErrorCode.MAX_TOOL_CALLS_EXCEEDED.name()
                            + "：工具调用次数已达到上限 " + max
            );
        }
    }

    public void requireWaitingConfirmation(String status) {
        AgentTaskStatus taskStatus = parseStatus(status);
        if (taskStatus != AgentTaskStatus.WAITING_CONFIRMATION) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "任务当前不处于等待人工确认状态");
        }
    }

    private AgentTaskStatus parseStatus(String status) {
        try {
            return AgentTaskStatus.valueOf(status);
        } catch (Exception exception) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "未知Agent任务状态：" + status);
        }
    }
}
