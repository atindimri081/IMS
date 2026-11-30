package com.ims.mobile.presentation.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val title: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    data object Home : Screen(
        route = "home",
        title = "Home",
        icon = Icons.Outlined.Home,
        selectedIcon = Icons.Filled.Home
    )

    data object Inventory : Screen(
        route = "inventory",
        title = "Inventory",
        icon = Icons.Outlined.Inventory2,
        selectedIcon = Icons.Filled.Inventory2
    )

    data object Customers : Screen(
        route = "customers",
        title = "Customers",
        icon = Icons.Outlined.People,
        selectedIcon = Icons.Filled.People
    )

    data object Ledger : Screen(
        route = "ledger",
        title = "Ledger",
        icon = Icons.Outlined.AccountBalanceWallet,
        selectedIcon = Icons.Filled.AccountBalanceWallet
    )

    data object More : Screen(
        route = "more",
        title = "More",
        icon = Icons.Outlined.MoreHoriz,
        selectedIcon = Icons.Filled.MoreHoriz
    )

    data object Billing : Screen(
        route = "billing",
        title = "Invoices & Billing",
        icon = Icons.Outlined.Receipt,
        selectedIcon = Icons.Filled.Receipt
    )

    data object AIImport : Screen(
        route = "ai_import",
        title = "AI Statement Import",
        icon = Icons.Outlined.AutoAwesome,
        selectedIcon = Icons.Filled.AutoAwesome
    )

    companion object {
        val bottomNavItems: List<Screen>
            get() = listOf(
                Home,
                Inventory,
                Customers,
                Ledger,
                More
            )
    }
}
