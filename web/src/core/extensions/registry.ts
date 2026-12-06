import type { ComponentType, ReactNode } from 'react';
import type { LucideIcon } from 'lucide-react';

export interface NavItemExtension {
  id: string;
  group:
    | 'workspace'
    | 'customer'
    | 'activity'
    | 'product'
    | 'trade'
    | 'fulfillment'
    | 'system';
  label: string;
  path: string;
  icon?: LucideIcon;
  permission?: string;
  order?: number;
}

export interface RouteExtension {
  path: string;
  element: ReactNode;
  permission?: string;
}

export interface CustomerDetailTabSlot {
  id: string;
  label: string;
  order?: number;
  permission?: string;
  render: (ctx: { customerId: string; readOnly: boolean }) => ReactNode;
}

export interface AiAssistantSlotProps {
  bizType: string;
  bizId: string;
}

export interface FrontendExtension {
  id: string;
  navItems?: NavItemExtension[];
  routes?: RouteExtension[];
  customerDetailTabs?: CustomerDetailTabSlot[];
  aiAssistantSlot?: ComponentType<AiAssistantSlotProps>;
}

class ExtensionRegistry {
  private readonly extensions: FrontendExtension[] = [];

  register(extension: FrontendExtension): void {
    if (this.extensions.some((item) => item.id === extension.id)) {
      return;
    }
    this.extensions.push(extension);
  }

  getNavItems(): NavItemExtension[] {
    return this.extensions
      .flatMap((ext) => ext.navItems ?? [])
      .sort((a, b) => (a.order ?? 100) - (b.order ?? 100));
  }

  getRoutes(): RouteExtension[] {
    return this.extensions.flatMap((ext) => ext.routes ?? []);
  }

  getCustomerDetailTabs(): CustomerDetailTabSlot[] {
    return this.extensions
      .flatMap((ext) => ext.customerDetailTabs ?? [])
      .sort((a, b) => (a.order ?? 100) - (b.order ?? 100));
  }

  getAiAssistantSlots(): ComponentType<AiAssistantSlotProps>[] {
    return this.extensions
      .map((ext) => ext.aiAssistantSlot)
      .filter((slot): slot is ComponentType<AiAssistantSlotProps> => Boolean(slot));
  }
}

export const extensionRegistry = new ExtensionRegistry();
