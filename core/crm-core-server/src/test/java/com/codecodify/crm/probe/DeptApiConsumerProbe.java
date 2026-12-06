package com.codecodify.crm.probe;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.ErrorCode;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** 由产物测试再次仅对 API/Common 普通 JAR 编译和运行，不加载业务实现或测试框架。 */
public final class DeptApiConsumerProbe {
    private static final long ID = 9007199254740993L;
    private static final long PARENT = 9007199254740995L;
    private static final long LEADER = 9007199254740997L;

    private DeptApiConsumerProbe() {
    }

    public static void main(String[] args) throws Exception {
        DeptApi api = new ContractFixture();
        DeptDto dept = api.getDept(ID).orElseThrow();
        require(dept.id() == ID && dept.parentId() == PARENT && dept.leaderUserId() == LEADER);
        require(dept.name().equals("禁用部门") && dept.status() == 1);
        require(DeptDto.class.isRecord() && DeptDto.class.getRecordComponents().length == 5);
        require(api.getDept(0).isEmpty());
        require(api.getDepts(List.of(ID, 0L)).equals(List.of(dept)));
        require(api.getDepts(null).isEmpty() && api.getDepts(List.of()).isEmpty());
        require(api.getChildDeptIds(ID).equals(Set.of(ID)));
        require(api.getDeptLeaderId(ID).orElseThrow() == LEADER && api.getDeptLeaderId(0).isEmpty());
        api.validateDeptsExist(List.of(ID));
        try {
            api.validateDeptsExist(List.of(0L));
            throw new AssertionError("公开调用方须能消费 Common 业务异常");
        } catch (BusinessException expected) {
            require(expected.getErrorCode() == FixtureError.MISSING);
        }
        for (String unavailable : List.of(
                "com.codecodify.crm.core.modules.system.dept.adapter.api.DeptApiImpl",
                "com.codecodify.crm.core.modules.system.dept.application.DeptApplicationService",
                "org.springframework.context.ApplicationContext", "com.baomidou.mybatisplus.core.mapper.BaseMapper")) {
            try {
                Class.forName(unavailable);
                throw new AssertionError("消费者类路径泄漏实现或框架：" + unavailable);
            } catch (ClassNotFoundException expected) {
                // 外部调用方只需引入 API 与 common 普通 JAR，具体实现和框架由主应用组装。
            }
        }
        System.out.println("DEPT_API_CONSUMER_OK fields=5 methods=5");
    }

    private static void require(boolean condition) {
        if (!condition) {
            throw new AssertionError("部门公开 Java 接口不兼容");
        }
    }

    /** 仅用于编译期接口兼容和 Java 调用校验，不注册组件也不实现业务模块。 */
    private static final class ContractFixture implements DeptApi {
        private final DeptDto dept = new DeptDto(ID, PARENT, "禁用部门", LEADER, 1);

        @Override
        public Optional<DeptDto> getDept(long id) {
            return id == ID ? Optional.of(dept) : Optional.empty();
        }

        @Override
        public List<DeptDto> getDepts(Collection<Long> ids) {
            return ids != null && ids.contains(ID) ? List.of(dept) : List.of();
        }

        @Override
        public Set<Long> getChildDeptIds(long id) {
            return id == ID ? Set.of(ID) : Set.of();
        }

        @Override
        public Optional<Long> getDeptLeaderId(long deptId) {
            return getDept(deptId).map(DeptDto::leaderUserId);
        }

        @Override
        public void validateDeptsExist(Collection<Long> ids) {
            if (ids != null && ids.stream().anyMatch(id -> id != ID)) {
                throw new BusinessException(FixtureError.MISSING);
            }
        }
    }

    private enum FixtureError implements ErrorCode {
        MISSING;

        @Override
        public int code() { return 1; }

        @Override
        public String message() { return "测试接口定义缺失"; }
    }
}
