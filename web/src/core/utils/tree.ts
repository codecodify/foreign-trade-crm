export interface TreeInputNode {
  id: string;
  parentId?: string | null;
  sort?: number;
}

export type TreeNode<T> = T & {
  children: TreeNode<T>[];
};

export function buildTree<T extends TreeInputNode>(
  items: readonly T[],
  rootParentId = '0',
): TreeNode<T>[] {
  const nodeMap = new Map<string, TreeNode<T>>();
  for (const item of items) {
    nodeMap.set(item.id, { ...item, children: [] });
  }

  const roots: TreeNode<T>[] = [];
  for (const item of items) {
    const node = nodeMap.get(item.id)!;
    const pid = item.parentId ?? rootParentId;
    if (pid === rootParentId || !nodeMap.has(pid) || pid === item.id) {
      roots.push(node);
    } else {
      nodeMap.get(pid)!.children.push(node);
    }
  }

  const sortRecursive = (nodes: TreeNode<T>[]) => {
    nodes.sort((a, b) => {
      const sortDiff = (a.sort ?? 0) - (b.sort ?? 0);
      if (sortDiff !== 0) {
        return sortDiff;
      }
      return a.id.localeCompare(b.id);
    });
    for (const node of nodes) {
      if (node.children.length > 0) {
        sortRecursive(node.children);
      }
    }
  };

  sortRecursive(roots);
  return roots;
}

export function collectDescendantIds<T extends { id: string; children?: T[] }>(
  node: T,
  includeSelf = true,
): string[] {
  const result: string[] = [];
  if (includeSelf) {
    result.push(node.id);
  }
  for (const child of node.children ?? []) {
    result.push(...collectDescendantIds(child, true));
  }
  return result;
}

export interface FlattenedTreeNode<T> {
  node: T;
  depth: number;
}

export function flattenTree<T extends { id: string; children?: T[] }>(
  nodes: readonly T[],
  depth = 0,
): FlattenedTreeNode<T>[] {
  const result: FlattenedTreeNode<T>[] = [];
  for (const node of nodes) {
    result.push({ node, depth });
    if (node.children && node.children.length > 0) {
      result.push(...flattenTree(node.children, depth + 1));
    }
  }
  return result;
}
