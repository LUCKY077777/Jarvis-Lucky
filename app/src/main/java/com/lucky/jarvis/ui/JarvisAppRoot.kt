package com.lucky.jarvis.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.theme.JarvisTheme
import com.lucky.jarvis.ui.navigation.JarvisRoute
import com.lucky.jarvis.ui.screens.AboutScreen
import com.lucky.jarvis.ui.screens.AccessibilitySettingsScreen
import com.lucky.jarvis.ui.screens.AppShortcutsScreen
import com.lucky.jarvis.ui.screens.CommandHistoryScreen
import com.lucky.jarvis.ui.screens.CustomCommandsScreen
import com.lucky.jarvis.ui.screens.MainShellScreen
import com.lucky.jarvis.ui.screens.OfflineModelSetupScreen
import com.lucky.jarvis.ui.screens.OnboardingScreen
import com.lucky.jarvis.ui.screens.PermissionSetupScreen
import com.lucky.jarvis.ui.screens.PrivacySecurityScreen
import com.lucky.jarvis.ui.screens.SplashScreen
import com.lucky.jarvis.ui.screens.SupportedCommandsScreen
import com.lucky.jarvis.ui.screens.VoiceCommandScreen
import com.lucky.jarvis.ui.screens.VoiceSettingsScreen
import com.lucky.jarvis.ui.screens.WakeWordSettingsScreen
import com.lucky.jarvis.ui.screens.WelcomeScreen
import com.lucky.jarvis.ui.viewmodel.JarvisViewModel

@Composable
fun JarvisAppRoot(
    viewModel: JarvisViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    JarvisTheme(darkTheme = prefs.darkThemeEnabled) {
        NavHost(
            navController = navController,
            startDestination = JarvisRoute.Splash,
        ) {
        composable<JarvisRoute.Splash> {
            SplashScreen(
                onboardingCompleted = prefs.onboardingCompleted,
                onNavigateToWelcome = {
                    navController.navigate(JarvisRoute.Welcome) {
                        popUpTo(JarvisRoute.Splash) { inclusive = true }
                    }
                },
                onNavigateToDashboard = {
                    navController.navigate(JarvisRoute.Dashboard) {
                        popUpTo(JarvisRoute.Splash) { inclusive = true }
                    }
                },
            )
        }

        composable<JarvisRoute.Welcome> {
            WelcomeScreen(
                onGetStarted = { navController.navigate(JarvisRoute.Onboarding) },
            )
        }

        composable<JarvisRoute.Onboarding> {
            OnboardingScreen(
                onFinishOnboarding = { navController.navigate(JarvisRoute.PermissionSetup(fromSetup = true)) },
                onSkip = {
                    viewModel.completeOnboarding()
                    navController.navigate(JarvisRoute.Dashboard) {
                        popUpTo(JarvisRoute.Welcome) { inclusive = true }
                    }
                },
            )
        }

        composable<JarvisRoute.PermissionSetup> { entry ->
            val args = entry.toRoute<JarvisRoute.PermissionSetup>()
            PermissionSetupScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onContinueToModels = if (args.fromSetup) {
                    { navController.navigate(JarvisRoute.OfflineModelSetup(fromSetup = true)) }
                } else null,
            )
        }

        composable<JarvisRoute.OfflineModelSetup> { entry ->
            val args = entry.toRoute<JarvisRoute.OfflineModelSetup>()
            OfflineModelSetupScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onFinishSetup = if (args.fromSetup) {
                    {
                        viewModel.completeOnboarding()
                        navController.navigate(JarvisRoute.Dashboard) {
                            popUpTo(JarvisRoute.Welcome) { inclusive = true }
                        }
                    }
                } else null,
            )
        }

        composable<JarvisRoute.Dashboard> {
            MainShellScreen(
                viewModel = viewModel,
                onNavigate = { route -> navController.navigate(route) },
            )
        }

        composable<JarvisRoute.VoiceCommand> {
            VoiceCommandScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable<JarvisRoute.SupportedCommands> {
            SupportedCommandsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onRunAndReturn = { navController.popBackStack() },
            )
        }

        composable<JarvisRoute.CustomCommands> {
            CustomCommandsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable<JarvisRoute.AppShortcuts> {
            AppShortcutsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable<JarvisRoute.VoiceSettings> {
            VoiceSettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable<JarvisRoute.WakeWordSettings> {
            WakeWordSettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable<JarvisRoute.AccessibilitySettings> {
            AccessibilitySettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable<JarvisRoute.CommandHistory> {
            CommandHistoryScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onRerunAndReturn = { navController.popBackStack() },
            )
        }

        composable<JarvisRoute.PrivacySecurity> {
            PrivacySecurityScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable<JarvisRoute.About> {
            AboutScreen(
                onBack = { navController.popBackStack() },
            )
        }
        }
    }
}
