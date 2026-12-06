package com.pfa.interview.core.ui.components

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import com.pfa.interview.ui.theme.ElectricBlue
import com.pfa.interview.ui.theme.NavyBorder
import com.pfa.interview.ui.theme.TextPrimary

/** Shared outlined-text-field color set used across Login/Register/Session/Profile. */
@Composable
fun authTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ElectricBlue,
    unfocusedBorderColor = NavyBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = ElectricBlue
)
