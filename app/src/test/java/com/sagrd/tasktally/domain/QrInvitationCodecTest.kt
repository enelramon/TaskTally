package com.sagrd.tasktally.domain

import com.sagrd.tasktally.domain.models.QrInvitationPayload
import com.sagrd.tasktally.domain.qr.QrInvitationCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrInvitationCodecTest {
    private val payload = QrInvitationPayload("zona1", "gema1", "abcdefghijklmnopqrstuv")

    @Test
    fun `lo que se codifica se vuelve a leer`() {
        assertEquals(payload, QrInvitationCodec.parse(QrInvitationCodec.encode(payload)))
    }

    @Test
    fun `rechaza textos ajenos, otra version, rutas y tokens cortos`() {
        listOf(
            "https://example.com",
            "[1]",
            """{"v":2,"z":"z","g":"g","t":"abcdefghijklmnop"}""",
            """{"v":1,"z":"a/b","g":"g","t":"abcdefghijklmnop"}""",
            """{"v":1,"z":"z","g":"g","t":"corto"}""",
            """{"v":1,"z":"z","g":5,"t":"abcdefghijklmnop"}"""
        ).forEach { assertNull(it, QrInvitationCodec.parse(it)) }
    }
}
