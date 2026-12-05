export const BOSS_ROLE_CODE = 'BOSS';

export function hasPermission(
  permissions: readonly string[] | undefined | null,
  required?: string,
): boolean {
  if (!required) {
    return true;
  }
  if (!permissions || permissions.length === 0) {
    return false;
  }
  return permissions.includes(required);
}

export function hasAnyPermission(
  permissions: readonly string[] | undefined | null,
  requiredList: readonly string[],
): boolean {
  if (requiredList.length === 0) {
    return true;
  }
  if (!permissions || permissions.length === 0) {
    return false;
  }
  return requiredList.some((perm) => permissions.includes(perm));
}

export function hasRole(
  roleCodes: readonly string[] | undefined | null,
  roleCode: string,
): boolean {
  if (!roleCodes || roleCodes.length === 0) {
    return false;
  }
  return roleCodes.includes(roleCode);
}

export function isBoss(roleCodes: readonly string[] | undefined | null): boolean {
  return hasRole(roleCodes, BOSS_ROLE_CODE);
}

export function hasBossPermission(
  roleCodes: readonly string[] | undefined | null,
  permissions: readonly string[] | undefined | null,
  requiredPermission?: string,
): boolean {
  return isBoss(roleCodes) && hasPermission(permissions, requiredPermission);
}
