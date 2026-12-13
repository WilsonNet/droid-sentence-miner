package io.github.wilsonnet.droidsentenceminer.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSetupTest {
    @Test
    fun `fresh install starts at dictionary step with four total steps`() {
        val progress =
            HomeSetupProgress(
                dictionaryCount = 0,
                isOcrModelInstalled = false,
                isAnkiReady = false,
                hasOverlay = false,
            )
        assertEquals(0, HomeSetupLogic.completedCount(progress))
        assertEquals(4, HomeSetupLogic.totalCount(progress))
        assertFalse(HomeSetupLogic.isComplete(progress))
        assertEquals(HomeSetupStep.DICTIONARY, HomeSetupLogic.nextStep(progress))
    }

    @Test
    fun `next step advances through ocr model, anki, and overlay in order`() {
        val afterDict =
            HomeSetupProgress(
                dictionaryCount = 1,
                isOcrModelInstalled = false,
                isAnkiReady = false,
                hasOverlay = false,
            )
        assertEquals(1, HomeSetupLogic.completedCount(afterDict))
        assertEquals(HomeSetupStep.OCR_MODEL, HomeSetupLogic.nextStep(afterDict))

        val afterModel = afterDict.copy(isOcrModelInstalled = true)
        assertEquals(2, HomeSetupLogic.completedCount(afterModel))
        assertEquals(HomeSetupStep.ANKI, HomeSetupLogic.nextStep(afterModel))

        val afterAnki = afterModel.copy(isAnkiReady = true)
        assertEquals(3, HomeSetupLogic.completedCount(afterAnki))
        assertEquals(HomeSetupStep.OVERLAY, HomeSetupLogic.nextStep(afterAnki))

        val complete = afterAnki.copy(hasOverlay = true)
        assertEquals(4, HomeSetupLogic.completedCount(complete))
        assertTrue(HomeSetupLogic.isComplete(complete))
        assertNull(HomeSetupLogic.nextStep(complete))
    }

    @Test
    fun `language without dedicated ocr model omits the ocr model step`() {
        val progress =
            HomeSetupProgress(
                dictionaryCount = 1,
                isOcrModelInstalled = true,
                isAnkiReady = true,
                hasOverlay = false,
                hasOcrModelOption = false,
            )
        assertEquals(listOf(HomeSetupStep.DICTIONARY, HomeSetupStep.ANKI, HomeSetupStep.OVERLAY), HomeSetupLogic.steps(progress))
        assertEquals(2, HomeSetupLogic.completedCount(progress))
        assertEquals(3, HomeSetupLogic.totalCount(progress))
        assertEquals(HomeSetupStep.OVERLAY, HomeSetupLogic.nextStep(progress))
    }
}
