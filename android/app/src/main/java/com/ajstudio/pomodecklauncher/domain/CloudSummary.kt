package com.ajstudio.pomodecklauncher.domain

/**
 * The short usage summary that goes with a cloud request, and only when the person turned the switch on.
 * The text is the usage digest and nothing else: no raw events, no minute-by-minute logs, no notes, no facts.
 * Only [CloudSummary.share] makes one, and it returns null while the switch is off, so a prompt builder that is
 * handed null can never carry usage.
 */
class CloudUsage internal constructor(val text: String, val labels: Set<String>)

object CloudSummary {
    /** Under the "live." prefix on purpose: Delete everything clears it, so the switch is off again afterwards. */
    const val KEY = "live.cloud"
    /** The one-time offer from Pomo was answered (Turn on or Not now). */
    const val OFFERED = "live.cloud.offered"

    const val HEADER = "Facts the person chose to share about today's phone use:\n"

    const val TITLE = "Let Pomo use the cloud with a short summary of my usage"
    const val OFF = "Off. Nothing about your usage goes to the cloud. Pomo writes from your usage only on this phone."
    const val ON = "On. On a phone with no on-device model, a short summary of your usage goes to the cloud with a line or an answer, so Pomo can be more personal. Turn it off any time."
    const val SEE = "See what is sent"
    const val SEE_NOTE = "This is the exact text added to a request while the switch is on. It holds no raw events, no app-by-minute logs, no notes and no facts you told Pomo."
    const val SEE_EMPTY = "Nothing to send yet. Pomo needs Usage access and some use of your phone first."
    const val CLOSE = "Close"

    const val PRIMER = "I can sound more like I know your day if I may send a short summary of your screen time to the cloud. Only when this phone has no on-device model. You can see the exact words and turn it off any time. Want that?"
    const val PRIMER_YES = "Turn on"
    const val PRIMER_NO = "Not now"

    const val CONSENT_EXTRA = " Your usage summary goes too, because that switch is on."

    fun isOn(meta: (String) -> String?) = meta(KEY) == "1"

    /** The summary for [d], or null when the switch is off or there is nothing to say. */
    fun share(on: Boolean, d: UsageDigest?): CloudUsage? =
        if (!on || d == null || d.isEmpty) null else CloudUsage(HEADER + d.text(), d.labels())

    /** What the Deck shows under "See what is sent": the same text [share] makes, whatever the switch says. */
    fun preview(d: UsageDigest?): String = share(true, d)?.text ?: SEE_EMPTY

    /** How many times Pomo has shown the offer. */
    const val SHOWN = "live.cloud.shown"
    const val MAX_OFFERS = 2
    const val TURNED_ON = "Okay. You can see the exact words or turn it off in Deck, then Privacy."

    /** Whether Pomo should offer the switch now: never answered, switch off, Usage access on, shown fewer than twice. */
    fun shouldOffer(meta: (String) -> String?, usageAccess: Boolean) =
        usageAccess && meta(OFFERED) == null && !isOn(meta) && (meta(SHOWN)?.toIntOrNull() ?: 0) < MAX_OFFERS
}
