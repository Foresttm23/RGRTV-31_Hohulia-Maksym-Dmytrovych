package ua.kpi.hydromonitor.module1

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.hydromonitor.model.UserRole
import ua.kpi.hydromonitor.ui.navigation.Destinations

class RoleAccessTest {

    @Test
    fun `observer has no control section in bottom bar`() {
        val routes = Destinations.visibleBottomBar(UserRole.OBSERVER).map { it.route }
        assertEquals(listOf("overview", "cascade", "analytics", "sensors"), routes)
        assertFalse(Destinations.control.isAllowed(UserRole.OBSERVER))
    }

    @Test
    fun `engineer and admin see every section`() {
        assertTrue(Destinations.control.isAllowed(UserRole.ENGINEER))
        assertEquals(Destinations.bottomBar, Destinations.visibleBottomBar(UserRole.ENGINEER))
        assertEquals(Destinations.bottomBar, Destinations.visibleBottomBar(UserRole.ADMIN))
    }
}
