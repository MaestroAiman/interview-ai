package com.pfa.interview.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pfa.interview.R
import com.pfa.interview.core.ui.components.GlassBeamCard
import com.pfa.interview.core.ui.components.authTextFieldColors
import com.pfa.interview.ui.theme.*

@Composable
fun RegisterScreen(
    onNavigateToLogin: () -> Unit,
    onRegisterSuccess: () -> Unit,
    viewModel: RegisterViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) onRegisterSuccess()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(DeepNavy, NavyCard)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            GlassBeamCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(28.dp, 32.dp, 28.dp, 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.logo_mark),
                        contentDescription = "InterviewAI",
                        modifier = Modifier
                            .size(56.dp)
                            .align(Alignment.CenterHorizontally)
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Create your account",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Simulated interviews, detailed feedback on every answer",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    OutlinedTextField(
                        value = uiState.name,
                        onValueChange = viewModel::onNameChange,
                        label = { Text("Full Name", color = TextSecondary) },
                        leadingIcon = { Icon(Icons.Default.Person, null, tint = TextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = authTextFieldColors()
                    )

                    OutlinedTextField(
                        value = uiState.email,
                        onValueChange = viewModel::onEmailChange,
                        label = { Text("Email", color = TextSecondary) },
                        leadingIcon = { Icon(Icons.Default.Email, null, tint = TextSecondary) },
                        trailingIcon = {
                            if (uiState.email.contains("@") && uiState.email.contains(".")) {
                                Icon(Icons.Default.CheckCircle, null, tint = BlueLight)
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = authTextFieldColors()
                    )

                    var passwordVisible by remember { mutableStateOf(false) }
                    OutlinedTextField(
                        value = uiState.password,
                        onValueChange = viewModel::onPasswordChange,
                        label = { Text("Password", color = TextSecondary) },
                        leadingIcon = { Icon(Icons.Default.Lock, null, tint = TextSecondary) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    null, tint = TextSecondary
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = authTextFieldColors()
                    )

                    if (uiState.password.isNotEmpty()) {
                        PasswordStrengthBar(strength = uiState.passwordStrength)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = uiState.termsAccepted,
                            onCheckedChange = viewModel::onTermsToggle,
                            colors = CheckboxDefaults.colors(checkedColor = ElectricBlue)
                        )
                        Text("I agree to the ", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        Text("Terms & Conditions", color = TextPrimary, style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium)
                    }

                    AnimatedVisibility(visible = uiState.error != null) {
                        uiState.error?.let {
                            Text(it, color = Rose, style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }
                    }

                    val isFormValid = uiState.name.isNotBlank() && uiState.email.isNotBlank() &&
                            uiState.password.length >= 6 && uiState.termsAccepted

                    Button(
                        onClick = viewModel::register,
                        enabled = isFormValid && !uiState.isLoading,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TextPrimary,
                            disabledContainerColor = NavyBorder
                        )
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(color = DeepNavy, modifier = Modifier.size(20.dp))
                        } else {
                            Text("Create my account", color = DeepNavy, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text("Already have an account? ", color = TextSecondary.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                        Text("Sign in", color = TextPrimary, style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onNavigateToLogin() })
                    }
                }
            }
        }
    }
}

@Composable
private fun PasswordStrengthBar(strength: PasswordStrength) {
    val (color, label) = when (strength) {
        PasswordStrength.NONE -> Pair(TextMuted, "")
        PasswordStrength.WEAK -> Pair(Rose, "Weak")
        PasswordStrength.FAIR -> Pair(Amber, "Fair")
        PasswordStrength.STRONG -> Pair(Emerald, "Strong")
        PasswordStrength.VERY_STRONG -> Pair(EmeraldLight, "Very Strong")
    }
    val bars = when (strength) {
        PasswordStrength.NONE -> 0
        PasswordStrength.WEAK -> 1
        PasswordStrength.FAIR -> 2
        PasswordStrength.STRONG -> 3
        PasswordStrength.VERY_STRONG -> 4
    }
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(4) { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .background(
                            if (index < bars) color else NavyBorder,
                            RoundedCornerShape(2.dp)
                        )
                )
            }
        }
        if (label.isNotEmpty()) {
            Text(label, color = color, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0E1A)
@Composable
private fun RegisterScreenPreview() {
    InterviewSimulatorTheme {
        RegisterScreen(onNavigateToLogin = {}, onRegisterSuccess = {})
    }
}
