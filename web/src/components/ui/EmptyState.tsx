import type { ReactNode } from 'react';
import { Icon } from './Icon';

/** .empty-state du legacy, avec l'icône en option (style en ligne repris en classe). */
export function EmptyState({ icon, children }: { icon?: string; children: ReactNode }) {
  return (
    <div className="empty-state">
      {icon && <Icon name={icon} className="empty-state-icon" />}
      {children}
    </div>
  );
}
