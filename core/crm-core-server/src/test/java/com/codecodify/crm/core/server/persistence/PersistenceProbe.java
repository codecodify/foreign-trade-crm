package com.codecodify.crm.core.server.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("crm_persistence_probe")
public class PersistenceProbe {
    private Long id;
    private String username;
    private Long deptId;
    private Long deletedMillis = 0L;
}
