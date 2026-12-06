package com.smartwatch.app.notify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
    fun whatsappCallMapsToPhoneTypeNotDropped() {
        val m = NotifyMapper.map(
            pkg = "com.whatsapp",
            title = "Alice",
            text = "Incoming video call",
            category = "call",
        )
        org.junit.Assert.assertNotNull("VoIP must still reach the watch as type 0", m)
        assertEquals(0, m!!.type) // NOTIFY_PHONE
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

    @Test
    fun longBodyTruncatesWithEllipsis() {
        val long = "word ".repeat(80).trim() // 399 chars
        val out = NotifyMapper.fitBody(long)
        org.junit.Assert.assertTrue("len=${out.length}", out.length <= NotifyMapper.WATCH_BODY_MAX + 1)
        org.junit.Assert.assertTrue(out.endsWith("…"))
        org.junit.Assert.assertTrue(out.startsWith("word word"))
    }

    @Test
    fun multilineKeepsFirstLineReadable() {
        val out = NotifyMapper.fitBody("hello there\nsecond line that is very long " + "x".repeat(200))
        org.junit.Assert.assertFalse(out.contains('\n'))
        org.junit.Assert.assertTrue(out.startsWith("hello there"))
    }

    @Test
    fun shortBodyUntouched() {
        org.junit.Assert.assertEquals("hey", NotifyMapper.fitBody("hey"))
    }

    @Test
    fun titleFits17Bytes() {
        val t = NotifyMapper.fitTitle("ABCDEFGHIJKLMNOPQRSTUVWXYZ")
        org.junit.Assert.assertTrue(t.encodeToByteArray().size <= NotifyMapper.WATCH_TITLE_MAX + 3) // + ellipsis UTF-8
        org.junit.Assert.assertTrue(t.endsWith("…"))
    }

    private fun assertTrue(b: Boolean) {
        org.junit.Assert.assertTrue(b)
    }
}
