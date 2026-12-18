package com.ciphertunnel.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class LockedBackupTest {

    @Test
    fun roundTripWithRightPassword() {
        val plain = """{"ssh_password":"p1","v2":{"secret":"uuid-x"}}"""
        val locked = LockedBackup.encrypt(plain, "correct horse")
        assertTrue(LockedBackup.isLocked(locked))
        assertFalse(locked.contains("uuid-x"))
        assertEquals(plain, LockedBackup.decrypt(locked, "correct horse"))
    }

    @Test
    fun wrongPasswordFails() {
        val locked = LockedBackup.encrypt("secret", "correct horse")
        try {
            LockedBackup.decrypt(locked, "wrong password")
            fail("expected failure")
        } catch (expected: Exception) {
            // AEAD tag check rejects the key
        }
    }

    @Test
    fun shortPasswordRejected() {
        try {
            LockedBackup.encrypt("x", "short")
            fail("expected failure")
        } catch (expected: IllegalArgumentException) {
            // ok
        }
    }

    @Test
    fun plainJsonIsNotLocked() {
        assertFalse(LockedBackup.isLocked("""{"format":"cipher-shield-profile"}"""))
    }
}
