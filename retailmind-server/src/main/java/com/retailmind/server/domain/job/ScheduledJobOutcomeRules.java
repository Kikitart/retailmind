package com.retailmind.server.domain.job;

import com.retailmind.server.common.enums.ScheduledJobStatus;
import org.springframework.stereotype.Component;

@Component
public class ScheduledJobOutcomeRules {

    public ScheduledJobStatus resolve(int total, int success, int failure) {
        if (total < 0 || success < 0 || failure < 0 || success + failure > total) {
            throw new IllegalArgumentException("任务统计数量不合法");
        }
        if (failure == 0) {
            return ScheduledJobStatus.SUCCESS;
        }
        if (success > 0) {
            return ScheduledJobStatus.PARTIAL_SUCCESS;
        }
        return ScheduledJobStatus.FAILED;
    }
}
