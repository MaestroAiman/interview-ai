// Chart.js helpers for results and progress pages

let progressLineChartInstance = null
let progressBarChartInstance = null

function initProgressCharts(scores, labels) {
    if (progressLineChartInstance) { progressLineChartInstance.destroy(); progressLineChartInstance = null }
    if (progressBarChartInstance)  { progressBarChartInstance.destroy();  progressBarChartInstance  = null }

    const lineCtx = document.getElementById('progressChart')
    if (lineCtx && scores.length > 0) {
        progressLineChartInstance = new Chart(lineCtx, {
            type: 'line',
            data: {
                labels: labels,
                datasets: [{
                    label: 'Overall Score',
                    data: scores,
                    fill: true,
                    borderColor: '#3B82F6',
                    backgroundColor: 'rgba(59,130,246,0.1)',
                    tension: 0.4,
                    pointRadius: 4,
                    pointBackgroundColor: '#3B82F6'
                }]
            },
            options: {
                scales: {
                    y: { min: 0, max: 10, ticks: { color: '#94A3B8' }, grid: { color: '#1F2937' } },
                    x: { ticks: { color: '#94A3B8' }, grid: { color: '#1F2937' } }
                },
                plugins: { legend: { labels: { color: '#94A3B8' } } },
                responsive: true
            }
        })
    }

    const barCtx = document.getElementById('barChart')
    if (barCtx && scores.length > 0) {
        progressBarChartInstance = new Chart(barCtx, {
            type: 'bar',
            data: {
                labels: labels,
                datasets: [{
                    label: 'Session Score',
                    data: scores,
                    backgroundColor: scores.map(s =>
                        s >= 7 ? 'rgba(16,185,129,0.6)' :
                        s >= 5 ? 'rgba(245,158,11,0.6)' : 'rgba(244,63,94,0.6)'),
                    borderRadius: 6
                }]
            },
            options: {
                scales: {
                    y: { min: 0, max: 10, ticks: { color: '#94A3B8' }, grid: { color: '#1F2937' } },
                    x: { ticks: { color: '#94A3B8' }, grid: { display: false } }
                },
                plugins: { legend: { labels: { color: '#94A3B8' } } },
                responsive: true
            }
        })
    }
}

let dashboardChartInstance = null
let dashboardChartFullScores = []
let dashboardChartFullLabels = []

function initDashboardChart(canvasId, labels, scores) {
    const ctx = document.getElementById(canvasId)
    if (!ctx || !scores || scores.length === 0) return
    if (dashboardChartInstance) { dashboardChartInstance.destroy(); dashboardChartInstance = null }
    dashboardChartFullLabels = labels
    dashboardChartFullScores = scores
    dashboardChartInstance = new Chart(ctx, {
        type: 'line',
        data: {
            labels: labels,
            datasets: [{
                label: 'Score',
                data: scores,
                fill: true,
                borderColor: '#60A5FA',
                backgroundColor: 'rgba(59,130,246,0.15)',
                tension: 0.35,
                pointRadius: 3,
                pointBackgroundColor: '#60A5FA'
            }]
        },
        options: {
            scales: {
                y: { min: 0, max: 10, ticks: { color: '#94A3B8' }, grid: { color: '#1F2937' } },
                x: { ticks: { color: '#94A3B8' }, grid: { display: false } }
            },
            plugins: { legend: { display: false } },
            responsive: true,
            maintainAspectRatio: false
        }
    })
}

function filterDashboardChart(range) {
    if (!dashboardChartInstance) return
    const n = range === 'all'
        ? dashboardChartFullScores.length
        : Math.min(parseInt(range, 10), dashboardChartFullScores.length)
    dashboardChartInstance.data.labels = dashboardChartFullLabels.slice(0, n)
    dashboardChartInstance.data.datasets[0].data = dashboardChartFullScores.slice(0, n)
    dashboardChartInstance.update()
}
