import { useQuery } from '@tanstack/react-query';
import { apiGet } from './client';

export interface SimpleUser {
  id: string;
  nickname: string;
}

export interface SimpleDeptTreeNode {
  id: string;
  parentId: string;
  name: string;
  leaderUserId: string | null;
  sort: number;
  status: number;
  children: SimpleDeptTreeNode[];
}

export const sharedLookupKeys = {
  users: ['system', 'user', 'simple-list'] as const,
  deptTree: ['system', 'dept', 'simple-tree'] as const,
};

export function useSimpleUserList(enabled = true) {
  return useQuery({
    queryKey: sharedLookupKeys.users,
    queryFn: () => apiGet<SimpleUser[]>('/admin-api/system/user/simple-list'),
    staleTime: 60_000,
    enabled,
  });
}

export function useSimpleDeptTree(enabled = true) {
  return useQuery({
    queryKey: sharedLookupKeys.deptTree,
    queryFn: () => apiGet<SimpleDeptTreeNode[]>('/admin-api/system/dept/simple-tree'),
    staleTime: 60_000,
    enabled,
  });
}
