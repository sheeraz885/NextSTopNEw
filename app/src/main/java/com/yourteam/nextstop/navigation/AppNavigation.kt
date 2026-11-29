package com.yourteam.nextstop.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.google.firebase.auth.FirebaseAuth
import com.yourteam.nextstop.NextStopApplication
import com.yourteam.nextstop.ui.admin.AdminHomeScreen
import com.yourteam.nextstop.ui.admin.AdminViewModel
import com.yourteam.nextstop.ui.auth.AuthState
import com.yourteam.nextstop.ui.auth.AuthViewModel
import com.yourteam.nextstop.ui.auth.LoginScreen
import com.yourteam.nextstop.ui.driver.DriverHomeScreen
import com.yourteam.nextstop.ui.driver.DriverViewModel
import com.yourteam.nextstop.ui.student.HomeStopSetupScreen
import com.yourteam.nextstop.ui.student.HomeStopSetupViewModel
import com.yourteam.nextstop.ui.student.StudentHomeScreen
import com.yourteam.nextstop.ui.student.StudentViewModel

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val appContainer = (context.applicationContext as NextStopApplication).container

    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModel.Factory(appContainer.authRepository)
    )
    val authState by authViewModel.authState.collectAsStateWithLifecycle()

    var currentFirebaseUid by remember { mutableStateOf(appContainer.auth.currentUser?.uid) }
    DisposableEffect(appContainer.auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentFirebaseUid = firebaseAuth.currentUser?.uid
        }
        appContainer.auth.addAuthStateListener(listener)
        onDispose { appContainer.auth.removeAuthStateListener(listener) }
    }

    if (authState is AuthState.Initializing) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val signedInState = authState as? AuthState.Success
    val activeUid = currentFirebaseUid

    if (signedInState == null || activeUid == null) {
        LoginScreen(authViewModel = authViewModel)
        return
    }

    key(activeUid) {
        val navController = rememberNavController()
        val startGraph: AppRoute = when (signedInState.role) {
            "admin" -> AppRoute.AdminGraph
            "driver" -> AppRoute.DriverGraph
            else -> AppRoute.StudentGraph
        }

        NavHost(
            navController = navController,
            startDestination = startGraph
        ) {
            navigation<AppRoute.StudentGraph>(startDestination = AppRoute.StudentHome) {
                composable<AppRoute.HomeStopSetup> {
                    val setupViewModel: HomeStopSetupViewModel = viewModel(
                        key = "setup_$activeUid",
                        factory = HomeStopSetupViewModel.Factory(appContainer.studentRepository)
                    )
                    HomeStopSetupScreen(
                        viewModel = setupViewModel,
                        onSetupComplete = {
                            navController.navigate(AppRoute.StudentHome) {
                                popUpTo<AppRoute.HomeStopSetup> { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable<AppRoute.StudentHome> {
                    val studentViewModel: StudentViewModel = viewModel(
                        key = "student_$activeUid",
                        factory = StudentViewModel.Factory(
                            appContainer.studentRepository,
                            appContainer.proximityNotificationService
                        )
                    )
                    StudentHomeScreen(
                        viewModel = studentViewModel,
                        onNeedsSetup = {
                            navController.navigate(AppRoute.HomeStopSetup) {
                                launchSingleTop = true
                            }
                        },
                        onLogout = { authViewModel.logout() }
                    )
                }
            }

            navigation<AppRoute.DriverGraph>(startDestination = AppRoute.DriverHome) {
                composable<AppRoute.DriverHome> {
                    val driverViewModel: DriverViewModel = viewModel(
                        key = "driver_$activeUid",
                        factory = DriverViewModel.Factory(
                            context.applicationContext,
                            appContainer.driverRepository
                        )
                    )
                    DriverHomeScreen(
                        viewModel = driverViewModel,
                        onLogout = { authViewModel.logout() }
                    )
                }
            }

            navigation<AppRoute.AdminGraph>(startDestination = AppRoute.AdminHome) {
                composable<AppRoute.AdminHome> {
                    val adminViewModel: AdminViewModel = viewModel(
                        key = "admin_$activeUid",
                        factory = AdminViewModel.Factory(appContainer.adminRepository)
                    )
                    AdminHomeScreen(
                        viewModel = adminViewModel,
                        onLogout = { authViewModel.logout() }
                    )
                }
            }
        }
    }
}
