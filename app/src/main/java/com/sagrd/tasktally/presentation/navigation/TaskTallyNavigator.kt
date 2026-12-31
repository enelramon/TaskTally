package com.sagrd.tasktally.presentation.navigation

import androidx.navigation3.runtime.NavKey

class TaskTallyNavigator(
    private val backStack: MutableList<NavKey>
) {
    val currentScreen: Screen?
        get() = backStack.lastOrNull() as? Screen

    fun navigate(destination: Screen) {
        if (backStack.lastOrNull() == destination) return
        backStack.add(destination)
    }

    fun navigateTopLevel(destination: Screen, isMentor: Boolean) {
        val homeScreen = if (isMentor) Screen.MentorTareas else Screen.Tareas
        if (backStack.lastOrNull() == destination && backStack.firstOrNull() == homeScreen) return

        if (backStack.firstOrNull() == homeScreen) {
            while (backStack.size > 1) {
                backStack.removeAt(backStack.lastIndex)
            }
        } else {
            replaceAll(homeScreen)
        }

        if (destination != homeScreen) {
            backStack.add(destination)
        }
    }

    fun replaceAll(destination: Screen) {
        if (backStack.size == 1 && backStack.firstOrNull() == destination) return
        backStack.add(destination)
        while (backStack.size > 1) {
            backStack.removeAt(0)
        }
    }

    fun goBack(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }
}
