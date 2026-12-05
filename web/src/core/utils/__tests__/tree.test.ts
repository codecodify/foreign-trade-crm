import { describe, expect, it } from 'vitest';
import { buildTree, collectDescendantIds, flattenTree } from '../tree';

interface Item {
  id: string;
  parentId: string;
  name: string;
  sort: number;
}

describe('tree utilities', () => {
  const flat: Item[] = [
    { id: '102', parentId: '100', name: '欧洲部', sort: 2 },
    { id: '100', parentId: '0', name: '总公司', sort: 1 },
    { id: '101', parentId: '100', name: '北美部', sort: 1 },
    { id: '1011', parentId: '101', name: '美东小组', sort: 1 },
  ];

  it('builds sorted tree and handles descendant collection and flattening', () => {
    const tree = buildTree(flat, '0');
    expect(tree).toHaveLength(1);
    expect(tree[0]!.name).toBe('总公司');
    expect(tree[0]!.children.map((c) => c.name)).toEqual(['北美部', '欧洲部']);
    expect(tree[0]!.children[0]!.children.map((c) => c.name)).toEqual(['美东小组']);

    expect(collectDescendantIds(tree[0]!, true)).toEqual(['100', '101', '1011', '102']);
    expect(collectDescendantIds(tree[0]!.children[0]!, false)).toEqual(['1011']);

    const flattened = flattenTree(tree);
    expect(flattened.map((f) => ({ id: f.node.id, depth: f.depth }))).toEqual([
      { id: '100', depth: 0 },
      { id: '101', depth: 1 },
      { id: '1011', depth: 2 },
      { id: '102', depth: 1 },
    ]);
  });

  it('keeps orphan nodes at root when filtered subset omits parent', () => {
    const subset: Item[] = [
      { id: '1011', parentId: '101', name: '美东小组', sort: 1 },
      { id: '102', parentId: '100', name: '欧洲部', sort: 2 },
    ];
    const tree = buildTree(subset, '0');
    expect(tree.map((n) => n.id)).toEqual(['1011', '102']);
  });
});
