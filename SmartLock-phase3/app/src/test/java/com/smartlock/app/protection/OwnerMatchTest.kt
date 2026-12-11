package com.smartlock.app.protection

import com.smartlock.app.recognition.FaceTemplate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnerMatchTest {

    private val template = FaceTemplate(
        "sface_2021dec",
        listOf(
            floatArrayOf(1f, 0f, 0f),
            floatArrayOf(0.9f, 0.1f, 0f),
            floatArrayOf(0.95f, 0f, 0.05f),
        ),
    )

    @Test
    fun theOwnerMatchesAboveTheThreshold() {
        assertTrue(isOwnerMatch(floatArrayOf(1f, 0.05f, 0f), template, threshold = 0.6f))
    }

    @Test
    fun anotherPersonDoesNotMatch() {
        assertFalse(isOwnerMatch(floatArrayOf(0f, 1f, 0f), template, threshold = 0.6f))
    }

    @Test
    fun aFrameWithoutAUsableFaceDoesNotMatch() {
        assertFalse(isOwnerMatch(null, template, threshold = 0.6f))
    }

    @Test
    fun anEmbeddingOfTheWrongSizeDoesNotMatchAndDoesNotCrash() {
        assertFalse(isOwnerMatch(floatArrayOf(1f, 0f), template, threshold = 0.6f))
    }

    @Test
    fun anAllZeroEmbeddingDoesNotMatchAndDoesNotCrash() {
        assertFalse(isOwnerMatch(floatArrayOf(0f, 0f, 0f), template, threshold = 0.6f))
    }

    @Test
    fun theThresholdDecidesTheBorderline() {
        val borderline = floatArrayOf(0.7f, 0.7f, 0f) // about 45 degrees away from the template
        assertTrue(isOwnerMatch(borderline, template, threshold = 0.5f))
        assertFalse(isOwnerMatch(borderline, template, threshold = 0.9f))
    }
}
