import { useCallback, useEffect, useRef, useState } from 'react';

/**
 * Minuteur de session.js : décompte d'une seconde, `onExpire` appelé à 0 ; `restart()` repart du
 * total, `stop()` le fige (pendant l'envoi et l'affichage du feedback).
 */
export function useCountdown(total: number, onExpire: () => void) {
  const [seconds, setSeconds] = useState(total);
  const [running, setRunning] = useState(false);
  const expire = useRef(onExpire);
  useEffect(() => {
    expire.current = onExpire;
  }, [onExpire]);

  useEffect(() => {
    if (!running) return;
    const id = window.setInterval(() => {
      setSeconds((s) => {
        const next = s - 1;
        if (next <= 0) {
          setRunning(false);
          // L'envoi se fait hors de la mise à jour d'état.
          queueMicrotask(() => expire.current());
          return 0;
        }
        return next;
      });
    }, 1000);
    return () => window.clearInterval(id);
  }, [running]);

  const restart = useCallback(() => {
    setSeconds(total);
    setRunning(true);
  }, [total]);
  const stop = useCallback(() => setRunning(false), []);

  return { seconds, running, restart, stop };
}
