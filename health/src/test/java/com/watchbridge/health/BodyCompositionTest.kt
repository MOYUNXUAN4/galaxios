package com.watchbridge.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyCompositionTest {

    @Test
    fun bmiComputesExpectedRoundedValue() {
        assertEquals(22.9f, BodyComposition.bmi(175f, 70f)!!, 0.05f)
        assertEquals(RangeZone.NORMAL, BodyComposition.BMI_RANGE.zone(22.9f))
        assertEquals(RangeZone.LOW, BodyComposition.BMI_RANGE.zone(17.5f))
        assertEquals(RangeZone.HIGH, BodyComposition.BMI_RANGE.zone(26.2f))
    }

    @Test
    fun barPositionPlacesBoundariesAtOneThirdAndTwoThirds() {
        val r = BodyComposition.fatRange(male = true)
        assertEquals(1f / 3f, r.barPosition(r.low), 0.01f)
        assertEquals(2f / 3f, r.barPosition(r.high), 0.01f)
        assertTrue(r.barPosition(6f) < 1f / 3f)
        assertTrue(r.barPosition(28f) > 2f / 3f)
    }

    @Test
    fun analyzesCompleteBiaReadingAndClassifiesBodyTypes() {
        val balanced = BodyComposition.analyze(
            mapOf(
                "fat" to 16.5f,
                "fatMass" to 11.6f,
                "muscle" to 30.1f,
                "musclePct" to 43.0f,
                "water" to 42.0f,
                "lean" to 58.4f,
                "leanPct" to 83.4f,
                "bmr" to 1680,
                "impedance" to 510.2f,
                "phaseAngle" to 6.4f,
                "weight" to 70.0f,
                "height" to 175.0f,
                "male" to 1,
                "age" to 25
            )
        )
        assertNotNull(balanced)
        assertEquals(BodyType.I_SHAPE, balanced!!.bodyType)
        assertEquals(RangeZone.NORMAL, balanced.fatZone)
        assertEquals(RangeZone.NORMAL, balanced.muscleZone)
        assertEquals(60.0f, balanced.waterPct!!, 0.1f)
        assertEquals(RangeZone.NORMAL, balanced.waterZone)

        val athletic = BodyComposition.analyze(
            mapOf("fat" to 12.0f, "muscle" to 35.0f, "musclePct" to 48.0f, "weight" to 73.0f, "height" to 178.0f, "male" to 1)
        )!!
        assertEquals(BodyType.D_SHAPE, athletic.bodyType)

        val higherFat = BodyComposition.analyze(
            mapOf("fat" to 27.5f, "muscle" to 24.0f, "musclePct" to 32.0f, "weight" to 75.0f, "height" to 172.0f, "male" to 1)
        )!!
        assertEquals(BodyType.C_SHAPE, higherFat.bodyType)
    }

    @Test
    fun femaleReferenceBandsDifferFromMale() {
        val female = BodyComposition.analyze(
            mapOf("fat" to 24.0f, "muscle" to 19.0f, "weight" to 58.0f, "height" to 164.0f, "male" to 0)
        )!!
        assertEquals(RangeZone.NORMAL, female.fatZone)
        assertEquals(RangeZone.NORMAL, female.muscleZone)
        assertEquals(BodyType.I_SHAPE, female.bodyType)
    }
}
