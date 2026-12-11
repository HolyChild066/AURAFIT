package com.aurafit.app.domain

import com.aurafit.app.data.repository.SupabaseAuthCallbackParser
import com.aurafit.app.data.sync.SyncRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.UUID

class SupabaseAuthAndSyncTest {

    @Test
    fun authCallbackParserExtractsFragmentTokens() {
        val uri = "aurafit://auth-callback#access_token=jwt_abc_123&refresh_token=ref_456&token_type=bearer"
        val parsed = SupabaseAuthCallbackParser.parse(uri)
        assertNotNull(parsed)
        assertEquals("jwt_abc_123", parsed!!.accessToken)
        assertEquals("ref_456", parsed.refreshToken)
        assertEquals("", parsed.errorDescription)
    }

    @Test
    fun authCallbackParserExtractsQueryErrorAndIgnoresOtherSchemes() {
        val errUri = "aurafit://auth-callback?error=access_denied&error_description=User+cancelled+login"
        val parsed = SupabaseAuthCallbackParser.parse(errUri)
        assertNotNull(parsed)
        assertEquals("", parsed!!.accessToken)
        assertEquals("User cancelled login", parsed.errorDescription)

        assertNull(SupabaseAuthCallbackParser.parse("https://example.com/callback#access_token=abc"))
        assertNull(SupabaseAuthCallbackParser.parse(null))
    }

    @Test
    fun deterministicRemoteUuidIsStableAndValid() {
        val a1 = SyncRepository.deterministicRemoteUuid("food", 42L)
        val a2 = SyncRepository.deterministicRemoteUuid("food", 42L)
        val b = SyncRepository.deterministicRemoteUuid("mealplan", 42L)
        assertEquals(a1, a2)
        assertNotEquals(a1, b)
        assertNotNull(UUID.fromString(a1))
        assertNotNull(UUID.fromString(b))
    }
}
