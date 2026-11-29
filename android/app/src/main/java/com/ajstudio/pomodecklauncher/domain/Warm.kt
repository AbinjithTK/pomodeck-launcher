package com.ajstudio.pomodecklauncher.domain

/** Lines Pomo says when the model is out of reach. Warm and short: no library text, no web addresses, no product names. */
object Warm {
    const val CANT_REACH = "I can't reach my helper right now. Try again in a bit."
    const val NOT_SET_UP = "My helper isn't switched on in this copy yet."
    const val MODEL_GETTING_READY = "Getting the on-device model ready. Try again in a few minutes."
    const val ON_DEVICE_BUSY = "On-device is busy, try again in a moment."
    const val CLOUD_PAUSED = "My cloud helper is paused for this. I can still use what is on your phone."
    const val ASK_CLOUD = "I'd need my cloud helper for this. Send just this question?"
    const val KEPT_LOCAL = "Okay. That question stayed on your phone."
    fun retryLater(goal: String) = "I can't reach my helper right now. I'll try $goal again later."
}

/** Typed text only leaves the phone when the person taps Send, each time. */
object AskConsent {
    enum class Choice { SEND, KEEP }
    enum class Decision { ANSWER_ON_DEVICE, OFFER_CLOUD, SEND_CLOUD, STAY }

    /** [choice] is null until the person has answered the offer. */
    fun decide(onDeviceAvailable: Boolean, choice: Choice?): Decision = when {
        onDeviceAvailable -> Decision.ANSWER_ON_DEVICE
        choice == null -> Decision.OFFER_CLOUD
        choice == Choice.SEND -> Decision.SEND_CLOUD
        else -> Decision.STAY
    }
}
