package com.ajstudio.pomodecklauncher.widget

import org.json.JSONArray
import org.json.JSONObject

/**
 * Lane R for a change: closed phrases, instant, no model, nothing leaves the phone. Anything unclear, or a word that matches
 * more than one thing, gives null so the request goes on to the cloud lane. It never guesses.
 */
object WidgetChange {
    sealed class Plan {
        class Patch(val json: String) : Plan()
        /** Go back to the version before this one. */
        data object Back : Plan()
        /** A plain answer with no change, such as "already as big as it gets". */
        class Say(val text: String) : Plan()
    }

    const val MAX_SIDE = 4
    const val BIGGEST = "It is already as big as it gets."
    const val SMALLEST = "It is already as small as it gets."

    private fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun size(w: Int, h: Int) = Plan.Patch(JSONObject().put("v", 1).put("ops", JSONArray().put(JSONObject().put("op", "set_size").put("w", w).put("h", h))).toString())
    private fun op(o: JSONObject) = Plan.Patch(JSONObject().put("v", 1).put("ops", JSONArray().put(o)).toString())

    fun parse(text: String, spec: WidgetSpec): Plan? {
        val t = norm(text)
        if (t.isEmpty() || t.length > 80) return null
        val w = spec.w; val h = spec.h
        when {
            t in setOf("undo", "undo that", "go back", "go back one", "put it back", "previous version") -> return Plan.Back
            Regex("^(make it |make this )?(bigger|larger)$").matches(t) || t == "bigger please" -> {
                if (w >= MAX_SIDE && h >= MAX_SIDE) return Plan.Say(BIGGEST)
                return if (w <= h && w < MAX_SIDE || h >= MAX_SIDE) size(w + 1, h) else size(w, h + 1)
            }
            Regex("^(make it |make this )?smaller$").matches(t) -> {
                if (w <= 1 && h <= 1) return Plan.Say(SMALLEST)
                return if (w >= h && w > 1 || h <= 1) size(w - 1, h) else size(w, h - 1)
            }
            Regex("^(make it |make this )?wider$").matches(t) -> return if (w >= MAX_SIDE) Plan.Say(BIGGEST) else size(w + 1, h)
            Regex("^(make it |make this )?taller$").matches(t) -> return if (h >= MAX_SIDE) Plan.Say(BIGGEST) else size(w, h + 1)
            Regex("^(make it |make this )?narrower$").matches(t) -> return if (w <= 1) Plan.Say(SMALLEST) else size(w - 1, h)
            Regex("^(make it |make this )?shorter$").matches(t) -> return if (h <= 1) Plan.Say(SMALLEST) else size(w, h - 1)
        }
        Regex("^(make it |make this |size )?([1-4]) ?(by|x) ?([1-4])$").find(t)?.let { m ->
            return size(m.groupValues[2].toInt(), m.groupValues[4].toInt())
        }
        Regex("^(call it|rename it to|rename it|rename to|rename this to|call this)\\s+(.+)$", RegexOption.IGNORE_CASE).find(text.trim())?.let { m ->
            // The name keeps the person's own letters and case, cut to 24.
            val raw = m.groupValues[2].trim().trim('.', '!', '"').filter { !it.isISOControl() }.take(24)
            if (raw.isBlank()) return null
            return op(JSONObject().put("op", "rename").put("name", raw))
        }
        Regex("^(change|set|make) (the )?([a-z]+) (to|at) (-?[0-9]{1,9})$").find(t)?.let { m ->
            val word = m.groupValues[3]
            val hits = spec.vars.filter { word in it.id && it.type.numeric }
            if (hits.size != 1) return null
            return op(JSONObject().put("op", "set_var_init").put("id", hits[0].id).put("init", m.groupValues[5]))
        }
        Regex("^set (the )?([a-z]+) ([0-9]{1,9})$").find(t)?.let { m ->
            val hits = spec.vars.filter { m.groupValues[2] in it.id && it.type.numeric }
            if (hits.size != 1) return null
            return op(JSONObject().put("op", "set_var_init").put("id", hits[0].id).put("init", m.groupValues[3]))
        }
        Regex("^(remove|delete|get rid of|hide) (the )?(.{2,30})$").find(t)?.let { m ->
            val what = m.groupValues[3]
            val hits = spec.components.filter { c ->
                c.id != spec.uiRoot && c.component !in setOf("Row", "Column", "Card", "Divider", "Spacer") &&
                    (norm(c.label.orEmpty()) == what || norm(c.text.orEmpty()).let { it == what } || c.component.lowercase() == what)
            }
            if (hits.size != 1) return null
            return op(JSONObject().put("op", "remove_component").put("id", hits[0].id))
        }
        return null
    }

    /** Lane C: ask the model for a patch, apply it to a copy, try one repair. The model is a function, so this runs without Firebase. */
    sealed class Out {
        class Ok(val applied: WidgetPatch.Applied) : Out()
        /** The model said this cannot be done with a change (empty list of ops). */
        data object Cannot : Out()
        class Failed(val why: BuildFail) : Out()
        data object Invalid : Out()
    }

    suspend fun run(request: String, specJson: String, model: suspend (String) -> ModelReply, repairs: Int = 1): Out {
        var prompt = WidgetPrompts.change(request, specJson)
        var lastSig: Set<String>? = null
        for (n in 0..repairs) {
            val reply = model(prompt)
            if (reply.fail != null) return Out.Failed(reply.fail)
            val found = ReplyJson.find(reply.text)
            if (found is ReplyJson.Found.Cut) return Out.Failed(BuildFail.TOO_LONG)
            val text = (found as? ReplyJson.Found.Json)?.text
            if (text != null && parseJsonObject(text)?.optJSONArray("ops")?.length() == 0) return Out.Cannot
            val errors = when (val r = if (text == null) null else WidgetPatch.apply(specJson, text)) {
                is WidgetPatch.Result.Ok -> return Out.Ok(r.applied)
                is WidgetPatch.Result.Refused -> r.errors
                null -> listOf(SpecError("E_PATCH", "$", "not a JSON object"))
            }
            val sig = errors.map { it.code + " " + it.path }.toSet()
            if (n == repairs || sig == lastSig) return Out.Invalid
            lastSig = sig
            prompt = WidgetPrompts.changeRepair(request, specJson, text ?: reply.text, errors)
        }
        return Out.Invalid
    }

    /** Words that make a message in a thread with a live widget look like a change request, so the cloud lane may be offered. */
    private val VERBS = Regex("\\b(add|remove|change|show|make|set|rename|hide|put|include|display|swap|replace|total|weekly|daily|bigger|smaller|move|use)\\b")
    fun looksLikeChange(text: String) = text.length <= 200 && VERBS.containsMatchIn(norm(text))
}
