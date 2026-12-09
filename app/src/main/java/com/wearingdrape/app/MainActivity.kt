package com.wearingdrape.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.wearingdrape.app.ui.addgarment.AddGarmentScreen
import com.wearingdrape.app.ui.closet.ClosetListScreen
import com.wearingdrape.app.ui.outfits.OutfitsScreen
import com.wearingdrape.app.ui.stylist.StylistScreen
import com.wearingdrape.app.ui.theme.WearingDrapeTheme

private enum class TopDestination(
    val route: String,
    val labelRes: Int,
    val iconRes: Int,
) {
    CLOSET("closet", R.string.nav_closet, R.drawable.ic_hanger),
    STYLIST("stylist", R.string.nav_stylist, R.drawable.ic_sparkles),
    OUTFITS("outfits", R.string.nav_outfits, R.drawable.ic_lookbook),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WearingDrapeTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    WearingDrapeRoot()
                }
            }
        }
    }
}

@Composable
private fun WearingDrapeRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var showSavedMessage by remember { mutableStateOf(false) }
    var preselectedGarmentId by remember { mutableStateOf<Long?>(null) }

    val showBottomBar = currentRoute in TopDestination.entries.map { it.route }

    val navigateToTop: (TopDestination) -> Unit = { dest ->
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    TopDestination.entries.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTop(dest) },
                            icon = {
                                Icon(
                                    painter = painterResource(dest.iconRes),
                                    contentDescription = stringResource(dest.labelRes),
                                    modifier = Modifier.size(22.dp),
                                )
                            },
                            label = { Text(stringResource(dest.labelRes)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp),
        ) {
            NavHost(
                navController = navController,
                startDestination = TopDestination.CLOSET.route,
            ) {
                composable(TopDestination.CLOSET.route) {
                    ClosetListScreen(
                        onAddGarment = { navController.navigate("addGarment") },
                        onBuildOutfitWith = { garmentId ->
                            preselectedGarmentId = garmentId
                            navigateToTop(TopDestination.STYLIST)
                        },
                        showSavedMessage = showSavedMessage,
                        onSavedMessageShown = { showSavedMessage = false },
                    )
                }
                composable(TopDestination.STYLIST.route) {
                    StylistScreen(
                        preselectedGarmentId = preselectedGarmentId,
                        onPreselectionConsumed = { preselectedGarmentId = null },
                        onAddGarmentClick = { navController.navigate("addGarment") },
                    )
                }
                composable(TopDestination.OUTFITS.route) {
                    OutfitsScreen(
                        onGoToStylist = { navigateToTop(TopDestination.STYLIST) },
                    )
                }
                composable("addGarment") {
                    AddGarmentScreen(
                        onSaved = {
                            showSavedMessage = true
                            navController.popBackStack()
                        },
                        onCancel = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
