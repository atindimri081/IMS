package com.ims.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ims.mobile.presentation.MainViewModel
import com.ims.mobile.presentation.ai.AIImportWorkspaceScreen
import com.ims.mobile.presentation.navigation.Screen
import com.ims.mobile.presentation.screens.BillingScreen
import com.ims.mobile.presentation.screens.CustomersScreen
import com.ims.mobile.presentation.screens.HomeScreen
import com.ims.mobile.presentation.screens.InventoryScreen
import com.ims.mobile.presentation.screens.LedgerScreen
import com.ims.mobile.presentation.screens.MoreScreen
import com.ims.mobile.presentation.theme.AppColors
import com.ims.mobile.presentation.theme.IMSTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        enableEdgeToEdge()

        setContent {
            val themeMode by viewModel.appThemeMode.collectAsState()
            val themePalette by viewModel.appThemePalette.collectAsState()

            IMSTheme(themeMode = themeMode, themePalette = themePalette) {
                val uiState by viewModel.uiState.collectAsState()

                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding(),
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        if (uiState.currentScreen in Screen.bottomNavItems) {
                            IMSBottomNavigationBar(
                                currentScreen = uiState.currentScreen,
                                onScreenSelected = { screen ->
                                    viewModel.selectScreen(screen)
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    BackHandler(enabled = uiState.currentScreen == Screen.Billing || uiState.currentScreen == Screen.AIImport) {
                        viewModel.selectScreen(Screen.More)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (uiState.currentScreen) {
                            Screen.Home -> HomeScreen(
                                businessName = uiState.businessName,
                                dbStatusMessage = uiState.dbStatusMessage,
                                uiState = uiState,
                                onNavigateToScreen = { screen ->
                                    viewModel.selectScreen(screen)
                                },
                                onNewInvoiceClick = {
                                    viewModel.selectScreen(Screen.Billing)
                                },
                                onLoginClick = {
                                    viewModel.showLoginDialog(true)
                                },
                                onLogoutClick = {
                                    viewModel.logout()
                                }
                            )
                            Screen.Inventory -> InventoryScreen(
                                categoriesCount = uiState.categoriesCount,
                                itemsCount = uiState.itemsCount
                            )
                            Screen.Customers -> CustomersScreen(
                                customersCount = uiState.customersCount
                            )
                            Screen.Ledger -> LedgerScreen(
                                ledgerTxCount = uiState.ledgerTransactionsCount
                            )
                            Screen.More -> MoreScreen(
                                dbDetails = uiState.dbDetails,
                                testPersistenceResult = uiState.testPersistenceResult,
                                onRunPersistenceTest = {
                                    viewModel.runPersistenceVerification()
                                },
                                currentThemeMode = themeMode,
                                onThemeModeChange = { newMode ->
                                    viewModel.setAppThemeMode(newMode)
                                },
                                currentThemePalette = themePalette,
                                onThemePaletteChange = { newPalette ->
                                    viewModel.setAppThemePalette(newPalette)
                                },
                                onNavigateToBilling = {
                                    viewModel.selectScreen(Screen.Billing)
                                },
                                onNavigateToAIImport = {
                                    viewModel.selectScreen(Screen.AIImport)
                                },
                                onNavigateToHome = {
                                    viewModel.selectScreen(Screen.Home)
                                },
                                businessName = uiState.businessName,
                                onUpdateBusinessName = { newName ->
                                    viewModel.setBusinessName(newName)
                                },
                                aiBackendHealth = uiState.aiBackendHealth,
                                onTestAiConnection = {
                                    viewModel.testAiBackendConnection()
                                },
                                authUserName = uiState.authUserName,
                                authUsername = uiState.authUsername,
                                authUserRole = uiState.authUserRole,
                                isLoggedIn = uiState.isLoggedIn,
                                onLoginClick = {
                                    viewModel.showLoginDialog(true)
                                },
                                onLogoutClick = {
                                    viewModel.logout()
                                }
                            )
                            Screen.Billing -> BillingScreen(
                                onNavigateBack = {
                                    viewModel.selectScreen(Screen.More)
                                }
                            )
                            Screen.AIImport -> AIImportWorkspaceScreen(
                                onNavigateBack = {
                                    viewModel.selectScreen(Screen.More)
                                }
                            )
                        }

                        if (uiState.isLoginDialogVisible) {
                            com.ims.mobile.presentation.components.LoginDialog(
                                isLoggingIn = uiState.isLoggingIn,
                                errorMessage = uiState.loginError,
                                onDismiss = { viewModel.showLoginDialog(false) },
                                onLogin = { u, p -> viewModel.login(u, p) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IMSBottomNavigationBar(
    currentScreen: Screen,
    onScreenSelected: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = AppColors.current.subtleBorder
    NavigationBar(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = borderColor,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx()
                )
            },
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Screen.bottomNavItems.forEach { screen ->
            val isSelected = currentScreen == screen
            NavigationBarItem(
                selected = isSelected,
                onClick = { onScreenSelected(screen) },
                icon = {
                    Icon(
                        imageVector = if (isSelected) screen.selectedIcon else screen.icon,
                        contentDescription = screen.title,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = {
                    Text(
                        text = screen.title,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = AppColors.current.secondaryText,
                    unselectedTextColor = AppColors.current.secondaryText,
                    indicatorColor = AppColors.current.secondarySurface
                )
            )
        }
    }
}
