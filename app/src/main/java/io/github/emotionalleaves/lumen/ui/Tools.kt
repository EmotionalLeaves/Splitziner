package io.github.emotionalleaves.lumen.ui

import androidx.compose.runtime.Composable

/** Screens for the built-in apps that have their own list-style layout (BIOS check, Save backup, Game files). */
@Composable
fun ToolScreen(nav: Nav, dims: Dims, screen: Screen) {
    MonitorScreen(nav, dims)
}
