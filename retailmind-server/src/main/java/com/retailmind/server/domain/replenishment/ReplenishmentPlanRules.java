package com.retailmind.server.domain.replenishment;

import com.retailmind.server.common.enums.ReplenishmentPlanStatus;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import org.springframework.stereotype.Component;

@Component
public class ReplenishmentPlanRules {

    public void requireDraft(String status) {
        if (!ReplenishmentPlanStatus.DRAFT.name().equals(status)) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "只有草稿状态的补货计划可以修改、删除或提交"
            );
        }
    }

    public void requirePending(String status) {
        if (!ReplenishmentPlanStatus.PENDING.name().equals(status)) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "只有待审批状态的补货计划可以通过或驳回"
            );
        }
    }

    public void requireOwner(Long createdBy, Long currentUserId) {
        if (createdBy == null || !createdBy.equals(currentUserId)) {
            throw new BusinessException(
                    ResultCode.FORBIDDEN,
                    "只能操作自己创建的补货草稿"
            );
        }
    }

    public void validateRequestedQuantity(
            int requestedQuantity,
            int minOrderQty,
            int packSize
    ) {
        if (requestedQuantity <= 0) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "申请数量必须大于0"
            );
        }

        if (requestedQuantity < minOrderQty) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "申请数量不能低于最小起订量" + minOrderQty
            );
        }

        if (requestedQuantity % packSize != 0) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "申请数量必须是每箱数量" + packSize + "的整数倍"
            );
        }
    }
}
