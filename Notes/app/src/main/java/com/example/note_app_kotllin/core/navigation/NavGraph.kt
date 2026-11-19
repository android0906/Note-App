package com.example.note_app_kotllin.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.note_app_kotllin.ui.screens.auth.login.LoginScreen
import com.example.note_app_kotllin.ui.screens.auth.register.RegistrationScreen
import com.example.note_app_kotllin.ui.screens.home.HomeScreen
import com.example.note_app_kotllin.ui.screens.note_detail.NoteDetailScreen
import com.example.note_app_kotllin.ui.screens.profile.ProfileRoute
import com.example.note_app_kotllin.ui.screens.splash.SplashScreen
import com.example.note_app_kotllin.ui.screens.splash.SplashViewModel
import com.example.note_app_kotllin.ui.screens.user_style.UserStyleScreen

@Composable
fun NoteAppNavGraph(
    navController: NavHostController = rememberNavController(),
    splashViewModel: SplashViewModel = hiltViewModel()
) {
    val state by splashViewModel.state.collectAsStateWithLifecycle()
    val entry by navController.currentBackStackEntryAsState()
    val destination = entry?.destination
    val authRoute = destination?.hasRoute<Login>() == true ||
        destination?.hasRoute<Register>() == true
    val contentRoute = destination?.hasRoute<Home>() == true ||
        destination?.hasRoute<Profile>() == true ||
        destination?.hasRoute<UserStyle>() == true ||
        destination?.hasRoute<NoteDetail>() == true

    LaunchedEffect(state, destination) {
        if (state.isLoading || destination == null) return@LaunchedEffect
        if (state.isAuthenticated && !contentRoute) {
            navController.navigate(Home) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        } else if (!state.isAuthenticated && !authRoute) {
            navController.navigate(Login) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
    }

    NavHost(navController = navController, startDestination = Splash) {
        composable<Splash> { SplashScreen() }
        composable<Login> {
            if (state.isLoading) SplashScreen()
            else if (!state.isAuthenticated) {
                LoginScreen(onRegister = { navController.navigate(Register) { launchSingleTop = true } })
            }
        }
        composable<Register> {
            if (state.isLoading) SplashScreen()
            else if (!state.isAuthenticated) {
                RegistrationScreen(onLogin = { navController.popBackStack<Login>(inclusive = false) })
            }
        }
        composable<Home> {
            if (state.isAuthenticated) {
                HomeScreen(navController = navController)
            } else if (state.isLoading) {
                SplashScreen()
            }
        }
        composable<Profile> {
            if (state.isAuthenticated) {
                ProfileRoute(
                    onBackClick = { navController.popBackStack() },
                    onUserStyleClick = { navController.navigate(UserStyle) { launchSingleTop = true } }
                )
            } else if (state.isLoading) {
                SplashScreen()
            }
        }
        composable<UserStyle> {
            if (state.isAuthenticated) {
                UserStyleScreen(onBack = { navController.popBackStack() })
            } else if (state.isLoading) {
                SplashScreen()
            }
        }
        composable<NoteDetail> { backStackEntry ->
            if (state.isAuthenticated) {
                NoteDetailScreen(
                    id = backStackEntry.toRoute<NoteDetail>().id,
                    navController = navController
                )
            } else if (state.isLoading) {
                SplashScreen()
            }
        }
    }
}
