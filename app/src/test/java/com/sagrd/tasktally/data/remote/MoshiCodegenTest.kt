package com.sagrd.tasktally.data.remote

import com.squareup.moshi.Moshi
import com.sagrd.tasktally.data.remote.DTOs.auth.LoginRequest
import com.sagrd.tasktally.data.remote.DTOs.auth.LoginResponse
import com.sagrd.tasktally.data.remote.DTOs.gema.zone.ZoneInfoGemaResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoshiCodegenTest {

    private val moshi: Moshi = Moshi.Builder().build()

    @Test
    fun `Moshi sin reflexion serializa y deserializa LoginRequest con adaptador generado`() {
        val adapter = moshi.adapter(LoginRequest::class.java)
        val json = adapter.toJson(LoginRequest(userName = "carlos", password = "secret"))
        val parsed = adapter.fromJson(json)

        assertNotNull(parsed)
        assertEquals("carlos", parsed?.userName)
        assertEquals("secret", parsed?.password)
    }

    @Test
    fun `Moshi sin reflexion deserializa LoginResponse y UserInfo`() {
        val adapter = moshi.adapter(LoginResponse::class.java)
        val raw = """
            {
              "success": true,
              "message": "OK",
              "token": "jwt-token",
              "refreshToken": "refresh-token",
              "user": {
                "userId": 10,
                "userName": "mentor1",
                "email": "m@test.com",
                "role": "mentor",
                "mentorId": 4,
                "zoneId": 2
              }
            }
        """.trimIndent()

        val parsed = adapter.fromJson(raw)

        assertNotNull(parsed)
        assertTrue(parsed?.success == true)
        assertEquals("mentor1", parsed?.user?.userName)
        assertEquals(4, parsed?.user?.mentorId)
    }

    @Test
    fun `Moshi sin reflexion deserializa ZoneInfoGemaResponse`() {
        val adapter = moshi.adapter(ZoneInfoGemaResponse::class.java)
        val raw = """{"zoneId": 3, "zoneName": "Casa", "joinCode": "ABC123", "totalGemas": 2}"""

        val parsed = adapter.fromJson(raw)

        assertNotNull(parsed)
        assertEquals(3, parsed?.zoneId)
        assertEquals("Casa", parsed?.zoneName)
    }
}
