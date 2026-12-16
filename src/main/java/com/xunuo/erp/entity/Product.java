package com.xunuo.erp.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("products")
public class Product {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String name;
    private String category;
    private String model;
    private String manufacturer;
    private String unit;
    private Double purchasePrice;
    private Double salePrice;
    private Integer safetyStock;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    // 非数据库字段：用于响应（对应 Python Product.to_dict 的派生字段）
    @TableField(exist = false)
    private Integer currentStock;
    @TableField(exist = false)
    private Double inventoryValue;
    @TableField(exist = false)
    private String stockStatus;
}
