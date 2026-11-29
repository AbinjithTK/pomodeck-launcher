package com.ajstudio.pomodecklauncher.ai

import com.ajstudio.pomodecklauncher.domain.Warm
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.type.FirebaseAIOnDeviceNotAvailableException
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(PublicPreviewAPI::class)
class OnDeviceStateTest {
    /** The SDK's wrapper takes an interop exception that is not on the compile classpath, so build it by name. */
    private fun quota(): Throwable =
        QuotaExceededException::class.java.getConstructor(String::class.java, Throwable::class.java).newInstance("quota", null) as Throwable

    private fun notAvailable(): Throwable {
        val inner = Class.forName("com.google.firebase.ai.ondevice.interop.FirebaseAIOnDeviceNotAvailableException")
            .getConstructor(String::class.java, Throwable::class.java).newInstance("no model", null)
        return FirebaseAIOnDeviceNotAvailableException::class.java.constructors.first().newInstance(inner) as Throwable
    }

    @Test fun `sdk status maps to a state`() {
        assertEquals(OnDevice.Ready, OnDevice.fromStatus(OnDeviceModelStatus.AVAILABLE))
        assertEquals(OnDevice.Downloading, OnDevice.fromStatus(OnDeviceModelStatus.DOWNLOADING))
        assertEquals(OnDevice.Downloading, OnDevice.fromStatus(OnDeviceModelStatus.DOWNLOADABLE))
        assertEquals(OnDevice.Unsupported, OnDevice.fromStatus(OnDeviceModelStatus.UNAVAILABLE))
    }

    @Test fun `sdk exceptions map to a state`() {
        assertEquals(OnDevice.Busy, OnDevice.fromError(quota()))
        assertEquals(OnDevice.Unsupported, OnDevice.fromError(notAvailable()))
        assertEquals(OnDevice.Error, OnDevice.fromError(IllegalStateException("x")))
    }

    @Test fun `a wrapped sdk exception is still found`() {
        assertEquals(OnDevice.Busy, OnDevice.fromError(RuntimeException("outer", quota())))
    }

    @Test fun `only unsupported and error offer the cloud, and lines are warm and plain`() {
        assertTrue(OnDevice.Unsupported.needsCloudOffer)
        assertTrue(OnDevice.Error.needsCloudOffer)
        assertFalse(OnDevice.Downloading.needsCloudOffer)
        assertFalse(OnDevice.Busy.needsCloudOffer)
        assertEquals("Getting the on-device model ready. Try again in a few minutes.", OnDevice.Downloading.line)
        assertEquals("On-device is busy, try again in a moment.", OnDevice.Busy.line)
        assertNull(OnDevice.Unsupported.line)
        for (l in listOf(Warm.MODEL_GETTING_READY, Warm.ON_DEVICE_BUSY, Warm.CLOUD_PAUSED)) {
            assertFalse(l, l.contains('\u2014') || l.contains("->") || l.contains('\u2192'))
        }
    }

    @Test fun `source is read from the sdk enum`() {
        assertEquals(Source.ON_DEVICE, sourceOf(InferenceSource.ON_DEVICE))
        assertEquals(Source.CLOUD, sourceOf(InferenceSource.IN_CLOUD))
    }

    @Test fun `routing sanitises remote values`() {
        val r = Routing.of("  ", 99999, "ASK, chat ,bogus", "model-x")
        assertEquals("model-x", r.cloudModel)
        assertEquals(Routing.DEFAULT_TOKEN_CAP, r.tokenCap)
        assertEquals(setOf(Job.ASK, Job.CHAT), r.cloudJobs)
        assertEquals(emptySet<Job>(), Routing.of("m", 2500, "none", "d").cloudJobs)
        assertEquals(Job.values().toSet(), Routing.of("m", 2500, "", "d").cloudJobs)
        assertEquals("gem", Routing.of("gem", 1000, "ask", "d").cloudModel)
        assertEquals(1000, Routing.of("gem", 1000, "ask", "d").tokenCap)
    }

    @Test fun `the token cap decides what fits on the phone`() {
        val r = Routing.of("m", 2500, "ask", "d")
        assertTrue(r.fitsOnDevice("x".repeat(10_000)))
        assertFalse(r.fitsOnDevice("x".repeat(10_100)))
        assertTrue(r.allows(Job.ASK))
        assertFalse(r.allows(Job.TASK))
    }
}
