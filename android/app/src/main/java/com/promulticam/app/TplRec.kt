package com.promulticam.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/* Recording with a template: which template, and the parts recorded so far (kept until the video is made) */
object TplRec {
    private fun f(c: Context) = File(c.filesDir, "tplrec.json")
    fun start(c: Context, id: String, name: String, j: JSONObject) { f(c).writeText(JSONObject().put("id", id).put("name", name).put("j", j).put("files", JSONArray()).toString()) }
    fun load(c: Context): JSONObject? = try { f(c).takeIf { it.exists() }?.readText()?.let { JSONObject(it) } } catch (e: Exception) { null }
    fun parts(o: JSONObject) = o.optJSONObject("j")?.optJSONArray("slots")?.length() ?: 0
    fun files(o: JSONObject): List<String> { val a = o.optJSONArray("files") ?: return emptyList(); return (0 until a.length()).map { a.getString(it) }.filter { File(it).exists() } }
    fun add(c: Context, path: String) { val o = load(c) ?: return; val a = JSONArray(files(o)); a.put(path); o.put("files", a); f(c).writeText(o.toString()) }
    fun undo(c: Context) { val o = load(c) ?: return; val l = files(o); if (l.isEmpty()) return; o.put("files", JSONArray(l.dropLast(1))); f(c).writeText(o.toString()) }
    fun clear(c: Context) { f(c).delete() }
    /* the words that go with part k (a text whose start falls inside that part) */
    fun partText(o: JSONObject, k: Int): String {
        val j = o.optJSONObject("j") ?: return ""; val a = j.optJSONArray("slots") ?: return ""
        var s0 = 0.0; for (i in 0 until k) s0 += a.optJSONObject(i)?.optDouble("dur", 2.0) ?: 2.0
        val s1 = s0 + (a.optJSONObject(k)?.optDouble("dur", 2.0) ?: 2.0)
        val ls = j.optJSONArray("layers") ?: return ""
        for (i in 0 until ls.length()) { val l = ls.optJSONObject(i) ?: continue; if (l.optString("kind") != "text") continue
            val s = l.optLong("s") / 1e6; val e = l.optLong("e") / 1e6
            if (s >= s0 - 0.35 && s < s1 && e - s < (s1 - s0) * 2.5) return l.optString("text") }
        return ""
    }
    fun partSecs(o: JSONObject, k: Int) = o.optJSONObject("j")?.optJSONArray("slots")?.optJSONObject(k)?.optDouble("dur", 2.0) ?: 2.0
}
