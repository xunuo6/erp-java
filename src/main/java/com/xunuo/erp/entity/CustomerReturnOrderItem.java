package com.xunuo.erp.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

@Data
@TableName("customer_return_order_items")
public class CustomerReturnOrderItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long productId;
    private Integer quantity;
    private Double unitPrice;
    private Double subtotal;

    @TableField(exist = false)
    private String productName;
}
