package com.retailmind.server.domain.review;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class InventoryTransactionRules {

    public void validate(InventoryTransactionCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("库存流水命令不能为空");
        }
        if (command.storeId() == null || command.productId() == null) {
            throw new IllegalArgumentException("门店和商品不能为空");
        }
        if (command.transactionType() == null) {
            throw new IllegalArgumentException("流水类型不能为空");
        }
        if (!StringUtils.hasText(command.businessType())) {
            throw new IllegalArgumentException("业务类型不能为空");
        }
        if (!StringUtils.hasText(command.idempotencyKey())) {
            throw new IllegalArgumentException("幂等键不能为空");
        }
        if (command.idempotencyKey().length() > 160) {
            throw new IllegalArgumentException("幂等键不能超过160个字符");
        }
        validateQuantity(
                command.beforeQuantity(),
                command.changeQuantity(),
                command.afterQuantity(),
                "当前库存"
        );
        validateQuantity(
                command.beforeInTransitQuantity(),
                command.inTransitChangeQuantity(),
                command.afterInTransitQuantity(),
                "在途库存"
        );
        validateQuantity(
                command.beforeReservedQuantity(),
                command.reservedChangeQuantity(),
                command.afterReservedQuantity(),
                "预留库存"
        );
        if (command.changeQuantity() == 0
                && command.inTransitChangeQuantity() == 0
                && command.reservedChangeQuantity() == 0) {
            throw new IllegalArgumentException("库存流水至少有一个数量发生变化");
        }
    }

    private void validateQuantity(int before, int change, int after, String fieldName) {
        if (before < 0 || after < 0) {
            throw new IllegalArgumentException(fieldName + "不能小于0");
        }
        if (before + change != after) {
            throw new IllegalArgumentException(fieldName + "前后数量与变化量不一致");
        }
    }
}
