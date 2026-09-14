package com.foodfez.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ThumbnailImageStoreTest {

    @Test
    fun leavesSmallImagesUnchanged() {
        assertEquals(200 to 150, ThumbnailImageStore.targetSize(200, 150, 512))
    }

    @Test
    fun scalesLandscapeToMaxEdge() {
        assertEquals(512 to 288, ThumbnailImageStore.targetSize(1920, 1080, 512))
    }

    @Test
    fun scalesPortraitToMaxEdge() {
        assertEquals(288 to 512, ThumbnailImageStore.targetSize(1080, 1920, 512))
    }
}
