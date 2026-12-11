package com.smartlock.app.recognition

import com.smartlock.app.recognition.EnrollmentSession.Offer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class EnrollmentSessionTest {

    private val owner = floatArrayOf(1f, 0f, 0f, 0f)
    private val ownerSlightlyTurned = floatArrayOf(0.9f, 0.1f, 0f, 0f)
    private val someoneElse = floatArrayOf(0f, 1f, 0f, 0f)

    private fun session(required: Int = 3) =
        EnrollmentSession(requiredSamples = required, minIntervalMs = 800, minConsistency = 0.5f)

    @Test
    fun acceptsSpacedSimilarSamplesUntilComplete() {
        val session = session()
        assertEquals(Offer.ACCEPTED, session.offer(owner, 0))
        assertEquals(Offer.ACCEPTED, session.offer(ownerSlightlyTurned, 900))
        assertFalse(session.isComplete)
        assertEquals(Offer.ACCEPTED, session.offer(owner, 1_800))
        assertTrue(session.isComplete)
        assertEquals(3, session.count)
        assertEquals(Offer.ALREADY_COMPLETE, session.offer(owner, 5_000))
    }

    @Test
    fun framesThatComeTooSoonAreSkipped() {
        val session = session()
        assertEquals(Offer.ACCEPTED, session.offer(owner, 0))
        assertEquals(Offer.TOO_SOON, session.offer(ownerSlightlyTurned, 100))
        assertEquals(Offer.TOO_SOON, session.offer(ownerSlightlyTurned, 799))
        assertEquals(1, session.count)
        assertEquals(Offer.ACCEPTED, session.offer(ownerSlightlyTurned, 800))
    }

    @Test
    fun aDifferentPersonIsRejected() {
        val session = session()
        assertEquals(Offer.ACCEPTED, session.offer(owner, 0))
        assertEquals(Offer.INCONSISTENT, session.offer(someoneElse, 1_000))
        assertEquals(1, session.count)
    }

    @Test
    fun templateCanBeBuiltOnlyWhenComplete() {
        val session = session(required = 2)
        session.offer(owner, 0)
        assertThrows(IllegalStateException::class.java) { session.buildTemplate("sface_2021dec") }
        session.offer(ownerSlightlyTurned, 1_000)
        val template = session.buildTemplate("sface_2021dec")
        assertEquals(2, template.sampleCount)
        assertTrue(template.similarity(owner) > 0.95f)
        assertTrue(template.similarity(someoneElse) < 0.2f)
    }

    @Test
    fun invalidSampleCountIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { EnrollmentSession(requiredSamples = 0, minConsistency = 0.5f) }
    }
}
