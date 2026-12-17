package com.luffy.vaadacheck.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

object Routes {
    const val HOME = "home"
    const val SCAN = "scan"
    const val LISTEN = "listen"
    const val SAMPLE = "sample"
}

@Composable
fun VaadaNavHost() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onScan = { nav.navigate(Routes.SCAN) },
                onListen = { nav.navigate(Routes.LISTEN) },
                onSample = { nav.navigate(Routes.SAMPLE) },
            )
        }
        composable(Routes.SCAN) { NotBuiltYetScreen("Scanning", 3) { nav.popBackStack() } }
        composable(Routes.SAMPLE) { NotBuiltYetScreen("The sample", 3) { nav.popBackStack() } }
        composable(Routes.LISTEN) { NotBuiltYetScreen("Listening", 4) { nav.popBackStack() } }
    }
}
