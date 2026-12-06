package dev.finhorizons.core

import dev.finhorizons.core.security.PinHash
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PinHashTest {

    @Test
    fun hashVerifiesPinAndRejectsWrong() {
        val salt = PinHash.newSalt()
        val hash = PinHash.hash("1234", salt)
        assertTrue(PinHash.verify("1234", salt, hash))
        assertFalse(PinHash.verify("1235", salt, hash))
        assertFalse(PinHash.verify("1234", PinHash.newSalt(), hash))
        assertFalse(PinHash.verify("1234", "", hash))
        assertFalse(PinHash.verify("1234", salt, ""))
    }

    @Test
    fun differentSaltsProduceDifferentHashes() {
        val a = PinHash.hash("0000", PinHash.newSalt())
        val b = PinHash.hash("0000", PinHash.newSalt())
        assertTrue(a != b)
        assertTrue(a.length == 64)
    }
}
