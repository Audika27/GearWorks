package com.Gearworks.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthFlowTest {

    @Test
    fun splashGoesToLoginWhenNoSessionAndNotGuest() {
        assertEquals(
            AppStartupScreen.LOGIN,
            StartupRouter.afterSplash(hasSession = false, guestMode = false)
        )
    }

    @Test
    fun savedSessionSkipsLogin() {
        assertEquals(
            AppStartupScreen.LOADING,
            StartupRouter.afterSplash(hasSession = true, guestMode = false)
        )
    }

    @Test
    fun guestModeSkipsLogin() {
        assertEquals(
            AppStartupScreen.LOADING,
            StartupRouter.afterSplash(hasSession = false, guestMode = true)
        )
    }

    @Test
    fun sessionWithoutExpiryIsTreatedAsUsable() {
        val session = SupabaseCloud.Session(token = "token", userId = "user")
        assertFalse(session.isExpired(nowMillis = Long.MAX_VALUE))
    }

    @Test
    fun expiredSessionIsDetectedWithFiveMinuteSkew() {
        val session = SupabaseCloud.Session(
            token = "token",
            userId = "user",
            expiresAtMillis = 1_000_000L
        )
        assertFalse(session.isExpired(nowMillis = 600_000L))
        assertTrue(session.isExpired(nowMillis = 700_000L))
        assertTrue(session.isExpired(nowMillis = 1_000_000L))
    }

    @Test
    fun emptyEmailIsRejectedBeforeNetworkCall() {
        val result = AuthService().signIn(email = "", password = "password")
        assertTrue(result is AuthResult.Failed)
        assertEquals("Email belum diisi.", (result as AuthResult.Failed).message)
    }

    @Test
    fun malformedEmailIsRejectedBeforeNetworkCall() {
        val result = AuthService().signUp(email = "bukan-email", password = "password")
        assertTrue(result is AuthResult.Failed)
        assertEquals("Format email belum benar.", (result as AuthResult.Failed).message)
    }

    @Test
    fun shortPasswordIsRejectedBeforeNetworkCall() {
        val result = AuthService().signIn(email = "hero@example.com", password = "123")
        assertTrue(result is AuthResult.Failed)
        assertEquals("Password minimal 6 karakter.", (result as AuthResult.Failed).message)
    }
}
