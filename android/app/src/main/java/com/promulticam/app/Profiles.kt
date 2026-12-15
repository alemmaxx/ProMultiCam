package com.promulticam.app

import android.content.Context
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/* Each account on this phone has its own videos, photos, drafts, logos, templates and settings.
   Everything stays on the phone: when another account logs in, the old account's things are put aside
   in a private folder and the new account's things come back (empty for a new account). */
object Profiles {
    @Volatile var changed = false   // the app should start again so every screen shows the new account
    private val DEVICE = setOf("lang", "apkDl", "apkDlCode", "devName")   // settings of the phone itself, shared by all
    private val FILES = listOf("photos", "drafts", "edit", "iso", "templates", "lists", "tplrec.json") +
        listOf("logo.png", "logo_orig.png") + (1..6).flatMap { listOf("logo_s$it.png", "logo_orig_s$it.png") }

    private fun ownerSp(c: Context) = c.getSharedPreferences("pmc_owner", Context.MODE_PRIVATE)
    private fun key(uid: String?) = uid?.takeIf { it.isNotEmpty() } ?: "_guest"
    private fun stash(c: Context, k: String) = File(File(c.filesDir, "users"), k)
    private fun movies(c: Context) = c.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: c.filesDir
    private fun vStash(c: Context, k: String) = File(File(movies(c), "users"), k)

    /* first start after this update: what is on the phone belongs to whoever is logged in now */
    fun check(c: Context, uid: String?) {
        val o = ownerSp(c); if (!o.contains("k")) { o.edit().putString("k", key(uid)).commit(); return }
        if (o.getString("k", "") != key(uid)) switchTo(c, uid)
    }

    @Synchronized fun switchTo(c: Context, uid: String?) {
        val o = ownerSp(c); val from = o.getString("k", null) ?: key(null); val to = key(uid)
        if (from == to) { o.edit().putString("k", to).commit(); return }
        try {
            put(c, from); take(c, to)
            o.edit().putString("k", to).commit(); changed = true
        } catch (e: Exception) { }
    }

    /* put the current account's things aside */
    private fun put(c: Context, k: String) {
        val d = stash(c, k).apply { deleteRecursively(); mkdirs() }
        for (n in FILES) { val f = File(c.filesDir, n); if (f.exists()) f.renameTo(File(d, n)) }
        File(d, "pmc.json").writeText(dump(c, "pmc", true).toString())
        File(d, "pmc_sync.json").writeText(dump(c, "pmc_sync", false).toString())
        val v = vStash(c, k).apply { deleteRecursively(); parentFile?.mkdirs() }
        File(movies(c), "ProMultiCam").let { if (it.exists()) it.renameTo(v) }
    }
    /* bring back an account's things (nothing for a new account) */
    private fun take(c: Context, k: String) {
        val d = stash(c, k)
        for (n in FILES) { val f = File(c.filesDir, n); if (f.exists()) f.deleteRecursively(); val s = File(d, n); if (s.exists()) s.renameTo(f) }
        load(c, "pmc", File(d, "pmc.json"), true); load(c, "pmc_sync", File(d, "pmc_sync.json"), false)
        val dst = File(movies(c), "ProMultiCam"); if (dst.exists()) dst.deleteRecursively()
        vStash(c, k).let { if (it.exists()) it.renameTo(dst) }
        d.deleteRecursively()
    }

    private fun dump(c: Context, name: String, skipDevice: Boolean): JSONObject {
        val o = JSONObject()
        for ((k, v) in c.getSharedPreferences(name, Context.MODE_PRIVATE).all) { if (skipDevice && k in DEVICE) continue
            o.put(k, JSONObject().put("t", when (v) { is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; is Set<*> -> "s"; else -> "S" })
                .put("v", if (v is Set<*>) JSONArray(v.toList()) else v)) }
        return o
    }
    private fun load(c: Context, name: String, f: File, keepDevice: Boolean) {
        val sp = c.getSharedPreferences(name, Context.MODE_PRIVATE); val e = sp.edit()
        for (k in sp.all.keys) if (!(keepDevice && k in DEVICE)) e.remove(k)
        if (f.exists()) try { val o = JSONObject(f.readText())
            for (k in o.keys()) { if (keepDevice && k in DEVICE) continue; val x = o.getJSONObject(k)
                when (x.optString("t")) { "b" -> e.putBoolean(k, x.getBoolean("v")); "i" -> e.putInt(k, x.getInt("v")); "l" -> e.putLong(k, x.getLong("v"))
                    "f" -> e.putFloat(k, x.getDouble("v").toFloat()); "s" -> { val a = x.getJSONArray("v"); e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet()) }
                    else -> e.putString(k, x.optString("v")) } } } catch (ex: Exception) {}
        e.commit()
    }
}
