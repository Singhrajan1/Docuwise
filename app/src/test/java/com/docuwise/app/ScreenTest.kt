package com.docuwise.app

import com.docuwise.app.navigation.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ScreenTest {

    @Test
    fun testBottomNavItemsAreNotNull() {
        val items = Screen.bottomNavItems
        assertEquals(4, items.size)
        items.forEach { screen ->
            assertNotNull("Screen in bottomNavItems must not be null", screen)
            assertNotNull("Screen route must not be null", screen.route)
            assertNotNull("Screen title must not be null", screen.title)
        }
    }
}
