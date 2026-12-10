package com.andykrd.booxturner.mobile

import android.media.session.PlaybackState
import com.andykrd.booxturner.shared.MediaCommand
import com.andykrd.booxturner.shared.MediaProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

class PhoneCompanionTest {

    @Test
    fun pkceCodeVerifierAndChallengeMatchRfc7636() {
        // RFC 7636 Appendix B official test vector
        val vectorVerifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(expectedChallenge, PhoneSpotifyAuthHelper.generateCodeChallenge(vectorVerifier))

        val verifierA = PhoneSpotifyAuthHelper.generateCodeVerifier()
        val verifierB = PhoneSpotifyAuthHelper.generateCodeVerifier()
        assertEquals(64, verifierA.length)
        assertTrue(verifierA.matches(Regex("^[A-Za-z0-9\\-._~]{43,128}$")))
        assertNotEquals(verifierA, verifierB)

        val challenge = PhoneSpotifyAuthHelper.generateCodeChallenge(verifierA)
        assertEquals(43, challenge.length)
        assertFalse(challenge.contains("="))
        assertFalse(challenge.contains("+"))
        assertFalse(challenge.contains("/"))
    }

    @Test
    fun buildAuthorizeUrlContainsExpectedOAuthParameters() {
        val challenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        val url = PhoneSpotifyAuthHelper.buildAuthorizeUrl(
            clientId = "demo_client_id_123",
            codeChallenge = challenge,
            state = "csrf_state_token"
        )

        val uri = URI(url)
        assertEquals("https", uri.scheme)
        assertEquals("accounts.spotify.com", uri.host)
        assertEquals("/authorize", uri.path)

        val params = uri.rawQuery
            .split("&")
            .associate { pair ->
                val parts = pair.split("=", limit = 2)
                URLDecoder.decode(parts[0], StandardCharsets.UTF_8.name()) to
                    URLDecoder.decode(parts.getOrElse(1) { "" }, StandardCharsets.UTF_8.name())
            }

        assertEquals("demo_client_id_123", params["client_id"])
        assertEquals("code", params["response_type"])
        assertEquals(PhoneSpotifyAuthHelper.REDIRECT_URI, params["redirect_uri"])
        assertEquals("S256", params["code_challenge_method"])
        assertEquals(challenge, params["code_challenge"])
        assertEquals(PhoneSpotifyAuthHelper.SCOPES, params["scope"])
        assertEquals("csrf_state_token", params["state"])
    }

    @Test
    fun mediaProtocolCommandRoundTrip() {
        for (command in MediaCommand.entries) {
            val encoded = MediaProtocol.encodeCommand(command)
            val decoded = MediaProtocol.decodeCommand(encoded)
            assertEquals("Round-trip failed for $command", command, decoded)
        }

        assertNull(MediaProtocol.decodeCommand(null))
        assertNull(MediaProtocol.decodeCommand(ByteArray(0)))
        assertNull(MediaProtocol.decodeCommand("UNKNOWN_CMD".toByteArray(StandardCharsets.UTF_8)))
    }

    @Test
    fun selectPreferredIndexPrioritizesPlayingAndMusicSessions() {
        assertEquals(-1, MediaBridgeRepository.selectPreferredIndex(emptyList()))

        val playingBeatsPausedSpotify = listOf(
            MediaBridgeRepository.SessionCandidate(
                packageName = "com.spotify.music",
                playbackState = PlaybackState.STATE_PAUSED,
                hasMetadata = true
            ),
            MediaBridgeRepository.SessionCandidate(
                packageName = "com.android.chrome",
                playbackState = PlaybackState.STATE_PLAYING,
                hasMetadata = true
            )
        )
        assertEquals(1, MediaBridgeRepository.selectPreferredIndex(playingBeatsPausedSpotify))

        val spotifyBeatsIdleGeneric = listOf(
            MediaBridgeRepository.SessionCandidate(
                packageName = "com.android.chrome",
                playbackState = PlaybackState.STATE_PAUSED,
                hasMetadata = true
            ),
            MediaBridgeRepository.SessionCandidate(
                packageName = "com.spotify.music",
                playbackState = PlaybackState.STATE_PAUSED,
                hasMetadata = true
            )
        )
        assertEquals(1, MediaBridgeRepository.selectPreferredIndex(spotifyBeatsIdleGeneric))
    }

    @Test
    fun resolveAlbumArtUrlConvertsSpotifyImageUris() {
        assertEquals(
            "https://i.scdn.co/image/ab67616d0000b2731234567890abcdef",
            MediaBridgeRepository.resolveAlbumArtUrl("spotify:image:ab67616d0000b2731234567890abcdef")
        )
        assertEquals(
            "https://i.scdn.co/image/direct",
            MediaBridgeRepository.resolveAlbumArtUrl("https://i.scdn.co/image/direct")
        )
        assertEquals(
            "content://com.spotify.music/art/1",
            MediaBridgeRepository.resolveAlbumArtUrl("content://com.spotify.music/art/1")
        )
        assertNull(MediaBridgeRepository.resolveAlbumArtUrl("spotify:image:"))
        assertNull(MediaBridgeRepository.resolveAlbumArtUrl("   "))
        assertNull(MediaBridgeRepository.resolveAlbumArtUrl(null))
    }
}
