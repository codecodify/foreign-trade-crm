package com.codecodify.crm.core.modules.system.scanning;

import org.apache.ibatis.annotations.Mapper;

/** 包外的标注接口：只有错误扩大 System Mapper 扫描范围时才会被注册。 */
@Mapper
public interface OutsidePersistenceMapperProbe {
    long probeValue();
}
