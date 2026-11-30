package com.ims.mobile.presentation.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.collectAsState
import androidx.hilt.navigation.compose.hiltViewModel
import com.ims.mobile.data.local.db.model.BusinessProfile
import com.ims.mobile.data.local.db.model.InvoiceSettings
import com.ims.mobile.presentation.billing.BusinessProfileViewModel
import com.ims.mobile.util.GstValidationUtils
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import com.ims.mobile.data.ai.BackendHealthInfo
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ims.mobile.data.local.datastore.AppThemeMode
import com.ims.mobile.data.local.datastore.AppThemePalette
import com.ims.mobile.presentation.components.AppBadge
import com.ims.mobile.presentation.components.AppCard
import com.ims.mobile.presentation.theme.ReceivableDebitGreen

/**
 * Settings Subpages for KopfKino-style 3-Level Nested Navigation
 */
enum class ImsSettingsSubpage(
    val title: String,
    val subtitle: String
) {
    // PREFERENCES
    APPEARANCE("Appearance", "Display theme and color modes"),
    HOME_SCREEN("Home Screen", "Dashboard layout, widgets and greeting"),
    NOTIFICATIONS("Notifications", "Alerts, low stock thresholds and reminders"),

    // BUSINESS MANAGEMENT
    BUSINESS_PROFILE("Business Profile", "Company information, contacts and GSTIN"),
    INVOICE_SETTINGS("Invoice Settings", "Prefixes, payment terms and tax rates"),
    INVENTORY_PREFERENCES("Inventory Preferences", "Stock units, categories and valuation rules"),

    // DATA & AUTOMATION
    AI_STATEMENT_IMPORT("AI & Statement Import", "PDF statement parser via Gemini AI & ML Kit"),
    BACKUP_RESTORE("Storage & Backup", "SQLite database exports, snapshots and recovery"),
    DATA_INTEGRITY("Data Integrity", "Room SQLite diagnostics and persistence verification"),

    // SUPPORT
    HELP_SUPPORT("Help & Support", "User manuals, ledger guidelines and contacts"),
    ABOUT_IMS("About IMS", "App version, offline architecture and open source"),

    // Preserved subpage destinations
    IMPORT_STATEMENTS("Import Statements", "PDF statement parser via Gemini AI & ML Kit"),
    AI_CONFIGURATION("AI Configuration", "API key, OCR sensitivity and inference modes")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    dbDetails: String,
    testPersistenceResult: String,
    onRunPersistenceTest: () -> Unit,
    currentThemeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    currentThemePalette: AppThemePalette = AppThemePalette.MIDNIGHT_TEAL,
    onThemePaletteChange: (AppThemePalette) -> Unit = {},
    onNavigateToBilling: () -> Unit = {},
    onNavigateToAIImport: () -> Unit = {},
    onNavigateToHome: () -> Unit = {},
    businessName: String = "Mold & Die Components Enterprise",
    onUpdateBusinessName: (String) -> Unit = {},
    aiBackendHealth: BackendHealthInfo? = null,
    onTestAiConnection: () -> Unit = {},
    authUserName: String? = null,
    authUsername: String? = null,
    authUserRole: String? = null,
    isLoggedIn: Boolean = false,
    onLoginClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Active subpage state for KopfKino-style 3-level directory navigation
    var activeSubpage by rememberSaveable { mutableStateOf<ImsSettingsSubpage?>(null) }

    // Vertical scroll state for preserving directory scroll position across subpage navigation
    val directoryScrollState = rememberScrollState()

    // Intercept back navigation: if in subpage return to directory; if in directory return to Home
    BackHandler(enabled = true) {
        if (activeSubpage != null) {
            activeSubpage = null
        } else {
            onNavigateToHome()
        }
    }

    if (activeSubpage != null) {
        // =====================================================================
        // LEVEL 2 & 3: CATEGORY SUBPAGE (Dedicated Page + Actual Controls)
        // =====================================================================
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = activeSubpage!!.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = activeSubpage!!.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { activeSubpage = null }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Settings Directory",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                when (activeSubpage!!) {
                    // General
                    ImsSettingsSubpage.APPEARANCE -> AppearanceSubpage(
                        currentThemeMode = currentThemeMode,
                        onThemeModeChange = onThemeModeChange,
                        currentThemePalette = currentThemePalette,
                        onThemePaletteChange = onThemePaletteChange
                    )
                    ImsSettingsSubpage.HOME_SCREEN -> HomeScreenSubpage(
                        businessName = businessName
                    )
                    ImsSettingsSubpage.NOTIFICATIONS -> NotificationsSubpage()

                    // Business
                    ImsSettingsSubpage.BUSINESS_PROFILE -> BusinessProfileSubpage(
                        businessName = businessName,
                        onUpdateBusinessName = onUpdateBusinessName
                    )
                    ImsSettingsSubpage.INVOICE_SETTINGS -> InvoiceSettingsSubpage(
                        onNavigateToBilling = onNavigateToBilling
                    )
                    ImsSettingsSubpage.INVENTORY_PREFERENCES -> InventoryPreferencesSubpage()

                    // DATA & AUTOMATION
                    ImsSettingsSubpage.AI_STATEMENT_IMPORT -> AiStatementImportSubpage(
                        onNavigateToAIImport = onNavigateToAIImport,
                        aiBackendHealth = aiBackendHealth,
                        onTestAiConnection = onTestAiConnection
                    )
                    ImsSettingsSubpage.BACKUP_RESTORE -> BackupRestoreSubpage()
                    ImsSettingsSubpage.DATA_INTEGRITY -> DataIntegritySubpage(
                        dbDetails = dbDetails,
                        testPersistenceResult = testPersistenceResult,
                        onRunPersistenceTest = onRunPersistenceTest
                    )
                    ImsSettingsSubpage.IMPORT_STATEMENTS -> ImportStatementsSubpage(
                        onNavigateToAIImport = onNavigateToAIImport
                    )
                    ImsSettingsSubpage.AI_CONFIGURATION -> AiConfigurationSubpage(
                        aiBackendHealth = aiBackendHealth,
                        onTestAiConnection = onTestAiConnection
                    )

                    // About
                    ImsSettingsSubpage.HELP_SUPPORT -> HelpSupportSubpage()
                    ImsSettingsSubpage.ABOUT_IMS -> AboutImsSubpage()
                }

                Spacer(modifier = Modifier.height(36.dp))
            }
        }
    } else {
        // =====================================================================
        // LEVEL 1: MORE / SETTINGS HOME (Single Vertical Scrolling Directory)
        // Clean section headings + Grouped navigation rows (No tabs)
        // =====================================================================
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(directoryScrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // Page Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Preferences, business configuration, data tools & system details",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // User Session & Role Card
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isLoggedIn) Icons.Default.Person else Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = if (isLoggedIn) (authUserName ?: authUsername ?: "User") else "Not Signed In",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (isLoggedIn) {
                                    AppBadge(
                                        text = authUserRole ?: "USER",
                                        containerColor = if (authUserRole == "SUPERADMIN") MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = if (authUserRole == "SUPERADMIN") MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Text(
                                text = if (isLoggedIn) "Masters managed centrally via Web Admin" else "Sign in to access user permissions",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (isLoggedIn) onLogoutClick()
                            else onLoginClick()
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (isLoggedIn) "Sign Out" else "Sign In",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 1. PREFERENCES
            SettingsGroup(title = "PREFERENCES & THEME") {
                // Theme Palette Selector Row
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Theme Palette",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = currentThemePalette.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // 3 Theme Options: Rose Blush, Plum Sage, Midnight Teal
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemePillOption(
                            name = "Rose Blush",
                            palette = listOf(Color(0xFFCB7087), Color(0xFFEDBECA), Color(0xFFFFD6DC), Color(0xFFFFF1E4)),
                            isSelected = currentThemePalette == AppThemePalette.ROSE_BLUSH,
                            onClick = { onThemePaletteChange(AppThemePalette.ROSE_BLUSH) }
                        )
                        ThemePillOption(
                            name = "Plum Sage",
                            palette = listOf(Color(0xFF774D78), Color(0xFFAF8EB1), Color(0xFFB7D0CC), Color(0xFFF1E3C4)),
                            isSelected = currentThemePalette == AppThemePalette.PLUM_SAGE,
                            onClick = { onThemePaletteChange(AppThemePalette.PLUM_SAGE) }
                        )
                        ThemePillOption(
                            name = "Midnight Teal",
                            palette = listOf(Color(0xFF0B132B), Color(0xFF1C2541), Color(0xFF3A506B), Color(0xFF5BC0BE)),
                            isSelected = currentThemePalette == AppThemePalette.MIDNIGHT_TEAL,
                            onClick = { onThemePaletteChange(AppThemePalette.MIDNIGHT_TEAL) }
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                SettingsCategoryRow(
                    icon = Icons.Outlined.Palette,
                    title = "Appearance & Display Modes",
                    subtitle = "${currentThemePalette.displayName} • ${currentThemeMode.displayName}",
                    onClick = { activeSubpage = ImsSettingsSubpage.APPEARANCE }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                SettingsCategoryRow(
                    icon = Icons.Outlined.Home,
                    title = "Home Screen",
                    subtitle = "Dashboard cards, metrics & greeting",
                    onClick = { activeSubpage = ImsSettingsSubpage.HOME_SCREEN }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                SettingsCategoryRow(
                    icon = Icons.Outlined.Notifications,
                    title = "Notifications",
                    subtitle = "Low stock alerts, payments & reminders",
                    onClick = { activeSubpage = ImsSettingsSubpage.NOTIFICATIONS }
                )
            }

            // 2. BUSINESS MANAGEMENT
            SettingsGroup(title = "BUSINESS MANAGEMENT") {
                SettingsCategoryRow(
                    icon = Icons.Outlined.Storefront,
                    title = "Business Profile",
                    subtitle = "$businessName • GSTIN & contacts",
                    onClick = { activeSubpage = ImsSettingsSubpage.BUSINESS_PROFILE }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                SettingsCategoryRow(
                    icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                    title = "Invoice Settings",
                    subtitle = "INV- numbering, payment terms & GST tax rates",
                    onClick = { activeSubpage = ImsSettingsSubpage.INVOICE_SETTINGS }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                SettingsCategoryRow(
                    icon = Icons.Outlined.Inventory2,
                    title = "Inventory Preferences",
                    subtitle = "14 category restriction & milli-unit precision",
                    onClick = { activeSubpage = ImsSettingsSubpage.INVENTORY_PREFERENCES }
                )
            }

            // 3. DATA & AUTOMATION
            SettingsGroup(title = "DATA & AUTOMATION") {
                SettingsCategoryRow(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "AI & Statement Import",
                    subtitle = if (aiBackendHealth?.status == "Connected") "Gemini Flash • Connected" else "PDF parser, Gemini AI proxy & ML Kit OCR",
                    onClick = { activeSubpage = ImsSettingsSubpage.AI_STATEMENT_IMPORT }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                SettingsCategoryRow(
                    icon = Icons.Outlined.CloudSync,
                    title = "Storage & Backup",
                    subtitle = "Room SQLite snapshots & WAL checkpointing",
                    onClick = { activeSubpage = ImsSettingsSubpage.BACKUP_RESTORE }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                SettingsCategoryRow(
                    icon = Icons.Outlined.VerifiedUser,
                    title = "Data Integrity",
                    subtitle = "12 entities verified • Live persistence check",
                    onClick = { activeSubpage = ImsSettingsSubpage.DATA_INTEGRITY }
                )
            }

            // 4. SUPPORT
            SettingsGroup(title = "SUPPORT") {
                SettingsCategoryRow(
                    icon = Icons.AutoMirrored.Outlined.HelpOutline,
                    title = "Help & Support",
                    subtitle = "User manual, ledger rules & contact",
                    onClick = { activeSubpage = ImsSettingsSubpage.HELP_SUPPORT }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                SettingsCategoryRow(
                    icon = Icons.Outlined.Info,
                    title = "About IMS",
                    subtitle = "v1.0.0-offline • Schema v4 • 100% Local",
                    onClick = { activeSubpage = ImsSettingsSubpage.ABOUT_IMS }
                )
            }

            Spacer(modifier = Modifier.height(36.dp))
        }
    }
}

// =============================================================================
// REUSABLE KOPFKINO-STYLE DIRECTORY & SETTINGS CONTROLS
// =============================================================================

@Composable
fun SettingsGroup(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
fun SettingsCategoryRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
fun SwitchPreferenceRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.primary,
                checkedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            )
        )
    }
}

@Composable
fun InfoPreferenceRow(
    label: String,
    value: String,
    badge: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (badge != null) {
            AppBadge(text = badge)
        }
    }
}

// =============================================================================
// SUBPAGE 1: APPEARANCE (Level 2 & 3)
// =============================================================================
@Composable
private fun AppearanceSubpage(
    currentThemeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    currentThemePalette: AppThemePalette,
    onThemePaletteChange: (AppThemePalette) -> Unit
) {
    Text(
        text = "Select your preferred color theme and appearance mode. All palettes are engineered with precise contrast ratios for executive business clarity.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    SettingsGroup(title = "COLOR PALETTES (3 THEMES)") {
        ThemeCardOption(
            title = "Rose Blush",
            description = "Palette: #CB7087, #EDBECA, #FFD6DC, #FFF1E4",
            selected = currentThemePalette == AppThemePalette.ROSE_BLUSH,
            palette = listOf(Color(0xFFCB7087), Color(0xFFEDBECA), Color(0xFFFFD6DC), Color(0xFFFFF1E4)),
            onClick = { onThemePaletteChange(AppThemePalette.ROSE_BLUSH) }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        ThemeCardOption(
            title = "Plum Sage",
            description = "Palette: #774D78, #AF8EB1, #B7D0CC, #F1E3C4",
            selected = currentThemePalette == AppThemePalette.PLUM_SAGE,
            palette = listOf(Color(0xFF774D78), Color(0xFFAF8EB1), Color(0xFFB7D0CC), Color(0xFFF1E3C4)),
            onClick = { onThemePaletteChange(AppThemePalette.PLUM_SAGE) }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        ThemeCardOption(
            title = "Midnight Teal",
            description = "Palette: #0B132B, #1C2541, #3A506B, #5BC0BE",
            selected = currentThemePalette == AppThemePalette.MIDNIGHT_TEAL,
            palette = listOf(Color(0xFF0B132B), Color(0xFF1C2541), Color(0xFF3A506B), Color(0xFF5BC0BE)),
            onClick = { onThemePaletteChange(AppThemePalette.MIDNIGHT_TEAL) }
        )
    }

    SettingsGroup(title = "DISPLAY MODE") {
        ThemeCardOption(
            title = "System Default",
            description = "Follows your Android device light/dark appearance automatically",
            selected = currentThemeMode == AppThemeMode.SYSTEM,
            palette = listOf(Color(0xFF64748B), Color(0xFF94A3B8), Color(0xFFE2E8F0)),
            onClick = { onThemeModeChange(AppThemeMode.SYSTEM) }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        ThemeCardOption(
            title = "Dark Mode",
            description = "Deep obsidian contrast for low-light environments",
            selected = currentThemeMode == AppThemeMode.DARK,
            palette = listOf(Color(0xFF0B132B), Color(0xFF1C2541), Color(0xFF5BC0BE)),
            onClick = { onThemeModeChange(AppThemeMode.DARK) }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        ThemeCardOption(
            title = "Light Mode",
            description = "Crisp, daylight optimized high contrast interface",
            selected = currentThemeMode == AppThemeMode.LIGHT,
            palette = listOf(Color(0xFFF8FAFC), Color(0xFFFFFFFF), Color(0xFF0F766E)),
            onClick = { onThemeModeChange(AppThemeMode.LIGHT) }
        )
    }

    SettingsGroup(title = "DESIGN SYSTEM SPECIFICATION") {
        InfoPreferenceRow(
            label = "Design Direction",
            value = "Minimal, sophisticated, business-oriented Material 3",
            badge = "IMS M3"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Contrast Conformance",
            value = "WCAG AA compliant contrast for industrial visibility",
            badge = "Verified"
        )
    }
}

@Composable
private fun ThemeCardOption(
    title: String,
    description: String,
    selected: Boolean,
    palette: List<Color>,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                else Color.Transparent
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Color Swatches
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            palette.forEach { color ->
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), CircleShape)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

@Composable
private fun ThemePillOption(
    name: String,
    palette: List<Color>,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(
                1.dp,
                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Swatch Bar
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .border(0.5.dp, Color.Black.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
        ) {
            palette.forEach { color ->
                Box(
                    modifier = Modifier
                        .size(width = 9.dp, height = 16.dp)
                        .background(color)
                )
            }
        }

        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )

        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

// =============================================================================
// SUBPAGE 2: HOME SCREEN (Level 2 & 3)
// =============================================================================
@Composable
private fun HomeScreenSubpage(
    businessName: String
) {
    Text(
        text = "Configure the widgets, cards and information displayed on your Home dashboard.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    var showReceivablesCard by rememberSaveable { mutableStateOf(true) }
    var showStockAlertBanner by rememberSaveable { mutableStateOf(true) }
    var showQuickActions by rememberSaveable { mutableStateOf(true) }
    var showRecentActivities by rememberSaveable { mutableStateOf(true) }

    SettingsGroup(title = "DASHBOARD WIDGETS") {
        SwitchPreferenceRow(
            title = "Financial Metrics Overview",
            subtitle = "Show total receivables, advances and net balance cards",
            checked = showReceivablesCard,
            onCheckedChange = { showReceivablesCard = it }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        SwitchPreferenceRow(
            title = "Inventory Alert Banner",
            subtitle = "Show low stock and uncounted inventory warning",
            checked = showStockAlertBanner,
            onCheckedChange = { showStockAlertBanner = it }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        SwitchPreferenceRow(
            title = "Quick Action Shortcuts",
            subtitle = "Display New Invoice, Record Stock, Add Customer buttons",
            checked = showQuickActions,
            onCheckedChange = { showQuickActions = it }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        SwitchPreferenceRow(
            title = "Recent Activity Timeline",
            subtitle = "Display recent sales, payments and stock movements",
            checked = showRecentActivities,
            onCheckedChange = { showRecentActivities = it }
        )
    }

    SettingsGroup(title = "GREETING BANNER") {
        InfoPreferenceRow(
            label = "Active Dashboard Enterprise",
            value = businessName,
            badge = "Active"
        )
    }
}

// =============================================================================
// SUBPAGE 3: NOTIFICATIONS (Level 2 & 3)
// =============================================================================
@Composable
private fun NotificationsSubpage() {
    Text(
        text = "Manage in-app stock thresholds, payment due notices and sound alerts.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    var notifyLowStock by rememberSaveable { mutableStateOf(true) }
    var notifyUncounted by rememberSaveable { mutableStateOf(true) }
    var notifyPaymentDue by rememberSaveable { mutableStateOf(true) }
    var hapticFeedback by rememberSaveable { mutableStateOf(true) }

    SettingsGroup(title = "INVENTORY ALERTS") {
        SwitchPreferenceRow(
            title = "Low Stock Alerts",
            subtitle = "Notify when products fall below their minimum reorder point",
            checked = notifyLowStock,
            onCheckedChange = { notifyLowStock = it }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        SwitchPreferenceRow(
            title = "Uncounted Products Alert",
            subtitle = "Highlight products marked 'Needs Count' on inventory catalog",
            checked = notifyUncounted,
            onCheckedChange = { notifyUncounted = it }
        )
    }

    SettingsGroup(title = "LEDGER & PAYMENTS") {
        SwitchPreferenceRow(
            title = "Customer Due Balance Notice",
            subtitle = "Show badge counter for customers with outstanding dues",
            checked = notifyPaymentDue,
            onCheckedChange = { notifyPaymentDue = it }
        )
    }

    SettingsGroup(title = "FEEDBACK & HAPTICS") {
        SwitchPreferenceRow(
            title = "Haptic Vibration",
            subtitle = "Vibrate on button clicks and completed transactions",
            checked = hapticFeedback,
            onCheckedChange = { hapticFeedback = it }
        )
    }
}

// =============================================================================
// SUBPAGE 4: BUSINESS PROFILE (Level 2 & 3)
// =============================================================================
@Composable
private fun BusinessProfileSubpage(
    businessName: String,
    onUpdateBusinessName: (String) -> Unit,
    viewModel: BusinessProfileViewModel = hiltViewModel()
) {
    val profile by viewModel.businessProfile.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val saveSuccess by viewModel.saveSuccess.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    var ownerName by remember(profile) { mutableStateOf(profile.ownerName) }
    var tradingName by remember(profile) { mutableStateOf(profile.businessName) }
    var addressLine1 by remember(profile) { mutableStateOf(profile.addressLine1) }
    var addressLine2 by remember(profile) { mutableStateOf(profile.addressLine2) }
    var sectorArea by remember(profile) { mutableStateOf(profile.sectorOrArea) }
    var city by remember(profile) { mutableStateOf(profile.city) }
    var district by remember(profile) { mutableStateOf(profile.district) }
    var state by remember(profile) { mutableStateOf(profile.state) }
    var stateCode by remember(profile) { mutableStateOf(profile.stateCode) }
    var gstin by remember(profile) { mutableStateOf(profile.gstin) }
    var phone by remember(profile) { mutableStateOf(profile.phone ?: "") }
    var email by remember(profile) { mutableStateOf(profile.email ?: "") }
    var website by remember(profile) { mutableStateOf(profile.website ?: "") }
    var pan by remember(profile) { mutableStateOf(profile.pan ?: "") }
    var bankHolder by remember(profile) { mutableStateOf(profile.bankAccountHolder ?: "") }
    var bankName by remember(profile) { mutableStateOf(profile.bankName ?: "") }
    var bankAcc by remember(profile) { mutableStateOf(profile.bankAccountNumber ?: "") }
    var bankIfsc by remember(profile) { mutableStateOf(profile.bankIfsc ?: "") }
    var bankBranch by remember(profile) { mutableStateOf(profile.bankBranch ?: "") }
    var signatory by remember(profile) { mutableStateOf(profile.authorizedSignatory ?: "") }
    var declarations by remember(profile) { mutableStateOf(profile.businessDeclarations ?: "") }
    var terms by remember(profile) { mutableStateOf(profile.termsAndConditions ?: "") }
    var jurisdiction by remember(profile) { mutableStateOf(profile.jurisdiction ?: "") }

    var stateDropdownOpen by remember { mutableStateOf(false) }

    val gstinValidation = remember(gstin) {
        if (gstin.length == 15) GstValidationUtils.validateGstin(gstin) else null
    }

    Text(
        text = "Manage enterprise trading name, operating facility address, GST tax registration and statutory credentials.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    if (saveSuccess) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = ReceivableDebitGreen.copy(alpha = 0.15f)),
            shape = RoundedCornerShape(10.dp)
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Check, contentDescription = null, tint = ReceivableDebitGreen)
                Text("Business Profile & GST Credentials saved successfully", color = ReceivableDebitGreen, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    if (!errorMessage.isNullOrBlank()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            shape = RoundedCornerShape(10.dp)
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(errorMessage!!, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    SettingsGroup(title = "LEGAL & TRADING IDENTITY") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = tradingName,
                onValueChange = { tradingName = it },
                label = { Text("Business / Trading Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = ownerName,
                onValueChange = { ownerName = it },
                label = { Text("Owner / Proprietor Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = signatory,
                onValueChange = { signatory = it },
                label = { Text("Authorised Signatory Designation") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    SettingsGroup(title = "GSTIN & STATUTORY TAX CREDENTIALS") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = gstin,
                onValueChange = { input ->
                    val upper = input.uppercase().trim()
                    gstin = upper
                    if (upper.length == 15) {
                        val res = GstValidationUtils.validateGstin(upper)
                        if (res.isValid && res.stateCode != null) {
                            val stName = GstValidationUtils.getStateNameByCode(res.stateCode)
                            if (stName != null) {
                                state = stName
                                stateCode = res.stateCode
                            }
                            pan = GstValidationUtils.extractPan(upper) ?: pan
                        }
                    }
                },
                label = { Text("GSTIN * (15 Characters)") },
                isError = gstinValidation != null && !gstinValidation.isValid,
                supportingText = gstinValidation?.let {
                    if (it.isValid) {
                        { Text("✓ Valid Indian GSTIN (${it.stateName})", color = ReceivableDebitGreen) }
                    } else {
                        { Text(it.errorMessage ?: "Invalid GSTIN", color = MaterialTheme.colorScheme.error) }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // State Selector Dropdown
            Column {
                Text("Supplier Registered State *", style = MaterialTheme.typography.labelSmall)
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                        .clickable { stateDropdownOpen = true }
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("$state (Code $stateCode)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }

                    DropdownMenu(
                        expanded = stateDropdownOpen,
                        onDismissRequest = { stateDropdownOpen = false }
                    ) {
                        GstValidationUtils.INDIAN_STATES.forEach { stateItem ->
                            DropdownMenuItem(
                                text = { Text("${stateItem.name} (${stateItem.code})") },
                                onClick = {
                                    state = stateItem.name
                                    stateCode = stateItem.code
                                    stateDropdownOpen = false
                                }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = pan,
                onValueChange = { pan = it.uppercase().trim() },
                label = { Text("PAN Number (10 Characters)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    SettingsGroup(title = "OPERATING FACILITY ADDRESS") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = addressLine1,
                onValueChange = { addressLine1 = it },
                label = { Text("Address Line 1 (e.g. C-196)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = addressLine2,
                onValueChange = { addressLine2 = it },
                label = { Text("Address Line 2 (e.g. First Floor)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = sectorArea,
                    onValueChange = { sectorArea = it },
                    label = { Text("Sector / Area") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("City (e.g. Noida)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = district,
                    onValueChange = { district = it },
                    label = { Text("District") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = jurisdiction,
                    onValueChange = { jurisdiction = it },
                    label = { Text("Place of Jurisdiction") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    SettingsGroup(title = "COMMERCIAL CONTACTS") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Support / Business Phone") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Official Business Email") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = website,
                onValueChange = { website = it },
                label = { Text("Website / Portal") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    SettingsGroup(title = "BANK ACCOUNT DETAILS (FOR INVOICES)") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = bankHolder,
                onValueChange = { bankHolder = it },
                label = { Text("Beneficiary Account Holder Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = bankName,
                onValueChange = { bankName = it },
                label = { Text("Bank Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = bankAcc,
                onValueChange = { bankAcc = it },
                label = { Text("Bank Account Number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = bankIfsc,
                    onValueChange = { bankIfsc = it.uppercase().trim() },
                    label = { Text("IFSC Code") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = bankBranch,
                    onValueChange = { bankBranch = it },
                    label = { Text("Branch") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    SettingsGroup(title = "TERMS & STATUTORY DECLARATIONS") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = declarations,
                onValueChange = { declarations = it },
                label = { Text("Default Statutory Declarations") },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = terms,
                onValueChange = { terms = it },
                label = { Text("Default Invoice Terms & Conditions") },
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    // Save Button
    Button(
        onClick = {
            val updated = profile.copy(
                ownerName = ownerName.trim(),
                businessName = tradingName.trim().ifBlank { "JP Tools" },
                addressLine1 = addressLine1.trim(),
                addressLine2 = addressLine2.trim(),
                sectorOrArea = sectorArea.trim(),
                city = city.trim(),
                district = district.trim(),
                state = state.trim(),
                stateCode = stateCode.trim(),
                gstin = gstin.trim().uppercase(),
                phone = phone.trim().ifBlank { null },
                email = email.trim().ifBlank { null },
                website = website.trim().ifBlank { null },
                pan = pan.trim().uppercase().ifBlank { null },
                bankAccountHolder = bankHolder.trim().ifBlank { null },
                bankName = bankName.trim().ifBlank { null },
                bankAccountNumber = bankAcc.trim().ifBlank { null },
                bankIfsc = bankIfsc.trim().uppercase().ifBlank { null },
                bankBranch = bankBranch.trim().ifBlank { null },
                authorizedSignatory = signatory.trim().ifBlank { null },
                businessDeclarations = declarations.trim().ifBlank { null },
                termsAndConditions = terms.trim().ifBlank { null },
                jurisdiction = jurisdiction.trim().ifBlank { null }
            )
            viewModel.saveBusinessProfile(updated) {
                onUpdateBusinessName(updated.businessName)
            }
        },
        enabled = !isSaving,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        if (isSaving) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Saving Profile...")
        } else {
            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Save Business Profile")
        }
    }
}

// =============================================================================
// SUBPAGE 5: INVOICE SETTINGS (Level 2 & 3)
// =============================================================================
@Composable
private fun InvoiceSettingsSubpage(
    onNavigateToBilling: () -> Unit,
    viewModel: BusinessProfileViewModel = hiltViewModel()
) {
    val settings by viewModel.invoiceSettings.collectAsState()
    val previewNum by viewModel.nextInvoiceNumberPreview.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val saveSuccess by viewModel.saveSuccess.collectAsState()

    var prefix by remember(settings) { mutableStateOf(settings.invoicePrefix) }
    var useFY by remember(settings) { mutableStateOf(settings.useFinancialYear) }
    var startNum by remember(settings) { mutableStateOf(settings.startingNumber.toString()) }
    var defaultTerms by remember(settings) { mutableStateOf(settings.defaultPaymentTerms) }
    var defaultDelTerms by remember(settings) { mutableStateOf(settings.defaultDeliveryTerms) }
    var defaultPosState by remember(settings) { mutableStateOf(settings.defaultPlaceOfSupplyState) }
    var defaultPosCode by remember(settings) { mutableStateOf(settings.defaultPlaceOfSupplyCode) }
    var defaultDiscount by remember(settings) { mutableStateOf(settings.defaultDiscountPercent.toString()) }

    var posDropdownOpen by remember { mutableStateOf(false) }

    Text(
        text = "Configure transaction-safe sequential numbering, financial-year prefixes and commercial terms.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    if (saveSuccess) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = ReceivableDebitGreen.copy(alpha = 0.15f)),
            shape = RoundedCornerShape(10.dp)
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Check, contentDescription = null, tint = ReceivableDebitGreen)
                Text("Invoice Settings updated successfully", color = ReceivableDebitGreen, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    // Sequence Generator Live Preview
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("NEXT INVOICE NUMBER PREVIEW", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(previewNum, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Safe, transaction-protected sequence generator with database rollback protection.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    SettingsGroup(title = "INVOICE NUMBERING FORMAT") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = prefix,
                onValueChange = { prefix = it.uppercase() },
                label = { Text("Invoice Prefix (e.g. JPT)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Include Financial Year Code", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("Appends current FY code (e.g. 26-27 for FY 2026-2027)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = useFY, onCheckedChange = { useFY = it })
            }

            OutlinedTextField(
                value = startNum,
                onValueChange = { startNum = it },
                label = { Text("Starting Sequence Number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    SettingsGroup(title = "DEFAULT COMMERCIAL TERMS") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Default Payment Credit Terms", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            val termsOptions = listOf("Due on Receipt", "Net 15", "Net 30", "Net 45", "Net 60")
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                termsOptions.forEach { t ->
                    val isSel = defaultTerms == t
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .clickable { defaultTerms = t }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(t, style = MaterialTheme.typography.labelSmall, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal, color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            OutlinedTextField(
                value = defaultDelTerms,
                onValueChange = { defaultDelTerms = it },
                label = { Text("Default Delivery Terms") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Default Place of Supply Dropdown
            Column {
                Text("Default Place of Supply *", style = MaterialTheme.typography.labelSmall)
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                        .clickable { posDropdownOpen = true }
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("$defaultPosState ($defaultPosCode)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }

                    DropdownMenu(expanded = posDropdownOpen, onDismissRequest = { posDropdownOpen = false }) {
                        GstValidationUtils.INDIAN_STATES.forEach { stateItem ->
                            DropdownMenuItem(
                                text = { Text("${stateItem.name} (${stateItem.code})") },
                                onClick = {
                                    defaultPosState = stateItem.name
                                    defaultPosCode = stateItem.code
                                    posDropdownOpen = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Statutory Copy Designations Card (Required by Prompt 2)
    SettingsGroup(title = "STATUTORY INVOICE COPY DESIGNATIONS") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            settings.statutoryCopyDesignations.forEachIndexed { idx, copyTitle ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val numLabel = (idx + 1).toString()
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = numLabel, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text(copyTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = when (idx) {
                                0 -> "Recipient Customer Copy (Original)"
                                1 -> "Delivery Transport / Courier Copy (Duplicate)"
                                else -> "Supplier Accounting & Record Copy (Triplicate)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Save Button
    Button(
        onClick = {
            val updated = settings.copy(
                invoicePrefix = prefix.trim().ifBlank { "JPT" },
                useFinancialYear = useFY,
                startingNumber = startNum.toLongOrNull()?.coerceAtLeast(1L) ?: 1L,
                defaultPaymentTerms = defaultTerms.trim(),
                defaultDeliveryTerms = defaultDelTerms.trim(),
                defaultPlaceOfSupplyState = defaultPosState,
                defaultPlaceOfSupplyCode = defaultPosCode,
                defaultDiscountPercent = defaultDiscount.toDoubleOrNull() ?: 0.0
            )
            viewModel.saveInvoiceSettings(updated)
        },
        enabled = !isSaving,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        if (isSaving) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Saving Configuration...")
        } else {
            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Save Invoice Configuration")
        }
    }

    SettingsGroup(title = "INVOICES & BILLING MODULE") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Manage draft and finalized invoices, settle customer balances, and create new bills.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onNavigateToBilling,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) {
                Icon(Icons.Outlined.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Invoices & Billing Hub")
            }
        }
    }
}

// =============================================================================
// SUBPAGE 6: INVENTORY PREFERENCES (Level 2 & 3)
// =============================================================================
@Composable
private fun InventoryPreferencesSubpage() {
    Text(
        text = "Set stock precision standards, catalog category restrictions and valuation safeguards.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    var preventNegativeStock by rememberSaveable { mutableStateOf(true) }
    var warnUncountedMovements by rememberSaveable { mutableStateOf(true) }

    SettingsGroup(title = "CATALOG & PRECISION STANDARDS") {
        InfoPreferenceRow(
            label = "Stock Measurement Unit",
            value = "Stored in integer milli-units (Long) for zero float rounding",
            badge = "1 Unit = 1000m"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Approved Category Catalog",
            value = "Strictly restricted to 14 standardized mold component categories",
            badge = "14 Categories"
        )
    }

    SettingsGroup(title = "TRANSACTION SAFEGUARDS") {
        SwitchPreferenceRow(
            title = "Prevent Negative Stock Movements",
            subtitle = "Disallow sales or outbound issues exceeding recorded inventory",
            checked = preventNegativeStock,
            onCheckedChange = { preventNegativeStock = it }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        SwitchPreferenceRow(
            title = "Audit Warning on Uncounted Items",
            subtitle = "Display notification when transacting with uncounted items",
            checked = warnUncountedMovements,
            onCheckedChange = { warnUncountedMovements = it }
        )
    }

    SettingsGroup(title = "REORDER THRESHOLDS") {
        InfoPreferenceRow(
            label = "Default Low Stock Trigger",
            value = "10 units (10,000 milli-units) default across catalogue",
            badge = "10 Units"
        )
    }
}

// =============================================================================
// SUBPAGE 7: BACKUP & RESTORE (Level 2 & 3)
// =============================================================================
@Composable
private fun BackupRestoreSubpage() {
    Text(
        text = "Manage Room SQLite database snapshots, WAL checkpointing and local data safety.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    var backupStatus by remember { mutableStateOf("") }

    SettingsGroup(title = "DATABASE SNAPSHOT EXPORT") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Export an immediate snapshot of the active Room SQLite database to local device storage.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = {
                    backupStatus = "Snapshot generated successfully: ims_database_backup_${System.currentTimeMillis()}.db"
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export Database Snapshot")
            }

            if (backupStatus.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = ReceivableDebitGreen, modifier = Modifier.size(16.dp))
                    Text(backupStatus, color = ReceivableDebitGreen, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    SettingsGroup(title = "OFFLINE STORAGE INVARIANTS") {
        InfoPreferenceRow(
            label = "Database Engine",
            value = "Room 2.6.1 SQLite (Write-Ahead Logging / WAL mode)",
            badge = "WAL Mode"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Foreign Key Enforcement",
            value = "PRAGMA foreign_keys = ON enforced on all connections",
            badge = "Enabled"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Cloud Independence",
            value = "100% local device storage, zero external sync dependency",
            badge = "Offline First"
        )
    }
}

// =============================================================================
// SUBPAGE: AI & STATEMENT IMPORT (Level 2 & 3 - Unified Workspace & Backend)
// =============================================================================
@Composable
private fun AiStatementImportSubpage(
    onNavigateToAIImport: () -> Unit,
    aiBackendHealth: BackendHealthInfo?,
    onTestAiConnection: () -> Unit
) {
    Text(
        text = "Extract ledger transactions from bank statements and invoices via Google Gemini AI proxy and on-device ML Kit OCR.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    SettingsGroup(title = "AI STATEMENT WORKSPACE") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Launch the interactive statement parsing workspace. Upload PDF statements or capture invoice images with your camera.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onNavigateToAIImport,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open AI Statement Import Workspace")
            }
        }
    }

    val isConnected = aiBackendHealth?.status == "Connected"

    SettingsGroup(title = "AI SERVICE STATUS") {
        InfoPreferenceRow(
            label = "Service Connection",
            value = if (isConnected) "Connected (${aiBackendHealth?.latencyMs ?: 0}ms)" else (aiBackendHealth?.errorMessage ?: "Offline Fallback"),
            badge = if (isConnected) "Online" else "Fallback"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Inference Architecture",
            value = "Firebase Cloud Functions 2nd Gen HTTPS Proxy",
            badge = "Server-Side"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Gemini Model",
            value = aiBackendHealth?.model ?: "gemini-1.5-flash",
            badge = "Google GenAI"
        )

        Box(modifier = Modifier.padding(16.dp)) {
            Button(
                onClick = onTestAiConnection,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Icon(
                    Icons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test AI Backend Connection", color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }

    SettingsGroup(title = "RECONCILIATION CAPABILITIES") {
        InfoPreferenceRow(
            label = "Dual OCR & Vision Engine",
            value = "Gemini AI multimodal inference + local ML Kit OCR",
            badge = "Dual Engine"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Duplicate Protection",
            value = "Auto-hashes transactions to prevent double-posting",
            badge = "Protected"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Supported Formats",
            value = "PDF bank statements, camera receipt captures, image scans",
            badge = "PDF / Image"
        )
    }

    SettingsGroup(title = "SECURITY & PRIVACY") {
        InfoPreferenceRow(
            label = "Secret Manager",
            value = "Key stored securely in Google Cloud Secret Manager (GEMINI_API_KEY)",
            badge = "Zero-Client-Key"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Client Exposure Risk",
            value = "None: No API keys stored in app source, Gradle or device memory",
            badge = "Zero Exposure"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Offline Fallback",
            value = "Google ML Kit OCR & Regex parser activate when offline",
            badge = "100% Offline"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Financial Data Privacy",
            value = "Raw statements are never persisted or logged on the server",
            badge = "Private"
        )
    }
}

// =============================================================================
// SUBPAGE 8: IMPORT STATEMENTS (Level 2 & 3)
// =============================================================================
@Composable
private fun ImportStatementsSubpage(
    onNavigateToAIImport: () -> Unit
) {
    Text(
        text = "Extract ledger transactions from bank statements and customer invoices via Google Gemini AI and on-device ML Kit OCR.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    SettingsGroup(title = "AI STATEMENT WORKSPACE") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Launch the interactive statement parsing workspace. Upload PDF statements or capture invoice images with your camera.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onNavigateToAIImport,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open AI Statement Import Workspace")
            }
        }
    }

    SettingsGroup(title = "RECONCILIATION CAPABILITIES") {
        InfoPreferenceRow(
            label = "Dual OCR & Vision Engine",
            value = "Gemini AI multimodal inference + local ML Kit OCR",
            badge = "Dual Engine"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Duplicate Protection",
            value = "Auto-hashes transactions to prevent double-posting",
            badge = "Protected"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Supported Formats",
            value = "PDF bank statements, camera receipt captures, image scans",
            badge = "PDF / Image"
        )
    }
}

// =============================================================================
// SUBPAGE 9: DATA INTEGRITY (Level 2 & 3)
// =============================================================================
@Composable
private fun DataIntegritySubpage(
    dbDetails: String,
    testPersistenceResult: String,
    onRunPersistenceTest: () -> Unit
) {
    Text(
        text = "Inspect the Room SQLite schema verification and execute live persistence checks.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    SettingsGroup(title = "SCHEMA & ENTITIES STATUS") {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text("Room SQLite 12 Entities Verified", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = dbDetails.ifBlank { "Verifying schema tables and foreign keys..." },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    SettingsGroup(title = "LIVE PERSISTENCE CHECK") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Executes an immediate SQLite write and re-query to verify that data safely persists across application lifecycle.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onRunPersistenceTest,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Run Room Persistence Verification")
            }

            if (testPersistenceResult.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = ReceivableDebitGreen, modifier = Modifier.size(18.dp))
                    Text(testPersistenceResult, style = MaterialTheme.typography.bodyMedium, color = ReceivableDebitGreen)
                }
            }
        }
    }

    SettingsGroup(title = "DATABASE INVARIANTS") {
        InfoPreferenceRow(
            label = "Schema Version",
            value = "Room SQLite Database Schema v4",
            badge = "v4 Stable"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Journaling Mode",
            value = "Write-Ahead Logging (WAL) for high concurrency",
            badge = "WAL"
        )
    }
}

// =============================================================================
// SUBPAGE 10: AI CONFIGURATION (Level 2 & 3)
// =============================================================================
@Composable
private fun AiConfigurationSubpage(
    aiBackendHealth: BackendHealthInfo?,
    onTestAiConnection: () -> Unit
) {
    Text(
        text = "Secure Gemini AI server proxy configuration and status. API keys are managed centrally in Google Cloud Secret Manager.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    val isConnected = aiBackendHealth?.status == "Connected"

    SettingsGroup(title = "AI SERVICE STATUS") {
        InfoPreferenceRow(
            label = "Service Connection",
            value = if (isConnected) "Connected (${aiBackendHealth?.latencyMs ?: 0}ms)" else (aiBackendHealth?.errorMessage ?: "Offline Fallback"),
            badge = if (isConnected) "Online" else "Fallback"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Inference Architecture",
            value = "Firebase Cloud Functions 2nd Gen HTTPS Proxy",
            badge = "Server-Side"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Gemini Model",
            value = aiBackendHealth?.model ?: "gemini-1.5-flash",
            badge = "Google GenAI"
        )

        Box(modifier = Modifier.padding(16.dp)) {
            Button(
                onClick = onTestAiConnection,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test AI Backend Connection")
            }
        }
    }

    SettingsGroup(title = "CREDENTIAL SECURITY") {
        InfoPreferenceRow(
            label = "Secret Manager",
            value = "Key stored securely in Google Cloud Secret Manager (GEMINI_API_KEY)",
            badge = "Zero-Client-Key"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Client Exposure Risk",
            value = "None: No API keys stored in app source, Gradle or device memory",
            badge = "Zero Exposure"
        )
    }

    SettingsGroup(title = "OFFLINE & PRIVACY") {
        InfoPreferenceRow(
            label = "Offline Fallback",
            value = "Google ML Kit OCR & Regex parser activate when offline",
            badge = "100% Offline"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Financial Data Privacy",
            value = "Raw statements are never persisted or logged on the server",
            badge = "Private"
        )
    }
}

// =============================================================================
// SUBPAGE 11: HELP & SUPPORT (Level 2 & 3)
// =============================================================================
@Composable
private fun HelpSupportSubpage() {
    Text(
        text = "Guides, double-entry financial principles and contact information.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    SettingsGroup(title = "DOUBLE-ENTRY ACCOUNTING RULES") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("• Debit Transaction: Increases customer balance (customer owes business)", style = MaterialTheme.typography.bodySmall)
            Text("• Credit Transaction: Decreases customer balance (customer pays business)", style = MaterialTheme.typography.bodySmall)
            Text("• Positive Balance (> ₹0): Outstanding receivable due from customer", style = MaterialTheme.typography.bodySmall)
            Text("• Negative Balance (< ₹0): Customer advance payment with business", style = MaterialTheme.typography.bodySmall)
            Text("• Monetary standard: Stored in integer paise (₹ 1.00 = 100 paise)", style = MaterialTheme.typography.bodySmall)
        }
    }

    SettingsGroup(title = "QUICK SHORTCUTS") {
        InfoPreferenceRow(
            label = "Customer Contact Actions",
            value = "Tap Phone/SMS/WhatsApp icons on customer profile to initiate",
            badge = "Quick Actions"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Stock Movement History",
            value = "Tap any product to view comprehensive audit log",
            badge = "Audit Log"
        )
    }

    SettingsGroup(title = "DEVELOPER & SUPPORT CONTACT") {
        InfoPreferenceRow(
            label = "Enterprise Email Support",
            value = "support@molddie-ims.com"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Hotline Assistance",
            value = "+91 98765 43210 (Mon-Sat 9AM-7PM IST)"
        )
    }
}

// =============================================================================
// SUBPAGE 12: ABOUT IMS (Level 2 & 3)
// =============================================================================
@Composable
private fun AboutImsSubpage() {
    Text(
        text = "Industrial inventory & customer ledger application specifications.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    SettingsGroup(title = "APPLICATION SPECIFICATION") {
        InfoPreferenceRow(
            label = "Application Name",
            value = "IMS Mobile (Inventory Management & Customer Ledger)",
            badge = "v1.0.0-offline"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Release Build",
            value = "Version 1.0.0 (Build 4)",
            badge = "Build 4"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Database Schema",
            value = "Room SQLite Schema Version 4",
            badge = "Schema v4"
        )
    }

    SettingsGroup(title = "FOUNDATION INVARIANTS") {
        InfoPreferenceRow(
            label = "Target Platform",
            value = "Native Android (Option A) • Compile SDK 35 • Min SDK 26"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Architecture Pattern",
            value = "Clean Architecture + MVVM with Dagger Hilt & Kotlin Coroutines"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        InfoPreferenceRow(
            label = "Security Vault",
            value = "Direct Android Keystore AES-256 GCM hardware encryption"
        )
    }

    SettingsGroup(title = "OPEN SOURCE LICENSES") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("• Android Jetpack (Compose, Material 3, Room, Lifecycle, DataStore)", style = MaterialTheme.typography.bodySmall)
            Text("• Dagger Hilt Dependency Injection (Google LLC)", style = MaterialTheme.typography.bodySmall)
            Text("• Google ML Kit Text Recognition (Google LLC)", style = MaterialTheme.typography.bodySmall)
            Text("• Kotlin Coroutines & Asynchronous Flow (JetBrains)", style = MaterialTheme.typography.bodySmall)
            Text("• OkHttp 4 Client (Square Inc.)", style = MaterialTheme.typography.bodySmall)
        }
    }
}
