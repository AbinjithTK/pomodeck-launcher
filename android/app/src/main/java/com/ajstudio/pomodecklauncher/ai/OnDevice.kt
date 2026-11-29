package com.ajstudio.pomodecklauncher.ai

import com.ajstudio.pomodecklauncher.domain.Warm
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.type.FirebaseAIOnDeviceInvalidRequestException
import com.google.firebase.ai.type.FirebaseAIOnDeviceNotAvailableException
import com.google.firebase.ai.type.FirebaseAIOnDeviceUnknownException
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException

@OptIn(PublicPreviewAPI::class)
/** What the on-device model can do right now. Pure, so the mapping is unit tested. */
enum class OnDevice {
    Ready, Downloading, Busy, Unsupported, Error;

    /** True when the caller should offer the cloud (with consent): the phone cannot answer this at all. */
    val needsCloudOffer: Boolean get() = this == Unsupported || this == Error

    /** The warm line to show, or null when there is nothing to say (Ready) or today's generic line applies. */
    val line: String? get() = when (this) {
        Downloading -> Warm.MODEL_GETTING_READY
        Busy -> Warm.ON_DEVICE_BUSY
        else -> null
    }

    companion object {
        /** From the SDK's own status (OnDeviceExtension.checkStatus). Compared as values, not text. */
        fun fromStatus(s: OnDeviceModelStatus): OnDevice = when (s) {
            OnDeviceModelStatus.AVAILABLE -> Ready
            OnDeviceModelStatus.DOWNLOADING, OnDeviceModelStatus.DOWNLOADABLE -> Downloading
            else -> Unsupported
        }

        /** From the exception a generateContent call threw, looking through up to five causes. */
        fun fromError(e: Throwable): OnDevice {
            var t: Throwable? = e
            repeat(5) {
                val x = t ?: return Error
                when (x) {
                    is QuotaExceededException, is RequestTimeoutException -> return Busy
                    is FirebaseAIOnDeviceNotAvailableException -> return Unsupported
                    is FirebaseAIOnDeviceInvalidRequestException, is FirebaseAIOnDeviceUnknownException -> return Error
                }
                t = x.cause
            }
            return Error
        }
    }
}

/** Where a response came from, compared as the SDK enum. Anything that is not on-device is cloud. */
@OptIn(PublicPreviewAPI::class)
fun sourceOf(s: InferenceSource): Source = if (s == InferenceSource.ON_DEVICE) Source.ON_DEVICE else Source.CLOUD
