import { describe, expect, it } from 'vitest';
import {
  hasAnyPermission,
  hasBossPermission,
  hasPermission,
  hasRole,
  isBoss,
} from '../permission';

describe('permission utilities', () => {
  it('checks single and any permissions cleanly', () => {
    const perms = ['customer:customer:query', 'customer:customer:create'];

    expect(hasPermission(perms, undefined)).toBe(true);
    expect(hasPermission(perms, 'customer:customer:query')).toBe(true);
    expect(hasPermission(perms, 'customer:customer:delete')).toBe(false);
    expect(hasPermission(null, 'customer:customer:query')).toBe(false);

    expect(
      hasAnyPermission(perms, ['customer:customer:delete', 'customer:customer:create']),
    ).toBe(true);
    expect(hasAnyPermission(perms, ['system:role:delete'])).toBe(false);
  });

  it('enforces dual BOSS role and permission checks', () => {
    const salesRoles = ['SALES_MANAGER'];
    const bossRoles = ['BOSS'];
    const perms = ['system:role:create', 'customer:pool-config:update'];

    expect(hasRole(salesRoles, 'SALES_MANAGER')).toBe(true);
    expect(isBoss(salesRoles)).toBe(false);
    expect(isBoss(bossRoles)).toBe(true);

    expect(hasBossPermission(salesRoles, perms, 'system:role:create')).toBe(false);
    expect(hasBossPermission(bossRoles, perms, 'system:role:create')).toBe(true);
    expect(hasBossPermission(bossRoles, perms, 'system:role:delete')).toBe(false);
  });
});
