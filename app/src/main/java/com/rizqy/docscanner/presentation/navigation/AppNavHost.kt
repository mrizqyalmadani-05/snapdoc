package com.rizqy.docscanner.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rizqy.docscanner.presentation.detail.DetailScreen
import com.rizqy.docscanner.presentation.editor.EditorScreen
import com.rizqy.docscanner.presentation.home.HomeScreen
import com.rizqy.docscanner.presentation.scan.ScanScreen
import com.rizqy.docscanner.presentation.settings.SettingsScreen

private val documentArgument = listOf(
    navArgument("documentId") { type = NavType.LongType },
)

@Composable
fun AppNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Routes.HOME) {

        composable(Routes.HOME) {
            HomeScreen(
                onStartScan = { navController.navigate(Routes.scan(0L)) },
                onOpenDocument = { id -> navController.navigate(Routes.detail(id)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SCAN, arguments = documentArgument) { entry ->
            val documentId = entry.arguments?.getLong("documentId") ?: 0L
            ScanScreen(
                onBack = { navController.popBackStack() },
                onFinished = { finishedDocumentId ->
                    if (documentId == 0L) {
                        navController.navigate(Routes.editor(finishedDocumentId)) {
                            popUpTo(Routes.HOME)
                        }
                    } else {
                        navController.popBackStack()
                    }
                },
            )
        }

        composable(Routes.EDITOR, arguments = documentArgument) { entry ->
            val documentId = entry.arguments?.getLong("documentId") ?: 0L
            EditorScreen(
                onBack = { navController.popBackStack() },
                onAddPage = { navController.navigate(Routes.scan(documentId)) },
                onSaved = { id ->
                    navController.navigate(Routes.detail(id)) {
                        popUpTo(Routes.HOME)
                    }
                },
            )
        }

        composable(Routes.DETAIL, arguments = documentArgument) { entry ->
            val documentId = entry.arguments?.getLong("documentId") ?: 0L
            DetailScreen(
                onBack = { navController.popBackStack() },
                onDeleted = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                },
                onEdit = { navController.navigate(Routes.editor(documentId)) },
            )
        }
    }
}
