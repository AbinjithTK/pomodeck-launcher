package com.ajstudio.pomodecklauncher.widget.connector

import com.ajstudio.pomodecklauncher.widget.CallDef
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class JsonMapTest {
    private fun call(vararg map: String, list: String? = null) = CallDef("c", "x", "http", "GET", "/p", map = map.toList(), list = list)
    private val doc = JSONObject("""{"current":{"temp":21.456,"ok":true,"name":"Kochi"},"a/b":{"~x":7},"items":[{"title":"Milk","n":2,"done":false},{"title":"Eggs","n":"3","done":true},{"title":"Tea"}]}""")

    @Test fun `pointers walk objects and lists and unescape slash and tilde`() {
        assertEquals(21.456, JsonMap.pointer(doc, "/current/temp"))
        assertEquals("Eggs", JsonMap.pointer(doc, "/items/1/title"))
        assertEquals(7, JsonMap.pointer(doc, "/a~1b/~0x"))
        assertNull(JsonMap.pointer(doc, "/items/9/title")); assertNull(JsonMap.pointer(doc, "/current/missing")); assertNull(JsonMap.pointer(doc, "/items/x"))
        assertNull(JsonMap.pointer(doc, "current"))
        assertNotNull(JsonMap.pointer(doc, ""))
    }

    @Test fun `entries parse with a target and a type`() {
        val e = JsonMap.parseEntry("/current/temp>var.temp:num")!!
        assertEquals("/current/temp", e.ptr); assertEquals(null, e.table); assertEquals("temp", e.target)
        val r = JsonMap.parseEntry("/title>tasks.title:text")!!
        assertEquals("tasks", r.table); assertEquals("title", r.target)
        for (bad in listOf("", "/a", "/a>x", "/a>var.t:float", "a>var.t:num", "/a>var.:num", "/a>var.T:num", "/a>t.c.d:num")) assertNull(bad, JsonMap.parseEntry(bad))
    }

    @Test fun `without a list the targets are vars, read from absolute pointers`() {
        val m = JsonMap.apply(doc, call("/current/temp>var.t:num", "/current/ok>var.ok:bool", "/current/name>var.n:text"), emptyMap())!!
        assertEquals(mapOf("t" to "21.456", "ok" to "true", "n" to "Kochi"), m.vars)
    }

    @Test fun `a missing or wrong typed value is an unexpected answer and changes nothing`() {
        assertNull(JsonMap.apply(doc, call("/current/gone>var.t:num"), emptyMap()))
        assertNull(JsonMap.apply(doc, call("/current/name>var.t:num"), emptyMap()))
        assertNull(JsonMap.apply(doc, call("/current>var.t:text"), emptyMap()))
        assertNull(JsonMap.apply(doc, call("/current/temp>var.t:bool"), emptyMap()))
    }

    @Test fun `numbers given as text are accepted for number columns`() {
        assertEquals("3", JsonMap.apply(doc, call("/items/1/n>var.n:int"), emptyMap())!!.vars["n"])
    }

    @Test fun `a list maps each item relative to the list pointer and is cut to the table max`() {
        val m = JsonMap.apply(doc, call("/title>tasks.title:text", "/n>tasks.n:int", "/done>tasks.done:bool", list = "/items"), mapOf("tasks" to 2))!!
        assertEquals(2, m.rows.getValue("tasks").size)
        assertEquals(mapOf("title" to "Milk", "n" to "2", "done" to "false"), m.rows.getValue("tasks")[0])
        assertEquals("3", m.rows.getValue("tasks")[1]["n"])
        val all = JsonMap.apply(doc, call("/title>tasks.title:text", "/n>tasks.n:int", list = "/items"), mapOf("tasks" to 50))!!
        assertEquals(mapOf("title" to "Tea", "n" to "0"), all.rows.getValue("tasks")[2]) // a field an item lacks is the zero of its type
    }

    @Test fun `a list pointer that is not a list is unexpected, a root list works`() {
        assertNull(JsonMap.apply(doc, call("/title>tasks.title:text", list = "/current"), mapOf("tasks" to 5)))
        assertNull(JsonMap.apply(doc, call("/title>tasks.title:text", list = "/nope"), mapOf("tasks" to 5)))
        val arr = JSONArray("""[{"title":"A"},{"title":"B"}]""")
        assertEquals(2, JsonMap.apply(arr, call("/title>tasks.title:text", list = ""), mapOf("tasks" to 5))!!.rows.getValue("tasks").size)
    }

    @Test fun `text is cleaned and cut`() {
        val d = JSONObject().put("t", "a\u0007b\u202Ec" + "x".repeat(300))
        val v = JsonMap.apply(d, call("/t>var.t:text"), emptyMap())!!.vars.getValue("t")
        assertEquals(200, v.length)
        assertEquals(false, v.any { it.isISOControl() || it == '\u202E' })
    }
}
