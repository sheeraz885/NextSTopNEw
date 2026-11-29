package com.yourteam.nextstop.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable
    data object Login : AppRoute

    @Serializable
    data object StudentGraph : AppRoute

    @Serializable
    data object DriverGraph : AppRoute

    @Serializable
    data object AdminGraph : AppRoute

    @Serializable
    data object HomeStopSetup : AppRoute

    @Serializable
    data object StudentHome : AppRoute

    @Serializable
    data object DriverHome : AppRoute

    @Serializable
    data object AdminHome : AppRoute
}
