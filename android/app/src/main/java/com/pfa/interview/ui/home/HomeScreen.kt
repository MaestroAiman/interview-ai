package com.pfa.interview.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pfa.interview.R
import com.pfa.interview.core.ui.components.ShimmerBox
import com.pfa.interview.data.model.InterviewSession
import com.pfa.interview.ui.progress.ScoreTrendChart
import com.pfa.interview.ui.theme.*
import java.util.*

@Composable
fun HomeScreen(
    onStartInterview: () -> Unit,
    onSessionClick: (String, Boolean) -> Unit,
    onSeeAllHistory: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepNavy),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.logo_mark),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp)
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(SurfaceVariant)
                        .border(1.dp, NavyBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        (uiState.userName.firstOrNull() ?: 'U').uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        item {
            Column {
                Text(
                    "$greeting, ${uiState.userName.split(" ").firstOrNull() ?: uiState.userName}",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text("Ready to practice today?", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }

        item {
            if (uiState.isLoading) {
                ShimmerBox(modifier = Modifier.fillMaxWidth().height(70.dp), cornerRadius = 12.dp)
            } else {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = NavyCard),
                    border = BorderStroke(1.dp, NavyBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        HomeStatCell(
                            modifier = Modifier.weight(1f),
                            value = "${uiState.totalSessions}",
                            label = "Sessions"
                        )
                        Box(modifier = Modifier.width(1.dp).height(48.dp).background(NavyBorder))
                        HomeStatCell(
                            modifier = Modifier.weight(1f),
                            value = String.format("%.1f", uiState.averageScore),
                            label = "Avg Score"
                        )
                        Box(modifier = Modifier.width(1.dp).height(48.dp).background(NavyBorder))
                        HomeStatCell(
                            modifier = Modifier.weight(1f),
                            value = "${uiState.streakDays}",
                            label = "Streak"
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = NavyCard),
                border = BorderStroke(1.dp, NavyBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "New Interview", style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary, fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Technical", "HR", "Domain").forEach {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(SurfaceVariant)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(it, color = TextSecondary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onStartInterview,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                    ) {
                        Text("Start", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.Default.ArrowForward, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (uiState.scoreTrend.size >= 2) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = NavyCard),
                    border = BorderStroke(1.dp, NavyBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Progress", style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary, fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        ScoreTrendChart(data = uiState.scoreTrend, modifier = Modifier.fillMaxWidth().height(120.dp))
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Sessions", style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onSeeAllHistory) {
                    Text("See all", color = BlueLight)
                }
            }
        }

        if (uiState.isLoading) {
            items(3) { ShimmerBox(modifier = Modifier.fillMaxWidth().height(80.dp)) }
        } else if (uiState.recentSessions.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Assessment, null, tint = TextMuted, modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No sessions yet", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = onStartInterview) {
                            Text("Start your first interview", color = ElectricBlue)
                        }
                    }
                }
            }
        } else {
            items(uiState.recentSessions, key = { it.id }) { session ->
                SessionCard(
                    session = session,
                    onClick = { onSessionClick(session.id, session.status == "COMPLETED") }
                )
            }
        }

        if (uiState.dailyTip.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.Lightbulb, null, tint = Amber, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Daily Tip", style = MaterialTheme.typography.labelLarge, color = Amber)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(uiState.dailyTip, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeStatCell(modifier: Modifier, value: String, label: String) {
    Column(
        modifier = modifier.padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = TextPrimary, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun SessionCard(session: InterviewSession, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = NavyCard),
        border = BorderStroke(1.dp, NavyBorder),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(session.position.ifBlank { "Interview" }, style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TypeBadge(session.type)
                    Text(session.startedAt.take(10), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
            if (session.overallScore > 0) {
                Text(
                    String.format("%.1f", session.overallScore),
                    color = TextPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun TypeBadge(type: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceVariant)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(type.lowercase().replaceFirstChar { it.uppercase() },
            color = TextSecondary, style = MaterialTheme.typography.labelSmall)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0E1A)
@Composable
private fun HomeScreenPreview() {
    InterviewSimulatorTheme {
        HomeScreen(onStartInterview = {}, onSessionClick = { _, _ -> }, onSeeAllHistory = {})
    }
}
