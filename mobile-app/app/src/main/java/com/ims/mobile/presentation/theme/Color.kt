package com.ims.mobile.presentation.theme

import androidx.compose.ui.graphics.Color

// =============================================================================
// THE 3 USER-SPECIFIED THEMES & PRECISE COLOR RATIOS:
// Theme 1 (Rose Blush):   [#CB7087, #EDBECA, #FFD6DC, #FFF1E4]
// Theme 2 (Plum Sage):    [#774D78, #AF8EB1, #B7D0CC, #F1E3C4]
// Theme 3 (Midnight Teal):[#0B132B, #1C2541, #3A506B, #5BC0BE]
// =============================================================================

// --- THEME 1: ROSE BLUSH ---
val Rose1_Deep = Color(0xFFCB7087)       // Anchor / Primary
val Rose2_Medium = Color(0xFFEDBECA)     // Secondary
val Rose3_Mist = Color(0xFFFFD6DC)       // Card / Container
val Rose4_Cream = Color(0xFFFFF1E4)      // Canvas Background

// --- THEME 2: PLUM SAGE ---
val Plum1_Deep = Color(0xFF774D78)       // Anchor / Primary
val Plum2_Medium = Color(0xFFAF8EB1)     // Secondary
val Plum3_Sage = Color(0xFFB7D0CC)       // Card / Container
val Plum4_Almond = Color(0xFFF1E3C4)     // Canvas Background

// --- THEME 3: MIDNIGHT TEAL ---
val Midnight1_Dark = Color(0xFF0B132B)   // Anchor / Background Dark
val Midnight2_Slate = Color(0xFF1C2541)  // Card / Surface Dark
val Midnight3_Ocean = Color(0xFF3A506B)  // Border / Secondary
val Midnight4_Teal = Color(0xFF5BC0BE)   // High-impact Teal Accent

// =============================================================================
// SHARED FUNCTIONAL SEMANTIC COLORS (Calm, accessible, non-AI)
// =============================================================================
val SemanticSuccess = Color(0xFF16A34A)       // Crisp Green
val SemanticSuccessContainer = Color(0xFFDCFCE7)
val SemanticWarning = Color(0xFFD97706)       // Warm Amber
val SemanticWarningContainer = Color(0xFFFEF3C7)
val SemanticError = Color(0xFFDC2626)         // Soft Crimson
val SemanticErrorContainer = Color(0xFFFEE2E2)
val SemanticInfo = Color(0xFF0284C7)          // Ocean Sky
val SemanticInfoContainer = Color(0xFFE0F2FE)

// Backward compatibility aliases
val LightSuccess = SemanticSuccess
val LightSuccessContainer = SemanticSuccessContainer
val LightOnSuccessContainer = Color(0xFF14532D)
val LightWarning = SemanticWarning
val LightWarningContainer = SemanticWarningContainer
val LightOnWarningContainer = Color(0xFF78350F)
val LightError = SemanticError
val LightErrorContainer = SemanticErrorContainer
val LightOnErrorContainer = Color(0xFF7F1D1D)
val LightInfo = SemanticInfo
val LightInfoContainer = SemanticInfoContainer
val LightOnInfoContainer = Color(0xFF075985)

val DarkSuccess = Color(0xFF4ADE80)
val DarkSuccessContainer = Color(0xFF14532D)
val DarkOnSuccessContainer = Color(0xFFDCFCE7)
val DarkWarning = Color(0xFFFBBF24)
val DarkWarningContainer = Color(0xFF78350F)
val DarkOnWarningContainer = Color(0xFFFEF3C7)
val DarkError = Color(0xFFF87171)
val DarkErrorContainer = Color(0xFF7F1D1D)
val DarkOnErrorContainer = Color(0xFFFEE2E2)
val DarkInfo = Color(0xFF38BDF8)
val DarkInfoContainer = Color(0xFF0C4A6E)
val DarkOnInfoContainer = Color(0xFFE0F2FE)

val ReceivableDebitGreen = SemanticSuccess
val AdvanceCreditBlue = SemanticInfo
val AlertRed = SemanticError
val NeutralBadge = Color(0xFFE2E8F0)
val DarkNeutralBadge = Color(0xFF1E293B)
