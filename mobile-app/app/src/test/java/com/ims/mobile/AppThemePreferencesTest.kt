package com.ims.mobile

import com.ims.mobile.data.local.datastore.AppThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class AppThemePreferencesTest {

    @Test
    fun `fromStorageValue returns LIGHT for light string`() {
        val mode = AppThemeMode.fromStorageValue("light")
        assertEquals(AppThemeMode.LIGHT, mode)
        assertEquals("Light", mode.displayName)
    }

    @Test
    fun `fromStorageValue returns DARK for dark string`() {
        val mode = AppThemeMode.fromStorageValue("dark")
        assertEquals(AppThemeMode.DARK, mode)
        assertEquals("Dark", mode.displayName)
    }

    @Test
    fun `fromStorageValue returns SYSTEM for system string`() {
        val mode = AppThemeMode.fromStorageValue("system")
        assertEquals(AppThemeMode.SYSTEM, mode)
        assertEquals("System Default", mode.displayName)
    }

    @Test
    fun `fromStorageValue defaults to SYSTEM for null or invalid value`() {
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStorageValue(null))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStorageValue(""))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStorageValue("auto"))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStorageValue("unknown_mode"))
    }

    @Test
    fun `AppThemeMode values have correct storage keys`() {
        assertEquals("light", AppThemeMode.LIGHT.storageValue)
        assertEquals("dark", AppThemeMode.DARK.storageValue)
        assertEquals("system", AppThemeMode.SYSTEM.storageValue)
    }
}
