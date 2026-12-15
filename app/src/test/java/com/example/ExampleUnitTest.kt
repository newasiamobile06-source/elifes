package com.example

import com.example.data.model.NotificationType
import com.example.data.model.PostMediaType
import com.example.data.model.PostVisibility
import com.example.data.model.UserProfile
import com.example.util.MediaUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `hashtag extraction deduplicates and caps at 10`() {
        val text = "Loving #Compose #Android #compose #Firebase #Kotlin #UI #Social #Design #App #1 #2 #3"
        val tags = MediaUtils.extractHashtags(text)
        assertEquals(10, tags.size)
        assertEquals("compose", tags.first())
        assertTrue(tags.contains("android"))
        assertTrue(tags.contains("firebase"))
    }

    @Test
    fun `safe media url blocks javascript and arbitrary schemes`() {
        assertTrue(MediaUtils.isSafeMediaUrl("https://example.com/clip.mp4"))
        assertTrue(MediaUtils.isSafeMediaUrl("data:image/jpeg;base64,/9j/4AAQ"))
        assertTrue(MediaUtils.isSafeMediaUrl("content://media/external/images/media/1"))
        assertFalse(MediaUtils.isSafeMediaUrl("javascript:alert(1)"))
        assertFalse(MediaUtils.isSafeMediaUrl("file:///etc/passwd"))
        assertFalse(MediaUtils.isSafeMediaUrl(""))
    }

    @Test
    fun `enum deserialization falls back safely on unknown values`() {
        assertEquals(PostMediaType.TEXT, PostMediaType.fromRaw("unknown_type"))
        assertEquals(PostMediaType.REEL, PostMediaType.fromRaw("reel"))
        assertEquals(PostVisibility.PUBLIC, PostVisibility.fromRaw("invalid"))
        assertEquals(NotificationType.SYSTEM, NotificationType.fromRaw("future_type"))
    }

    @Test
    fun `user profile status flags evaluate cleanly`() {
        val active = UserProfile(userId = "u1", accountStatus = "active")
        val suspended = UserProfile(userId = "u2", accountStatus = "suspended")
        val banned = UserProfile(userId = "u3", accountStatus = "banned")
        assertTrue(active.isActive)
        assertFalse(active.isSuspendedOrBanned)
        assertTrue(suspended.isSuspendedOrBanned)
        assertTrue(banned.isSuspendedOrBanned)
    }
}
