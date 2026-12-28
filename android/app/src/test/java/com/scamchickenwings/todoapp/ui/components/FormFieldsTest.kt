package com.scamchickenwings.todoapp.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FormFieldsTest {
    @Test fun `the limit cuts the text but never half an emoji`() {
        assertEquals("abc", "abcd".takeWhole(3))
        assertEquals("ab", "ab".takeWhole(3))
        assertEquals("ab", "ab😀".takeWhole(3))
        assertEquals("a😀", "a😀b".takeWhole(3))
    }
}
