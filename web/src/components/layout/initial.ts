/** Initiale de l'avatar : name.substring(0,1).toUpperCase() dans le legacy. */
export const initial = (name: string | null | undefined): string => (name ?? '').slice(0, 1).toUpperCase();
