package com.codecodify.crm.core.modules.product.category.domain.model;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.product.ProductErrorCodes;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 产品分类领域聚合根：
 * 内聚名称与编码规范化、父子层级环路检测、祖级路径重算及最大深度（8 层）校验。
 */
public final class ProductCategory {

    public static final long ROOT_PARENT_ID = 0L;
    public static final String ROOT_ANCESTORS = "0";
    public static final int MAX_NAME_LENGTH = 64;
    public static final int MAX_CODE_LENGTH = 64;
    public static final int MAX_TREE_DEPTH = 8;
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Z0-9_-]{1,64}$");

    public enum Change {
        PARENT,
        NAME,
        CODE,
        OWNER_USER_ID,
        SORT,
        STATUS
    }

    private final Long id;
    private long parentId;
    private String ancestors;
    private String name;
    private String code;
    private Long ownerUserId;
    private int sort;
    private CategoryStatus status;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private ProductCategory(
            Long id,
            long parentId,
            String ancestors,
            String name,
            String code,
            Long ownerUserId,
            int sort,
            CategoryStatus status) {
        if (parentId < 0L) {
            throw new InvalidParameterException("parentId 不能为负数");
        }
        if (ancestors == null || ancestors.isBlank()) {
            throw new InvalidParameterException("ancestors 不能为空");
        }
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        this.id = id;
        this.parentId = parentId;
        this.ancestors = ancestors.trim();
        this.name = requireValidName(name);
        this.code = normalizeAndValidateCode(code);
        this.ownerUserId = ownerUserId;
        this.sort = sort;
        this.status = Objects.requireNonNull(status, "status 不能为空");
        validateDepth(this.ancestors);
    }

    /** 构造新建的产品分类。 */
    public static ProductCategory create(
            long parentId,
            String parentAncestors,
            String name,
            String code,
            Long ownerUserId,
            Integer sort,
            CategoryStatus status) {
        String resolvedAncestors = parentId == ROOT_PARENT_ID
                ? ROOT_ANCESTORS
                : parentAncestors + "," + parentId;
        return new ProductCategory(
                null,
                parentId,
                resolvedAncestors,
                name,
                code,
                ownerUserId,
                sort == null ? 0 : sort,
                status == null ? CategoryStatus.ENABLED : status);
    }

    /** 从持久化行恢复产品分类聚合根。 */
    public static ProductCategory restore(
            long id,
            long parentId,
            String ancestors,
            String name,
            String code,
            Long ownerUserId,
            int sort,
            CategoryStatus status) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return new ProductCategory(id, parentId, ancestors, name, code, ownerUserId, sort, status);
    }

    /**
     * 调整父分类并重算祖级路径：
     * 若新父分类为自身或自身の子孙分类，抛出 CATEGORY_CYCLE_DETECTED。
     */
    public void moveToParent(long newParentId, String newParentAncestors) {
        if (newParentId < 0L) {
            throw new InvalidParameterException("parentId 不能为负数");
        }
        long selfId = persistedId();
        if (newParentId == selfId || containsAncestorId(newParentAncestors, selfId)) {
            throw new BusinessException(ProductErrorCodes.CATEGORY_CYCLE_DETECTED);
        }
        String newAncestors = newParentId == ROOT_PARENT_ID
                ? ROOT_ANCESTORS
                : newParentAncestors + "," + newParentId;
        validateDepth(newAncestors);
        if (this.parentId != newParentId || !Objects.equals(this.ancestors, newAncestors)) {
            this.parentId = newParentId;
            this.ancestors = newAncestors;
            this.changes.add(Change.PARENT);
        }
    }

    /** 局部更新分类名称、编码、产品线负责人、排序与状态。 */
    public void update(
            FieldChange<String> nameChange,
            FieldChange<String> codeChange,
            FieldChange<Long> ownerUserIdChange,
            FieldChange<Integer> sortChange,
            FieldChange<Integer> statusChange) {
        nameChange.ifSupplied(rawName -> {
            String newName = requireValidName(rawName);
            if (!Objects.equals(this.name, newName)) {
                this.name = newName;
                this.changes.add(Change.NAME);
            }
        });
        codeChange.ifSupplied(rawCode -> {
            String newCode = normalizeAndValidateCode(rawCode);
            if (!Objects.equals(this.code, newCode)) {
                this.code = newCode;
                this.changes.add(Change.CODE);
            }
        });
        ownerUserIdChange.ifSupplied(newOwnerId -> {
            if (newOwnerId != null && newOwnerId <= 0L) {
                throw new InvalidParameterException("ownerUserId 必须大于 0");
            }
            if (!Objects.equals(this.ownerUserId, newOwnerId)) {
                this.ownerUserId = newOwnerId;
                this.changes.add(Change.OWNER_USER_ID);
            }
        });
        sortChange.ifSupplied(newSort -> {
            if (newSort == null) {
                throw new InvalidParameterException("sort 不能为空");
            }
            if (this.sort != newSort) {
                this.sort = newSort;
                this.changes.add(Change.SORT);
            }
        });
        statusChange.ifSupplied(rawStatus -> {
            if (rawStatus == null) {
                throw new InvalidParameterException("status 不能为空");
            }
            CategoryStatus newStatus = CategoryStatus.fromCode(rawStatus);
            if (this.status != newStatus) {
                this.status = newStatus;
                this.changes.add(Change.STATUS);
            }
        });
    }

    /** 构造本分类作为父节点时，其直接子节点应持有的 ancestors 路径。 */
    public String childAncestors() {
        return this.ancestors + "," + persistedId();
    }

    public Long id() {
        return id;
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("未持久化分类尚未分配 ID");
        }
        return id;
    }

    public long parentId() {
        return parentId;
    }

    public String ancestors() {
        return ancestors;
    }

    public String name() {
        return name;
    }

    public String code() {
        return code;
    }

    public Long ownerUserId() {
        return ownerUserId;
    }

    public int sort() {
        return sort;
    }

    public CategoryStatus status() {
        return status;
    }

    public Set<Change> changes() {
        return changes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(changes));
    }

    public static String normalizeAndValidateCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("分类编码 code 不能为空");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!CODE_PATTERN.matcher(normalized).matches()) {
            throw new InvalidParameterException("分类编码仅允许 1..64 位字母、数字、连字符(-)或下划线(_)");
        }
        return normalized;
    }

    private static String requireValidName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("分类名称 name 不能为空");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new InvalidParameterException("分类名称长度不能超过 " + MAX_NAME_LENGTH + " 个字符");
        }
        return trimmed;
    }

    private static boolean containsAncestorId(String ancestors, long targetId) {
        if (ancestors == null || ancestors.isBlank()) {
            return false;
        }
        String targetText = Long.toString(targetId);
        return Arrays.asList(ancestors.split(",")).contains(targetText);
    }

    private static void validateDepth(String ancestors) {
        int depth = ancestors.split(",").length;
        if (depth > MAX_TREE_DEPTH) {
            throw new InvalidParameterException("产品分类树层级深度不能超过 " + MAX_TREE_DEPTH + " 层");
        }
    }
}
