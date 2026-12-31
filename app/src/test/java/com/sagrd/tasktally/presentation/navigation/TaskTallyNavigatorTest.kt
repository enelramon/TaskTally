package com.sagrd.tasktally.presentation.navigation

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskTallyNavigatorTest {

    @Test
    fun `navigate agrega destino y evita duplicados consecutivos`() {
        val stack = mutableListOf<NavKey>(Screen.MentorTareas)
        val navigator = TaskTallyNavigator(stack)

        navigator.navigate(Screen.CreateTarea)
        navigator.navigate(Screen.CreateTarea)

        assertEquals(listOf<NavKey>(Screen.MentorTareas, Screen.CreateTarea), stack)
        assertEquals(Screen.CreateTarea, navigator.currentScreen)
    }

    @Test
    fun `goBack elimina el ultimo destino pero nunca deja la pila vacia`() {
        val stack = mutableListOf<NavKey>(Screen.Login, Screen.Register)
        val navigator = TaskTallyNavigator(stack)

        assertTrue(navigator.goBack())
        assertEquals(listOf<NavKey>(Screen.Login), stack)

        assertFalse(navigator.goBack())
        assertEquals(listOf<NavKey>(Screen.Login), stack)
    }

    @Test
    fun `replaceAll limpia la pila previa y deja un unico destino`() {
        val stack = mutableListOf<NavKey>(Screen.MentorTareas, Screen.EditTarea("t1"))
        val navigator = TaskTallyNavigator(stack)

        navigator.replaceAll(Screen.Login)

        assertEquals(listOf<NavKey>(Screen.Login), stack)
        assertEquals(Screen.Login, navigator.currentScreen)
    }

    @Test
    fun `navigateTopLevel conserva home de mentor en base y cambia pestana`() {
        val stack = mutableListOf<NavKey>(Screen.MentorTareas)
        val navigator = TaskTallyNavigator(stack)

        navigator.navigateTopLevel(Screen.MentorTienda, isMentor = true)
        assertEquals(listOf<NavKey>(Screen.MentorTareas, Screen.MentorTienda), stack)

        navigator.navigateTopLevel(Screen.MentorPerfil, isMentor = true)
        assertEquals(listOf<NavKey>(Screen.MentorTareas, Screen.MentorPerfil), stack)

        navigator.navigateTopLevel(Screen.MentorTareas, isMentor = true)
        assertEquals(listOf<NavKey>(Screen.MentorTareas), stack)
    }

    @Test
    fun `navigateTopLevel conserva home de gema en base y vuelve a home con goBack`() {
        val stack = mutableListOf<NavKey>(Screen.Tareas)
        val navigator = TaskTallyNavigator(stack)

        navigator.navigateTopLevel(Screen.Perfil, isMentor = false)
        navigator.navigate(Screen.Zona)
        assertEquals(listOf<NavKey>(Screen.Tareas, Screen.Perfil, Screen.Zona), stack)

        assertTrue(navigator.goBack())
        assertEquals(Screen.Perfil, navigator.currentScreen)

        assertTrue(navigator.goBack())
        assertEquals(Screen.Tareas, navigator.currentScreen)
    }

    @Test
    fun `showsBottomBar oculta barra en auth, creacion y edicion`() {
        assertTrue(Screen.Tareas.showsBottomBar)
        assertTrue(Screen.MentorTareas.showsBottomBar)
        assertTrue(Screen.Zona.showsBottomBar)

        assertFalse(Screen.Login.showsBottomBar)
        assertFalse(Screen.Register.showsBottomBar)
        assertFalse(Screen.ZoneAccess.showsBottomBar)
        assertFalse(Screen.CreateTarea.showsBottomBar)
        assertFalse(Screen.EditTarea("42").showsBottomBar)
        assertFalse(Screen.CreateRecompensa.showsBottomBar)
        assertFalse(Screen.EditRecompensa("7").showsBottomBar)
    }

    @Test
    fun `isAllowedFor valida acceso por sesion, rol y zona`() {
        assertTrue(Screen.Login.isAllowedFor(isLoggedIn = false, userRole = null, hasZoneAccess = false))
        assertTrue(Screen.Register.isAllowedFor(isLoggedIn = false, userRole = null, hasZoneAccess = false))
        assertFalse(Screen.Tareas.isAllowedFor(isLoggedIn = false, userRole = null, hasZoneAccess = false))

        assertTrue(Screen.ZoneAccess.isAllowedFor(isLoggedIn = true, userRole = "gema", hasZoneAccess = false))
        assertFalse(Screen.Tareas.isAllowedFor(isLoggedIn = true, userRole = "gema", hasZoneAccess = false))

        assertTrue(Screen.Tareas.isAllowedFor(isLoggedIn = true, userRole = "gema", hasZoneAccess = true))
        assertFalse(Screen.MentorTareas.isAllowedFor(isLoggedIn = true, userRole = "gema", hasZoneAccess = true))

        assertTrue(Screen.EditTarea("1").isAllowedFor(isLoggedIn = true, userRole = "mentor", hasZoneAccess = false))
        assertTrue(Screen.Zona.isAllowedFor(isLoggedIn = true, userRole = "mentor", hasZoneAccess = false))
        assertFalse(Screen.Tienda.isAllowedFor(isLoggedIn = true, userRole = "mentor", hasZoneAccess = true))
    }
}
