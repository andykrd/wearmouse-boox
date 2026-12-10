package com.andykrd.booxturner.media

import com.andykrd.booxturner.shared.MediaSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyParsersTest {

    @Test
    fun parsePlaybackState_playingTrackMultipleArtistsChromecast() {
        val json = """
            {
              "is_playing": true,
              "currently_playing_type": "track",
              "device": {
                "id": "cast-123",
                "name": "Living Room Nest",
                "type": "CastAudio",
                "is_active": true,
                "volume_percent": 65
              },
              "item": {
                "name": "Get Lucky",
                "artists": [
                  { "name": "Daft Punk" },
                  { "name": "Pharrell Williams" },
                  { "name": "Nile Rodgers" }
                ]
              }
            }
        """.trimIndent()

        val state = SpotifyParsers.parsePlaybackStateJson(json)

        assertTrue(state.isAvailable)
        assertTrue(state.isPlaying)
        assertEquals(MediaSource.SPOTIFY_DIRECT, state.source)
        assertEquals("Get Lucky", state.title)
        assertEquals("Daft Punk, Pharrell Williams, Nile Rodgers", state.artist)
        assertEquals("Living Room Nest", state.activeDeviceName)
        assertEquals(65, state.volumePercent)
        assertNull(state.statusHint)
    }

    @Test
    fun parsePlaybackState_pausedStateWithNullVolume() {
        val json = """
            {
              "is_playing": false,
              "currently_playing_type": "track",
              "device": {
                "id": "phone-1",
                "name": "Galaxy S26 Ultra",
                "type": "Smartphone",
                "is_active": true,
                "volume_percent": null
              },
              "item": {
                "name": "Midnight City",
                "artists": [
                  { "name": "M83" }
                ]
              }
            }
        """.trimIndent()

        val state = SpotifyParsers.parsePlaybackStateJson(json)

        assertTrue(state.isAvailable)
        assertFalse(state.isPlaying)
        assertEquals("Midnight City", state.title)
        assertEquals("M83", state.artist)
        assertEquals("Galaxy S26 Ultra", state.activeDeviceName)
        assertEquals(-1, state.volumePercent)
        assertNull(state.statusHint)
    }

    @Test
    fun parsePlaybackState_nullItemPodcastEpisode() {
        val json = """
            {
              "is_playing": true,
              "currently_playing_type": "episode",
              "device": {
                "id": "spk-1",
                "name": "Bedroom Speaker",
                "type": "Speaker",
                "is_active": true,
                "volume_percent": 40
              },
              "item": null
            }
        """.trimIndent()

        val state = SpotifyParsers.parsePlaybackStateJson(json)

        assertTrue(state.isAvailable)
        assertTrue(state.isPlaying)
        assertEquals("", state.title)
        assertEquals("", state.artist)
        assertEquals("Bedroom Speaker", state.activeDeviceName)
        assertEquals(40, state.volumePercent)
        assertEquals("Podcast episode", state.statusHint)
    }

    @Test
    fun parsePlaybackState_episodeWithShowMetadata() {
        val json = """
            {
              "is_playing": true,
              "currently_playing_type": "episode",
              "device": {
                "name": "Kitchen Speaker",
                "type": "Speaker",
                "volume_percent": 50
              },
              "item": {
                "name": "Episode 42: Deep Dive",
                "show": {
                  "name": "Tech Talk Weekly"
                }
              }
            }
        """.trimIndent()

        val state = SpotifyParsers.parsePlaybackStateJson(json)

        assertTrue(state.isAvailable)
        assertTrue(state.isPlaying)
        assertEquals("Episode 42: Deep Dive", state.title)
        assertEquals("Tech Talk Weekly", state.artist)
        assertEquals("Kitchen Speaker", state.activeDeviceName)
        assertNull(state.statusHint)
    }

    @Test
    fun parsePlaybackState_malformedJsonHandledSafely() {
        val state = SpotifyParsers.parsePlaybackStateJson("{not-valid-json")

        assertFalse(state.isAvailable)
        assertFalse(state.isPlaying)
        assertEquals(MediaSource.SPOTIFY_DIRECT, state.source)
        assertEquals("", state.title)
        assertNotNull(state.statusHint)
    }

    @Test
    fun parseDevices_sortsActiveFirstThenSpeakersAndCastThenOthers() {
        val json = """
            {
              "devices": [
                {
                  "id": "pc-1",
                  "name": "Workstation PC",
                  "type": "Computer",
                  "is_active": false,
                  "volume_percent": 80
                },
                {
                  "id": "phone-1",
                  "name": "Galaxy S26 Ultra",
                  "type": "Smartphone",
                  "is_active": false,
                  "volume_percent": 55
                },
                {
                  "id": "cast-2",
                  "name": "Bedroom Chromecast",
                  "type": "CastAudio",
                  "is_active": false,
                  "volume_percent": 30
                },
                {
                  "id": "spk-1",
                  "name": "Living Room Speaker",
                  "type": "Speaker",
                  "is_active": true,
                  "volume_percent": 70
                }
              ]
            }
        """.trimIndent()

        val devices = SpotifyParsers.parseDevicesJson(json)

        assertEquals(4, devices.size)
        assertEquals("spk-1", devices[0].id)
        assertTrue(devices[0].isActive)
        assertEquals("cast-2", devices[1].id)
        assertEquals("phone-1", devices[2].id)
        assertEquals("pc-1", devices[3].id)
    }

    @Test
    fun parseDevices_activePhoneStillSortsBeforeInactiveSpeaker() {
        val json = """
            {
              "devices": [
                {
                  "id": "spk-1",
                  "name": "Office Speaker",
                  "type": "Speaker",
                  "is_active": false,
                  "volume_percent": null
                },
                {
                  "id": "pc-1",
                  "name": "Laptop",
                  "type": "Computer",
                  "is_active": false,
                  "volume_percent": 100
                },
                {
                  "id": "phone-1",
                  "name": "Galaxy S26 Ultra",
                  "type": "Smartphone",
                  "is_active": true,
                  "volume_percent": 60
                }
              ]
            }
        """.trimIndent()

        val devices = SpotifyParsers.parseDevicesJson(json)

        assertEquals(listOf("phone-1", "spk-1", "pc-1"), devices.map { it.id })
        assertNull(devices[1].volumePercent)
    }

    @Test
    fun parseDevices_malformedJsonReturnsEmptyList() {
        assertTrue(SpotifyParsers.parseDevicesJson("broken").isEmpty())
        assertTrue(SpotifyParsers.parseDevicesJson("").isEmpty())
    }

    @Test
    fun parseTokenResponse_withRotatedRefreshToken() {
        val nowMs = 1_700_000_000_000L
        val json = """
            {
              "access_token": "new-access-token",
              "token_type": "Bearer",
              "expires_in": 3600,
              "refresh_token": "rotated-refresh-token"
            }
        """.trimIndent()

        val result = SpotifyParsers.parseTokenResponseJson(json, nowMs)

        assertNotNull(result)
        assertEquals("new-access-token", result!!.accessToken)
        assertEquals("rotated-refresh-token", result.refreshToken)
        assertEquals(nowMs + 3_600_000L, result.expiresAtMs)
    }

    @Test
    fun parseTokenResponse_withoutRefreshToken() {
        val nowMs = 1_700_000_000_000L
        val json = """
            {
              "access_token": "access-only-token",
              "token_type": "Bearer",
              "expires_in": 1800
            }
        """.trimIndent()

        val result = SpotifyParsers.parseTokenResponseJson(json, nowMs)

        assertNotNull(result)
        assertEquals("access-only-token", result!!.accessToken)
        assertNull(result.refreshToken)
        assertEquals(nowMs + 1_800_000L, result.expiresAtMs)
    }

    @Test
    fun parseTokenResponse_missingAccessTokenOrMalformedReturnsNull() {
        assertNull(SpotifyParsers.parseTokenResponseJson("""{"expires_in":3600}""", 1000L))
        assertNull(SpotifyParsers.parseTokenResponseJson("{bad", 1000L))
        assertNull(SpotifyParsers.parseTokenResponseJson("", 1000L))
    }
}
