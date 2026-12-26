package dev.maplesu.manager.liteweb.daemon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretCodePolicyTest {

    @Test
    fun sanitizeTrimsFiltersDigitsAndCapsLength() {
        assertEquals("70707", SecretCodePolicy.sanitize(" 70707 "))
        assertEquals("123456789012", SecretCodePolicy.sanitize("12345678901234"))
        assertEquals("123", SecretCodePolicy.sanitize("1a2b3c"))
        assertEquals(null, SecretCodePolicy.sanitize(null))
        assertEquals(null, SecretCodePolicy.sanitize("abc"))
        assertEquals(null, SecretCodePolicy.sanitize("   "))
    }

    @Test
    fun acceptedTakesUnionOfSources() {
        val codes = SecretCodePolicy.accepted("111", "222", " 111 ", "333")
        assertEquals(setOf("111", "222", "333"), codes)
    }

    @Test
    fun acceptedFallsBackToDefaultOnlyWhenNothingConfigured() {
        assertEquals(setOf(SecretCodePolicy.DEFAULT_CODE), SecretCodePolicy.accepted(null, "", "abc"))
        assertEquals(setOf("999"), SecretCodePolicy.accepted(null, "999"))
    }

    @Test
    fun matchesUsesSanitizedComparison() {
        val accepted = SecretCodePolicy.accepted("70707")
        assertTrue(SecretCodePolicy.matches("70707", accepted))
        assertTrue(SecretCodePolicy.matches(" 70707 ", accepted))
        assertFalse(SecretCodePolicy.matches("70708", accepted))
        assertFalse(SecretCodePolicy.matches(null, accepted))
        assertFalse(SecretCodePolicy.matches("", accepted))
    }

    @Test
    fun defaultCodeIsNotForcedIntoConfiguredSet() {
        val accepted = SecretCodePolicy.accepted("12345")
        assertFalse("配置了自己的密令后，默认值不应再被接受", SecretCodePolicy.matches("70707", accepted))
    }
}
