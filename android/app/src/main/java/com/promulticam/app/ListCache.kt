package com.promulticam.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/* Lists that rarely change are kept on the phone to save database reads:
   admin templates and songs are fetched again only when the admin changes them (config/lists),
   shared templates every few hours. Call off the main thread. */
object ListCache {
    private var lv: JSONObject? = null; private var lvAt = 0L
    /* when the admin last changed templates / songs: one small read, at most every 10 minutes */
    private fun ver(key: String): Long {
        if (lv == null || System.currentTimeMillis() - lvAt > 600_000) {
            lv = try { Fs.get("config/lists")?.let { d -> JSONObject().put("tpl", d.t("tpl")).put("music", d.t("music")) } ?: JSONObject() } catch (e: Exception) { null }
            lvAt = System.currentTimeMillis()
        }
        return lv?.optLong(key, 0L) ?: -1L
    }
    /* the admin changed templates or songs: everyone fetches them again once */
    fun bump(key: String) { try { Fs.write("config/lists", emptyMap(), now = listOf(key)) } catch (e: Exception) {}; lv = null }
    fun drop(c: Context, key: String) { file(c, key).delete() }
    private fun file(c: Context, key: String) = File(File(c.filesDir, "lists").apply { mkdirs() }, "$key.json")

    fun get(c: Context, key: String, verKey: String?, ttlMs: Long, force: Boolean = false, fetch: () -> List<Fs.Doc>): List<Fs.Doc> {
        val f = file(c, key)
        val old = try { if (f.exists()) JSONObject(f.readText()) else null } catch (e: Exception) { null }
        val v = if (verKey != null) ver(verKey) else 0L
        if (!force && old != null && System.currentTimeMillis() - old.optLong("at") < ttlMs && (verKey == null || v == -1L || old.optLong("v") == v)) return read(old)
        return try { val l = fetch(); f.writeText(JSONObject().put("at", System.currentTimeMillis()).put("v", v).put("docs", write(l)).toString()); l }
        catch (e: Exception) { if (old != null) read(old) else throw e }
    }
    private fun write(l: List<Fs.Doc>): JSONArray { val a = JSONArray()
        l.forEach { d -> val o = JSONObject(); d.f.forEach { (k, x) -> when (x) {
            is Long -> o.put(k, JSONObject().put("ts", x)); is String, is Boolean -> o.put(k, x); is Number -> o.put(k, x.toDouble()); else -> {} } }
            a.put(JSONObject().put("id", d.id).put("f", o)) }
        return a }
    private fun read(o: JSONObject): List<Fs.Doc> { val a = o.optJSONArray("docs") ?: return emptyList()
        return (0 until a.length()).map { i -> val j = a.getJSONObject(i); val f = j.optJSONObject("f") ?: JSONObject(); val m = HashMap<String, Any?>()
            f.keys().forEach { k -> val x = f.get(k); m[k] = when (x) { is JSONObject -> x.optLong("ts"); is Int -> x.toDouble(); is Long -> x.toDouble(); else -> x } }
            Fs.Doc(j.getString("id"), m) } }
}
