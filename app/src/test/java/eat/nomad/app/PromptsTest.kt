package eat.nomad.app

import eat.nomad.app.ai.Prompts
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptsTest {

    @Test
    fun `decode prompt contains ocr text and language hint`() {
        val prompt = Prompts.decodeMenu("串カツ 180円", "ja")
        assertTrue(prompt.contains("串カツ"))
        assertTrue(prompt.contains("ja"))
    }

    @Test
    fun `order prompt lists every selected dish with quantity`() {
        val prompt = Prompts.composeOrder(
            "- 串カツ (Kushi-katsu) x2 — ¥180",
            "Japanese"
        )
        assertTrue(prompt.contains("x2"))
        assertTrue(prompt.contains("Japanese"))
    }

    @Test
    fun `decode prompt asks for multi-price variants`() {
        val prompt = Prompts.decodeMenu("炒飯 卵 ¥700 / チキン ¥850", "ja")
        assertTrue(prompt.contains("variants"))
        assertTrue(prompt.contains("localLabel"))
    }
}
