package com.pfa.interview.ui.results

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pfa.interview.core.ui.components.CriteriaBarRow
import com.pfa.interview.core.ui.components.ScoreRing
import com.pfa.interview.core.ui.components.ShimmerBox
import com.pfa.interview.data.model.SessionSummary
import com.pfa.interview.data.remote.dto.QuestionReview
import com.pfa.interview.ui.theme.*

@Composable
fun ResultsScreen(
    sessionId: String,
    onPracticeAgain: () -> Unit,
    onGoHome: () -> Unit,
    viewModel: ResultsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(sessionId) { viewModel.loadResults(sessionId) }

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
                IconButton(onClick = onGoHome) {
                    Icon(Icons.Default.ArrowBack, "Home", tint = TextPrimary)
                }
                Text("Results", style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.size(48.dp))
            }
        }

        if (uiState.isLoading) {
            item { ShimmerBox(modifier = Modifier.fillMaxWidth().height(200.dp)) }
        } else if (uiState.results != null) {
            val results = uiState.results!!
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = NavyCard),
                    border = BorderStroke(1.dp, NavyBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        ScoreRing(score = results.overallScore, color = BlueLight, size = 88.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                results.position,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                results.type.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = NavyCard),
                    border = BorderStroke(1.dp, NavyBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Criteria", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        CriteriaBarRow("Relevance", results.relevanceAvg)
                        CriteriaBarRow("Clarity", results.clarityAvg)
                        CriteriaBarRow("Sentiment", results.sentimentAvg)
                    }
                }
            }

            item {
                Text("Question Review", style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary, fontWeight = FontWeight.SemiBold)
            }

            itemsIndexed(
                results.questionReviews,
                key = { index, review -> "$index-${review.question}" }
            ) { index, review ->
                QuestionReviewCard(review = review, index = index)
            }

            uiState.sessionSummary?.let { summary ->
                item {
                    SessionSummarySection(summary = summary)
                }
            }

            item {
                Button(
                    onClick = onPracticeAgain,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text("New Interview", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        } else if (uiState.error != null) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.ErrorOutline, null, tint = Rose, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(uiState.error!!, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { viewModel.loadResults(sessionId) }) {
                        Text("Retry", color = ElectricBlue)
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionSummarySection(summary: SessionSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Session Summary",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )

        if (summary.globalAssessment.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = NavyCard)
            ) {
                Text(
                    summary.globalAssessment,
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        val (readinessColor, readinessLabel) = when (summary.readinessLevel.lowercase()) {
            "ready" -> Emerald to "Ready"
            "not_ready" -> Rose to "Not Ready"
            else -> Amber to "Almost Ready"
        }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = readinessColor.copy(alpha = 0.15f)
        ) {
            Text(
                readinessLabel,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = readinessColor,
                fontWeight = FontWeight.Bold
            )
        }

        if (summary.topStrengths.isNotEmpty()) {
            SummaryListCard(
                title = "Top Strengths",
                titleColor = Emerald,
                containerColor = Emerald.copy(alpha = 0.08f),
                items = summary.topStrengths
            )
        }

        if (summary.priorityImprovements.isNotEmpty()) {
            SummaryListCard(
                title = "Priority Improvements",
                titleColor = Amber,
                containerColor = Amber.copy(alpha = 0.08f),
                items = summary.priorityImprovements
            )
        }

        if (summary.recommendedResources.isNotEmpty()) {
            SummaryListCard(
                title = "Recommended Resources",
                titleColor = ElectricBlue,
                containerColor = ElectricBlue.copy(alpha = 0.08f),
                items = summary.recommendedResources
            )
        }
    }
}

@Composable
private fun SummaryListCard(
    title: String,
    titleColor: Color,
    containerColor: Color,
    items: List<String>
) {
    var expanded by remember { mutableStateOf(true) }
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = titleColor, fontWeight = FontWeight.SemiBold)
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    null, tint = titleColor, modifier = Modifier.size(18.dp)
                )
            }
            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))
                items.forEach { item ->
                    Text("• $item", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun QuestionReviewCard(review: QuestionReview, index: Int) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(vertical = 10.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                String.format("%02d", index + 1),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            Text(
                review.question,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Text(
                String.format("%.1f", review.score),
                color = TextPrimary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium
            )
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                null, tint = TextMuted, modifier = Modifier.size(16.dp)
            )
        }
        if (expanded) {
            Spacer(modifier = Modifier.height(10.dp))
            Text("Your Answer", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Text(review.answer, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Feedback", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Text(review.feedback, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        HorizontalDivider(modifier = Modifier.padding(top = 10.dp), color = NavyBorder)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0E1A)
@Composable
private fun ResultsScreenPreview() {
    InterviewSimulatorTheme {
        Box(modifier = Modifier.fillMaxSize().background(DeepNavy), contentAlignment = Alignment.Center) {
            ScoreRing(score = 7.5f, color = BlueLight)
        }
    }
}
