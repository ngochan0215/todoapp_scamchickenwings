package com.scamchickenwings.todoapp.core.util

import org.junit.Assert.assertEquals
import org.junit.Test

class TextNormalizerTest {
    @Test fun `removes Vietnamese diacritics and lowercases`() {
        assertEquals("hoc tieng anh", TextNormalizer.normalize("Học tiếng Anh"))
        assertEquals("nguyen thi thuy", TextNormalizer.normalize("NGUYỄN THỊ THỦY"))
    }

    @Test fun `turns đ into d`() {
        assertEquals("di cho, dong tien dien", TextNormalizer.normalize("Đi chợ, đóng tiền điện"))
    }

    @Test fun `trims and keeps plain text as it is`() {
        assertEquals("buy milk 2", TextNormalizer.normalize("  buy milk 2 "))
        assertEquals("", TextNormalizer.normalize("   "))
    }

    @Test fun `text in composed and decomposed form gives the same result`() {
        val composed = "Học"
        val decomposed = java.text.Normalizer.normalize(composed, java.text.Normalizer.Form.NFD)
        assertEquals(TextNormalizer.normalize(composed), TextNormalizer.normalize(decomposed))
    }
}
