package br.com.lumivox.app.feature.describe

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DescribeTest {

    private fun failure(code: Int, body: String) =
        (parseDescribeResponse(code, body) as DescribeResult.Failure).message

    @Test
    fun `pedido leva a foto e nao pede para guardar`() {
        val json = JSONObject(describeRequest("Zm90bw=="))

        assertFalse(json.getBoolean("store"))
        val image = json.getJSONArray("input").getJSONObject(0)
        assertEquals("image", image.getString("type"))
        assertEquals("image/jpeg", image.getString("mime_type"))
        assertEquals("Zm90bw==", image.getString("data"))
    }

    @Test
    fun `le a descricao e ignora o raciocinio`() {
        val body = """{"status":"completed","steps":[
            {"type":"thought","content":[{"type":"text","text":"pensando"}]},
            {"type":"model_output","content":[{"type":"text","text":"Um **gato** "},{"type":"text","text":"no sofá."}]}
        ]}"""
        assertEquals(DescribeResult.Success("Um gato no sofá."), parseDescribeResponse(200, body))
    }

    @Test
    fun `avisa quando a descricao foi cortada ou nao veio`() {
        val cut = """{"status":"incomplete","steps":[{"type":"model_output","content":[{"type":"text","text":"Uma rua"}]}]}"""
        val result = parseDescribeResponse(200, cut) as DescribeResult.Success
        assertTrue(result.text, "cortada" in result.text)

        listOf("", "{}", "<html>", """{"status":"failed","steps":[]}""").forEach {
            assertTrue(it, "não conseguiu descrever" in failure(200, it))
        }
    }

    @Test
    fun `explica cada erro`() {
        // Resposta real do Google para uma chave inválida, que vem dentro de uma lista.
        val invalid = """[{"error":{"code":400,"message":"API key not valid.","status":"INVALID_ARGUMENT","details":[{"reason":"API_KEY_INVALID"}]}}]"""
        assertTrue("não aceitou a chave" in failure(400, invalid))
        assertTrue("não aceitou a chave" in failure(401, ""))
        assertTrue("amanhã" in failure(429, """{"error":{"code":"quota_exceeded"}}"""))
        assertTrue("Espere um minuto" in failure(429, ""))
        assertTrue("recusou" in failure(400, """{"error":{"code":"safety"}}"""))
        assertTrue("ocupado" in failure(503, ""))
        assertTrue("400" in failure(400, "{}"))
    }

    @Test
    fun `limpa a chave colada e recusa o que nao e chave`() {
        assertEquals("AIza1234567890abcdefghij", cleanApiKey(" AIza1234567890\nabcdefghij "))
        listOf("", "curta", "ação".repeat(10)).forEach { assertNull(it, cleanApiKey(it)) }
    }

    @Test
    fun `reduz a foto sem ampliar nem deformar`() {
        assertEquals(800 to 600, fitInside(800, 600))
        assertEquals(1_536 to 1_152, fitInside(4_000, 3_000))
        assertEquals(1 to 1_536, fitInside(1, 9_000))
    }

    @Test
    fun `entende comandos de voz`() {
        assertEquals(DescribeCommand.TAKE_PHOTO, parseDescribeCommand("Tirar foto."))
        assertEquals(DescribeCommand.CHOOSE_PHOTO, parseDescribeCommand("galeria"))
        assertEquals(DescribeCommand.DESCRIBE, parseDescribeCommand("de novo"))
        assertEquals(DescribeCommand.CLOSE, parseDescribeCommand("voltar"))
        assertNull(parseDescribeCommand("bom dia"))
    }
}
