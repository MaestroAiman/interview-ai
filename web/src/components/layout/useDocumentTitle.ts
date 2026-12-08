import { useEffect } from 'react';
import { useMatches } from 'react-router';

export interface RouteHandle {
  /** Titre de l'onglet, repris du <ui:define name="pageTitle"> de la vue JSF. */
  title?: string;
}

/** Applique le titre de la route la plus profonde qui en déclare un. */
export function useDocumentTitle() {
  const matches = useMatches();
  const title = [...matches]
    .reverse()
    .map((m) => (m.handle as RouteHandle | undefined)?.title)
    .find(Boolean);
  useEffect(() => {
    document.title = title ?? 'InterviewAI';
  }, [title]);
}
