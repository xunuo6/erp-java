package com.xunuo.erp.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("damage_reports")
public class DamageReport {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String reportNo;
    private Long productId;
    private Integer quantity;
    private String reason;
    private String remark;
    private String status;
    private Double lossAmount;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @TableField(exist = false)
    private String productName;
    @TableField(exist = false)
    private String productCode;
}
