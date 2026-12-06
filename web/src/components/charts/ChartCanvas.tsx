import { useEffect, useRef, type CanvasHTMLAttributes } from 'react';
import type { Chart, ChartConfiguration } from 'chart.js';

interface Props extends CanvasHTMLAttributes<HTMLCanvasElement> {
  /** Configuration Chart.js ; un nouvel objet recrée le graphique. */
  config: ChartConfiguration | null;
}

/**
 * Canvas Chart.js créé et détruit dans un effet (comme initProgressCharts / initDashboardChart).
 * Chart.js (~200 ko) est chargé à la demande, dans son propre chunk, par les seules pages à graphique.
 */
export function ChartCanvas({ config, ...canvas }: Props) {
  const ref = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    const element = ref.current;
    if (!element || !config) return;
    let chart: Chart | undefined;
    let cancelled = false;
    void import('chart.js/auto').then(({ default: ChartJs }) => {
      if (!cancelled) chart = new ChartJs(element, config);
    });
    return () => {
      cancelled = true;
      chart?.destroy();
    };
  }, [config]);
  return <canvas ref={ref} {...canvas} />;
}
