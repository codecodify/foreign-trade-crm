package com.codecodify.crm.core.modules.system.auth.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 登录日志数据访问；只增，不提供更新或逻辑删除。 */
@Mapper
public interface LoginLogMapper extends BaseMapper<LoginLogPO> {
}
