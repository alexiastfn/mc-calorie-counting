package mobile.caloriecounter.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import mobile.caloriecounter.R
import mobile.caloriecounter.ui.addfromphoto.AddFromPhotoScreen
import mobile.caloriecounter.ui.fooddetail.FoodDetailScreen
import mobile.caloriecounter.ui.history.HistoryScreen
import mobile.caloriecounter.ui.mealdetail.MealDetailScreen
import mobile.caloriecounter.ui.search.SearchScreen
import mobile.caloriecounter.ui.settings.SettingsScreen
import mobile.caloriecounter.ui.theme.AppColors
import mobile.caloriecounter.ui.today.TodayScreen
import kotlin.reflect.KClass

/** The three top-level destinations shown in the bottom bar. */
private enum class TopLevel(val label: String, @DrawableRes val icon: Int, val route: Any, val routeClass: KClass<*>) {
    TODAY("Today", R.drawable.ic_home, TodayRoute(), TodayRoute::class),
    HISTORY("History", R.drawable.ic_history, HistoryRoute, HistoryRoute::class),
    SETTINGS("Settings", R.drawable.ic_settings, SettingsRoute, SettingsRoute::class),
}

/**
 * The whole navigation graph. Screens never see the NavController: they get plain callbacks,
 * and this file decides what each callback navigates to.
 */
@Composable
fun AppNavHost(navController: NavHostController = rememberNavController()) {
    Scaffold(containerColor = AppColors.Background, bottomBar = { BottomBar(navController) }) { padding ->
        NavHost(
            navController = navController,
            startDestination = TodayRoute(),
            modifier = Modifier.padding(padding),
        ) {
            composable<TodayRoute> {
                TodayScreen(
                    onMealClick = { entryId -> navController.navigate(MealDetailRoute(entryId)) },
                    onSearchClick = { navController.navigate(SearchRoute()) },
                    onPhotoClick = { navController.navigate(AddFromPhotoRoute) },
                )
            }
            composable<SearchRoute> {
                SearchScreen(
                    onFoodClick = { foodId, mealType ->
                        navController.navigate(FoodDetailRoute(foodId, mealType))
                    },
                    onBack = { navController.popBackStack() },
                )
            }
            composable<FoodDetailRoute> {
                FoodDetailScreen(
                    // After logging, return to the Today screen that started the flow.
                    onLogged = { navController.popBackStack<TodayRoute>(inclusive = false) },
                    onBack = { navController.popBackStack() },
                )
            }
            composable<MealDetailRoute> {
                MealDetailScreen(onDone = { navController.popBackStack() })
            }
            composable<AddFromPhotoRoute> {
                AddFromPhotoScreen(onBack = { navController.popBackStack() })
            }
            composable<HistoryRoute> {
                HistoryScreen(onDayClick = { date -> navController.navigate(TodayRoute(date.toString())) })
            }
            composable<SettingsRoute> {
                SettingsScreen()
            }
        }
    }
}

@Composable
private fun BottomBar(navController: NavHostController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    fun navigateTopLevel(item: TopLevel) {
        // Standard top-level navigation: one copy of each tab, and each tab keeps its
        // own back stack when you switch away and come back.
        navController.navigate(item.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    @Composable
    fun RowScope.TabItem(item: TopLevel) {
        BarItem(
            label = item.label,
            icon = item.icon,
            selected = destination?.hierarchy?.any { it.hasRoute(item.routeClass) } == true,
            onClick = { navigateTopLevel(item) },
        )
    }

    Box(Modifier.fillMaxWidth().background(AppColors.Background)) {
        Row(
            modifier = Modifier
                .padding(top = 26.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(AppColors.Card)
                .navigationBarsPadding()
                .height(68.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabItem(TopLevel.TODAY)
            TabItem(TopLevel.HISTORY)
            Spacer(Modifier.width(76.dp))
            BarItem(
                label = "Photo",
                icon = R.drawable.ic_camera,
                selected = destination?.hasRoute(AddFromPhotoRoute::class) == true,
                onClick = { navController.navigate(AddFromPhotoRoute) { launchSingleTop = true } },
            )
            TabItem(TopLevel.SETTINGS)
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(68.dp)
                .border(5.dp, AppColors.Background, CircleShape)
                .padding(5.dp)
                .clip(CircleShape)
                .background(AppColors.Lime)
                .clickable { navController.navigate(SearchRoute()) { launchSingleTop = true } },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_add),
                contentDescription = "Add food",
                tint = AppColors.OnAccent,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun RowScope.BarItem(label: String, @DrawableRes icon: Int, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) AppColors.Lime else AppColors.TextSecondary
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}
