package com.smartwatch.app.notify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NotifyMapperTest {

    @Test
    fun whatsappStickerPlaceholderBecomesReadable() {
        assertEquals("sent a sticker", NotifyMapper.sanitizeWhatsApp("Sticker"))
        assertEquals("sent a sticker", NotifyMapper.sanitizeWhatsApp("send a sticker"))
        assertEquals("sent a sticker", NotifyMapper.sanitizeWhatsApp(""))
        assertEquals("sent a photo", NotifyMapper.sanitizeWhatsApp("📷"))
        assertEquals("sent a voice message", NotifyMapper.sanitizeWhatsApp("Voice message"))
    }

    @Test
    fun whatsappNormalTextPassesThrough() {
        assertEquals("hey bro", NotifyMapper.sanitizeWhatsApp("hey bro"))
    }

    @Test
    fun whatsappCallRoutesToCallBridgeNotNotify() {
        val m = NotifyMapper.map(
            pkg = "com.whatsapp",
            title = "Alice",
            text = "Incoming video call",
            category = "call",
        )
        assertNull("VoIP calls must go to CallBridge (0x43)", m)
        assertTrue(NotifyMapper.isVoipCall("com.whatsapp", "Alice", "Incoming video call", "call"))
    }

    @Test
    fun whatsappTextMessageMapsToType7() {
        val m = NotifyMapper.map("com.whatsapp", "Alice", "hello", null)
        assertNotNull(m)
        assertEquals(7, m!!.type)
        assertEquals("Alice", m.user)
        assertEquals("hello", m.text)
    }

    @Test
    fun stickerNotificationMapsWithReadableBody() {
        val m = NotifyMapper.map("com.whatsapp", "Bob", "Sticker", null)
        assertNotNull(m)
        assertEquals("sent a sticker", m!!.text)
        assertEquals(7, m.type)
    }

    private fun assertTrue(b: Boolean) {
        org.junit.Assert.assertTrue(b)
    }
}
