package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.VizorViewModel
import com.example.ui.screens.CameraLevelScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LabScreen
import com.example.ui.screens.LessonDetailScreen
import com.example.ui.theme.VizorTheme

private object Routes {
    const val HOME = "home"
    const val CAMERA = "camera"
    const val LAB = "lab"
    const val GALLERY = "gallery"
    const val LESSON = "lesson/{lessonId}"
    fun lesson(id: String) = "lesson/$id"
}

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    private val viewModel: VizorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            VizorTheme(darkTheme = uiState.preferences.darkTheme) {
                VizorAppShell(
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun VizorAppShell(
    viewModel: VizorViewModel,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Routes.HOME

    val tabs = listOf(
        NavTab(Routes.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
        NavTab(Routes.CAMERA, R.string.nav_camera, Icons.Rounded.CameraAlt, Icons.Outlined.CameraAlt),
        NavTab(Routes.LAB, R.string.nav_lab, Icons.Rounded.Science, Icons.Outlined.Science),
        NavTab(Routes.GALLERY, R.string.nav_gallery, Icons.Rounded.PhotoLibrary, Icons.Outlined.PhotoLibrary)
    )

    val showChrome = currentRoute in tabs.map { it.route }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = modifier) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (showChrome && useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            uiState = uiState,
                            onSelectLevel = viewModel::setLevelFilter,
                            onOpenLesson = { id -> navController.navigate(Routes.lesson(id)) },
                            onOpenCamera = { navigateToTab(Routes.CAMERA) },
                            onOpenLabTab = { idx ->
                                viewModel.setLabTab(idx)
                                navigateToTab(Routes.LAB)
                            }
                        )
                    }

                    composable(Routes.CAMERA) {
                        CameraLevelScreen(
                            preferences = uiState.preferences,
                            onToggleSound = viewModel::setSoundEnabled,
                            onToggleHaptic = viewModel::setHapticEnabled,
                            onToggleCoach = viewModel::setCoachEnabled,
                            onSelectGrid = viewModel::setSelectedGrid,
                            onRequestExpertCritique = viewModel::requestExpertCritique,
                            onSavePhotoEntity = viewModel::savePhotoEntity
                        )
                    }

                    composable(Routes.LAB) {
                        LabScreen(
                            selectedTab = uiState.selectedLabTab,
                            spots = uiState.spots,
                            onSelectTab = viewModel::setLabTab,
                            onAddSpot = viewModel::addSpot,
                            onDeleteSpot = viewModel::deleteSpot,
                            onAwardLevelBadge = viewModel::awardLevelBadge,
                            onAwardExposureBadge = viewModel::awardExposureBadge,
                            onAwardCompositionBadge = viewModel::awardCompositionBadge
                        )
                    }

                    composable(Routes.GALLERY) {
                        GalleryScreen(
                            uiState = uiState,
                            onSavePhotoEntity = viewModel::savePhotoEntity,
                            onDeletePhoto = viewModel::deleteGalleryPhoto,
                            onToggleDarkTheme = viewModel::setDarkTheme,
                            onToggleSound = viewModel::setSoundEnabled,
                            onToggleHaptic = viewModel::setHapticEnabled,
                            onToggleKvkkConsent = viewModel::setKvkkConsent,
                            onRequestExpertCritique = viewModel::requestExpertCritique
                        )
                    }

                    composable(
                        route = Routes.LESSON,
                        arguments = listOf(navArgument("lessonId") { type = NavType.StringType })
                    ) { entry ->
                        val lessonId = entry.arguments?.getString("lessonId").orEmpty()
                        val lesson = uiState.lessons.firstOrNull { it.id == lessonId }
                        if (lesson != null) {
                            LessonDetailScreen(
                                lesson = lesson,
                                onBack = { navController.popBackStack() },
                                onOpenSimulator = { idx ->
                                    viewModel.setLabTab(idx)
                                    navigateToTab(Routes.LAB)
                                },
                                onOpenCamera = { navigateToTab(Routes.CAMERA) },
                                onCompleteLesson = viewModel::completeLesson
                            )
                        }
                    }
                }
            }
        }
    }

    // One-time KVKK / GDPR Privacy & Consent Dialog
    if (!uiState.preferences.kvkkBannerShown) {
        AlertDialog(
            onDismissRequest = { viewModel.setKvkkConsent(false) },
            title = { Text(stringResource(R.string.privacy_title)) },
            text = { Text(stringResource(R.string.privacy_body)) },
            confirmButton = {
                Button(
                    onClick = { viewModel.setKvkkConsent(true) },
                    modifier = Modifier.testTag("kvkk_accept_btn")
                ) {
                    Text(stringResource(R.string.privacy_accept))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.setKvkkConsent(false) },
                    modifier = Modifier.testTag("kvkk_decline_btn")
                ) {
                    Text(stringResource(R.string.privacy_decline))
                }
            }
        )
    }
}
