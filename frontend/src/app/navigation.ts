import type { Component } from 'vue';
import { AppstoreOutlined, ProfileOutlined, SettingOutlined } from '@ant-design/icons-vue';

export interface NavChild {
  label: string;
  description: string;
  to: string;
  menuGroup: string;
}

export interface NavItem {
  id: string;
  label: string;
  icon: Component;
  children: NavChild[];
}

export const navigation: NavItem[] = [
  {
    id: 'warehouse',
    label: '仓库管理',
    icon: AppstoreOutlined,
    children: [
      {
        label: '仓库管理',
        description: '维护物料库存并办理出入库',
        to: '/warehouse',
        menuGroup: 'menu:warehouse',
      },
    ],
  },
  {
    id: 'stock-records',
    label: '台账管理',
    icon: ProfileOutlined,
    children: [
      {
        label: '台账管理',
        description: '查看全部出入库流水',
        to: '/stock-records',
        menuGroup: 'menu:stock-records',
      },
    ],
  },
  {
    id: 'system',
    label: '系统管理',
    icon: SettingOutlined,
    children: [
      {
        label: '人员配置',
        description: '维护人员与分配角色',
        to: '/system/basic/users',
        menuGroup: 'menu:basic-info',
      },
      {
        label: '角色配置',
        description: '配置角色与权限组',
        to: '/system/basic/roles',
        menuGroup: 'menu:basic-info',
      },
      {
        label: '权限组配置',
        description: '查看权限组与组内权限',
        to: '/system/basic/permission-groups',
        menuGroup: 'menu:basic-info',
      },
    ],
  },
];

/** 只保留当前账号权限组内的菜单。 */
export function filterNavigation(groups: string[]): NavItem[] {
  return navigation.flatMap((item) => {
    const children = item.children.filter((child) => groups.includes(child.menuGroup));
    return children.length ? [{ ...item, children }] : [];
  });
}

/** 登录后落到第一个有权限的页面。 */
export function getFirstPage(groups: string[]): string {
  return filterNavigation(groups)[0]?.children[0]?.to ?? '/forbidden';
}
