package com.retailmind.server.domain.decision;

import com.retailmind.server.common.enums.DecisionSchemeStatus;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class DecisionSchemeRules {

    public void requireDraft(String status) {
        if (!DecisionSchemeStatus.DRAFT.name().equals(status)) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "只有草稿状态的决策方案可以修改"
            );
        }
    }

    public void requireOwner(Long createdBy, Long currentUserId) {
        if (createdBy == null || !createdBy.equals(currentUserId)) {
            throw new BusinessException(
                    ResultCode.FORBIDDEN,
                    "只能操作自己创建的决策方案"
            );
        }
    }

    public void validateBudget(BigDecimal budgetLimit) {
        if (budgetLimit == null || budgetLimit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "预算上限必须大于0"
            );
        }
    }

    public void validateAllocatedQuantity(
            int allocatedQuantity,
            int suggestedQuantity,
            int minOrderQty,
            int packSize
    ) {
        if (allocatedQuantity < 0) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "分配数量不能小于0"
            );
        }
        if (allocatedQuantity > suggestedQuantity) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "分配数量不能超过系统建议数量"
            );
        }
        if (allocatedQuantity == 0) {
            return;
        }

        int normalizedPackSize = packSize > 0 ? packSize : 1;
        int normalizedMinOrderQty = minOrderQty > 0 ? minOrderQty : 1;
        int minimumExecutableQuantity =
                ((normalizedMinOrderQty + normalizedPackSize - 1) / normalizedPackSize)
                        * normalizedPackSize;

        if (allocatedQuantity < minimumExecutableQuantity) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "分配数量不能低于整箱修正后的最小起订量"
                            + minimumExecutableQuantity
            );
        }
        if (allocatedQuantity % normalizedPackSize != 0) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "分配数量必须是整箱数量"
                            + normalizedPackSize
                            + "的整数倍"
            );
        }
    }
}
