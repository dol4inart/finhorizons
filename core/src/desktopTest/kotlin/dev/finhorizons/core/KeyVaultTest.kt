package dev.finhorizons.core

import dev.finhorizons.core.security.KeyVault
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KeyVaultTest {

    @Test
    fun wrapUnwrapRoundTrip() {
        val key = KeyVault.newKey()
        val blob = KeyVault.wrap(key, "1234")
        val unwrapped = KeyVault.unwrap(blob, "1234")
        assertTrue(unwrapped != null)
        assertContentEquals(key, unwrapped)
    }

    @Test
    fun wrongSecretFailsToUnwrap() {
        val blob = KeyVault.wrap(KeyVault.newKey(), "1234")
        assertNull(KeyVault.unwrap(blob, "1235"))
        assertNull(KeyVault.unwrap("garbage", "1234"))
    }

    @Test
    fun rewrapWithNewSecretKeepsKey() {
        val key = KeyVault.newKey()
        val byPin = KeyVault.wrap(key, "1111")
        val byMaster = KeyVault.wrap(key, "master-key")
        assertContentEquals(key, KeyVault.unwrap(byPin, "1111"))
        assertContentEquals(key, KeyVault.unwrap(byMaster, "master-key"))
        assertFalse(KeyVault.unwrap(byMaster, "1111") != null)
    }
}
