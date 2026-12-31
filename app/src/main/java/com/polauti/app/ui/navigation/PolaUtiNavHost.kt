package com.polauti.app.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.polauti.app.ui.gallery.GalleryScreen
import com.polauti.app.ui.gallery.GalleryViewModel
import com.polauti.app.ui.importing.ImportPatternScreen
import com.polauti.app.ui.importing.ImportPatternViewModel
import com.polauti.app.ui.project.ProjectScreen
import com.polauti.app.ui.project.ProjectViewModel

private object Routes {
    const val GALLERY = "gallery"
    const val IMPORT = "import"
    const val PROJECT = "project/{projectId}"
    const val PRINT = "print/{projectId}"

    fun project(id: Long) = "project/$id"
    fun print(id: Long) = "print/$id"
}

@Composable
fun PolaUtiNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.GALLERY,
    ) {
        composable(Routes.GALLERY) {
            val vm: GalleryViewModel = viewModel()
            GalleryScreen(
                viewModel = vm,
                onAddNew = { navController.navigate(Routes.IMPORT) },
                onOpenProject = { id -> navController.navigate(Routes.project(id)) },
            )
        }

        composable(Routes.IMPORT) {
            val vm: ImportPatternViewModel = viewModel()
            ImportPatternScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onProjectCreated = { newId ->
                    navController.navigate(Routes.project(newId)) {
                        popUpTo(Routes.GALLERY)
                    }
                },
            )
        }

        composable(
            route = Routes.PROJECT,
            arguments = listOf(navArgument("projectId") { type = NavType.LongType }),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val app = LocalContext.current.applicationContext as Application
            val vm: ProjectViewModel = viewModel(
                key = "project_$projectId",
                factory = ProjectViewModel.factory(app, projectId),
            )
            ProjectScreen(
                viewModel = vm,
                onBackToGallery = {
                    navController.popBackStack(Routes.GALLERY, inclusive = false)
                },
                onOpenPrintA4 = { id ->
                    navController.navigate(Routes.print(id))
                },
            )
        }

        composable(
            route = Routes.PRINT,
            arguments = listOf(navArgument("projectId") { type = NavType.LongType }),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Cetak A4 #$projectId — segera hadir di Tahap 5")
            }
        }
    }
}
