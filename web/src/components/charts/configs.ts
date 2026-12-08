// Options exactes de legacy/src/main/webapp/resources/js/charts.js.
import type { ChartConfiguration } from 'chart.js/auto';

const TICK = { color: '#94A3B8' };
const GRID = { color: '#1F2937' };

export function dashboardLineConfig(labels: string[], scores: number[]): ChartConfiguration<'line'> {
  return {
    type: 'line',
    data: {
      labels,
      datasets: [
        {
          label: 'Score',
          data: scores,
          fill: true,
          borderColor: '#60A5FA',
          backgroundColor: 'rgba(59,130,246,0.15)',
          tension: 0.35,
          pointRadius: 3,
          pointBackgroundColor: '#60A5FA',
        },
      ],
    },
    options: {
      scales: {
        y: { min: 0, max: 10, ticks: TICK, grid: GRID },
        x: { ticks: TICK, grid: { display: false } },
      },
      plugins: { legend: { display: false } },
      responsive: true,
      maintainAspectRatio: false,
    },
  };
}

export function progressLineConfig(labels: string[], scores: number[]): ChartConfiguration<'line'> {
  return {
    type: 'line',
    data: {
      labels,
      datasets: [
        {
          label: 'Overall Score',
          data: scores,
          fill: true,
          borderColor: '#3B82F6',
          backgroundColor: 'rgba(59,130,246,0.1)',
          tension: 0.4,
          pointRadius: 4,
          pointBackgroundColor: '#3B82F6',
        },
      ],
    },
    options: {
      scales: {
        y: { min: 0, max: 10, ticks: TICK, grid: GRID },
        x: { ticks: TICK, grid: GRID },
      },
      plugins: { legend: { labels: TICK } },
      responsive: true,
    },
  };
}

export const barColor = (s: number): string =>
  s >= 7 ? 'rgba(16,185,129,0.6)' : s >= 5 ? 'rgba(245,158,11,0.6)' : 'rgba(244,63,94,0.6)';

export function progressBarConfig(labels: string[], scores: number[]): ChartConfiguration<'bar'> {
  return {
    type: 'bar',
    data: {
      labels,
      datasets: [
        { label: 'Session Score', data: scores, backgroundColor: scores.map(barColor), borderRadius: 6 },
      ],
    },
    options: {
      scales: {
        y: { min: 0, max: 10, ticks: TICK, grid: GRID },
        x: { ticks: TICK, grid: { display: false } },
      },
      plugins: { legend: { labels: TICK } },
      responsive: true,
    },
  };
}
