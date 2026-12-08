import type { KeyboardEvent } from 'react';

/**
 * Props d'un élément cliquable non natif (cartes du legacy en <div onclick>) : même DOM et mêmes
 * classes, plus le rôle bouton et l'activation au clavier (Entrée, Espace).
 */
export function activate(onActivate: () => void) {
  return {
    role: 'button' as const,
    tabIndex: 0,
    onClick: onActivate,
    onKeyDown: (event: KeyboardEvent) => {
      if (event.key === 'Enter' || event.key === ' ') {
        event.preventDefault();
        onActivate();
      }
    },
  };
}
