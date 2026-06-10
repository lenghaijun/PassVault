package com.passvault.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.passvault.app.ui.screen.setup.SetupScreen
import com.passvault.app.ui.screen.lock.LockScreen
import com.passvault.app.ui.screen.list.PasswordListScreen
import com.passvault.app.ui.screen.detail.DetailScreen
import com.passvault.app.ui.screen.editor.CategoryManageScreen
import com.passvault.app.ui.screen.editor.EditorScreen
import com.passvault.app.ui.screen.settings.SettingsScreen
import com.passvault.app.ui.screen.health.HealthScreen
import com.passvault.app.ui.screen.sync.SyncScreen

object Routes {
    const val SETUP = "setup"
    const val LOCK = "lock"
    const val LIST = "list"
    const val DETAIL = "detail/{entryId}"
    const val EDITOR = "editor/{entryId}"
    const val SETTINGS = "settings"
    const val HEALTH = "health"
    const val SYNC = "sync"
    const val CATEGORY_MANAGE = "category_manage"

    fun detail(entryId: String) = "detail/$entryId"
    fun editor(entryId: String = "new") = "editor/$entryId"
}

@Composable
fun PassVaultNavGraph() {
    val navController = rememberNavController()

    LaunchedEffect(Unit) {
        com.passvault.app.MainActivity.lockEvent.collect { shouldLock ->
            if (shouldLock) {
                navController.navigate(Routes.LOCK) {
                    popUpTo(0) { inclusive = true }
                }
                com.passvault.app.MainActivity.lockEvent.value = false
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.LOCK
    ) {
        composable(Routes.SETUP) {
            SetupScreen(
                onSetupComplete = {
                    navController.navigate(Routes.LIST) {
                        popUpTo(Routes.SETUP) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.LOCK) {
            LockScreen(
                onUnlockSuccess = {
                    navController.navigate(Routes.LIST) {
                        popUpTo(Routes.LOCK) { inclusive = true }
                    }
                },
                onFirstLaunch = {
                    navController.navigate(Routes.SETUP) {
                        popUpTo(Routes.LOCK) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.LIST) {
            PasswordListScreen(
                onEntryClick = { entryId ->
                    navController.navigate(Routes.detail(entryId))
                },
                onAddClick = {
                    navController.navigate(Routes.editor("new"))
                },
                onSettingsClick = {
                    navController.navigate(Routes.SETTINGS)
                },
                onLock = {
                    navController.navigate(Routes.LOCK) {
                        popUpTo(Routes.LIST) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument("entryId") { type = NavType.StringType })
        ) { backStackEntry ->
            val entryId = backStackEntry.arguments?.getString("entryId") ?: return@composable
            DetailScreen(
                entryId = entryId,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(Routes.editor(entryId)) }
            )
        }

        composable(
            route = Routes.EDITOR,
            arguments = listOf(navArgument("entryId") { type = NavType.StringType })
        ) { backStackEntry ->
            val entryId = backStackEntry.arguments?.getString("entryId") ?: "new"
            EditorScreen(
                entryId = if (entryId == "new") null else entryId,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
                onManageCategories = { navController.navigate(Routes.CATEGORY_MANAGE) }
            )
        }

        composable(Routes.SETTINGS) {
            val context = LocalContext.current
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onHealthClick = { navController.navigate(Routes.HEALTH) },
                onSyncClick = { navController.navigate(Routes.SYNC) },
                onLockAndExit = {
                    (context as? android.app.Activity)?.finishAffinity()
                }
            )
        }

        composable(Routes.HEALTH) {
            HealthScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SYNC) {
            SyncScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.CATEGORY_MANAGE) {
            CategoryManageScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
