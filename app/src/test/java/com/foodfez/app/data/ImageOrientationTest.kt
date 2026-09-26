package com.foodfez.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageOrientationTest {

    @Test
    fun alwaysPortraitNeedsRotateWhenLandscape() {
        assertTrue(ImageOrientation.needsOrient(200, 100, ImageRotationMode.ALWAYS_PORTRAIT))
        assertFalse(ImageOrientation.needsOrient(100, 200, ImageRotationMode.ALWAYS_PORTRAIT))
        assertFalse(ImageOrientation.needsOrient(100, 100, ImageRotationMode.ALWAYS_PORTRAIT))
    }

    @Test
    fun alwaysLandscapeNeedsRotateWhenPortrait() {
        assertTrue(ImageOrientation.needsOrient(100, 200, ImageRotationMode.ALWAYS_LANDSCAPE))
        assertFalse(ImageOrientation.needsOrient(200, 100, ImageRotationMode.ALWAYS_LANDSCAPE))
    }

    @Test
    fun noneNeverNeedsOrient() {
        assertFalse(ImageOrientation.needsOrient(200, 100, ImageRotationMode.NONE))
        assertFalse(ImageOrientation.needsOrient(100, 200, ImageRotationMode.NONE))
    }

    @Test
    fun defaultModeIsAlwaysPortrait() {
        assertEquals(ImageRotationMode.ALWAYS_PORTRAIT, ImageRotationMode.fromId(null))
        assertEquals(ImageRotationMode.ALWAYS_PORTRAIT, ImageRotationMode.fromId("bogus"))
        assertEquals(ImageRotationMode.NONE, ImageRotationMode.fromId("none"))
    }
}
