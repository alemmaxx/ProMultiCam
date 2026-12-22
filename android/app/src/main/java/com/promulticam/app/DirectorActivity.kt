package com.promulticam.app

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.promulticam.app.Ui.t
import org.json.JSONObject
import org.webrtc.AudioTrack
import org.webrtc.MediaStreamTrack
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* Director: gathers every camera (this phone + camera phones, web or native), one tap picks the angle,
   and the program (style, layout, switch effect, brand) is made on the GPU and recorded by the hardware encoder. */
class DirectorActivity : AppCompatActivity(), PeerSignal.Listener, PeerLink.Cb {
    private class Src(val id: String, var name: String, val local: Boolean) {
        var track: VideoTrack? = null; var loc = ""
        @Volatile var voice = 0f   // how loud this camera's microphone is now (Auto by voice)
        /* colour match: what is grey/white in this camera's picture (its colour cast), how bright it is, and the gains that match it */
        @Volatile var neu: FloatArray? = null; @Volatile var lum = 0f; @Volatile var n = 0; var cg = floatArrayOf(1f, 1f, 1f); var statOn = false; private var at = 0L
        val stat = org.webrtc.VideoSink { f -> val now = android.os.SystemClock.uptimeMillis(); if (now - at < 1500) return@VideoSink; at = now
            try { val b = f.buffer.cropAndScale(0, 0, f.buffer.width, f.buffer.height, 32, 32); val i = b.toI420(); b.release()
                if (i != null) { try { Colour.measure(i)?.let { m -> neu = m.first; n = m.second; lum = m.third }
                    // movement: how much the picture changed since the last look (smart auto switching)
                    val yy = ByteArray(i.width * i.height); for (r0 in 0 until i.height) for (c0 in 0 until i.width) yy[r0 * i.width + c0] = i.dataY.get(r0 * i.strideY + c0)
                    prevY?.let { p -> if (p.size == yy.size) { var d = 0L; var sx = 0f; var sy = 0f; var sw = 0f
                        for (k in yy.indices) { val dd = kotlin.math.abs((yy[k].toInt() and 255) - (p[k].toInt() and 255)); d += dd
                            if (dd > 14) { sx += (k % i.width + 0.5f) / i.width * dd; sy += (k / i.width + 0.5f) / i.height * dd; sw += dd } }
                        motion = motion * 0.5f + (d.toFloat() / yy.size) * 0.5f
                        // where it moves, turned upright like the picture on screen (for auto framing)
                        if (sw > 400f) { val bx = sx / sw; val by = sy / sw; val (ux, uy) = when (f.rotation) { 90 -> (1 - by) to bx; 180 -> (1 - bx) to (1 - by); 270 -> by to (1 - bx); else -> bx to by }; mx = ux; my = uy; mAt = now } } }
                    prevY = yy } finally { i.release() } } } catch (e: Throwable) {} }
        @Volatile var motion = 0f; private var prevY: ByteArray? = null
        @Volatile var mx = 0.5f; @Volatile var my = 0.5f; @Volatile var mAt = 0L
        var tile: FrameLayout? = null
        var tileView: SurfaceViewRenderer? = null
        var data: PeerLink? = null
        var media: PeerLink? = null
        var zoom = 1f
    }
    private val main = Handler(Looper.getMainLooper())
    private val sp by lazy { getSharedPreferences("pmc", MODE_PRIVATE) }
    private lateinit var brand: Brand
    private lateinit var prog: Program
    private lateinit var tiles: LinearLayout
    private lateinit var timeTx: TextView
    private lateinit var fpsTx: TextView
    private lateinit var recBtn: Button
    private lateinit var pauseBtn: Button; private var phBtnV: Button? = null
    private lateinit var qBtn: Button
    private lateinit var lookBtn: Button
    private lateinit var layBtn: Button
    private lateinit var trBtn: Button
    private lateinit var zoomBar: SeekBar
    private var resumeFile: File? = null
    private var logoView: android.widget.ImageView? = null
    private val srcs = ArrayList<Src>()
    private val links = HashMap<String, PeerLink>()
    private var mainSrc: Src? = null
    private var secSrc: Src? = null
    private var sig: PeerSignal? = null
    private var code = ""
    private var cam: Rtc.Cam? = null
    private var enc: Encoder? = null
    private var recUri: Uri? = null
    private var recFile: File? = null
    private var recPfd: ParcelFileDescriptor? = null
    private var recStart = 0L
    private var pausedMs = 0L
    private var pauseAt = 0L
    private var lastUri: Uri? = null
    private var stopped = false
    private var ending = false
    private var look = Looks.byId(null)

    private val perms = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r[Manifest.permission.CAMERA] == true) startAll() else { toast(t("Camera permission is needed", "Perlu izin kamera")); finish() }
    }
    private val pickLogo = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) try {
            val bmp = contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it) } ?: throw Exception("logo")
            brand.useLogo(bmp); refreshOverlay(); logoView?.setImageBitmap(brand.logo)
        } catch (e: Exception) { toast(t("Could not load the logo", "Gagal muat logo")) }
    }

    private val land get() = sp.getString("fmt", "p") == "l"
    private val hdNow get() = resumeHd ?: brand.hd   // continuing a video: its own size
    private val W get() = if (land) (if (hdNow) 1920 else 1280) else (if (hdNow) 1080 else 720)
    private val H get() = if (land) (if (hdNow) 1080 else 720) else (if (hdNow) 1920 else 1280)
    private var layout: String get() = sp.getString("layout", "full") ?: "full"; set(v) { sp.edit().putString("layout", v).apply() }
    private var trans: String get() = sp.getString("trans", "auto") ?: "auto";   // new users start on Auto; what they pick is kept
    set(v) { sp.edit().putString("trans", v).apply() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Ui.init(this); Auth.init(this); Rtc.init(this); Iso.clean(this)
        brand = Brand(this); brand.refresh()
        autoLook = sp.getString("look", "auto") == "auto" && Auth.isPro
        look = Looks.byId(if (autoLook) "supermassive" else sp.getString("look", "supermassive"))
        main.postDelayed(autoTick, 2500); main.postDelayed(wmTick, 4000)
        blMode = sp.getString("bl", "auto") ?: "auto"; if (blMode == "on") main.postDelayed({ blSet(true) }, 1500)
        resumeFile = intent.getStringExtra("resume")?.let { File(it) }
        main.postDelayed({ loadStill(); lockResumeFmt() }, 800)
        prog = Program(W, H); prog.zebra = sp.getBoolean("zebra", false); prog.peak = sp.getBoolean("peak", false); prog.setLook(look.f); prog.layout = layout; prog.trans = trans
        setContentView(buildUi())
        val need = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (need.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }) startAll() else perms.launch(need)
        turn = Turn(this) { n -> onTurn(n) }
        navMode = if (resumeFile != null) "vid" else intent.getStringExtra("mode") ?: "vid"
        onBackPressedDispatcher.addCallback(this, navBack)
        onBackPressedDispatcher.addCallback(this, fullBack)
        applyNav()
        if (intent.getBooleanExtra("tplRec", false)) main.postDelayed({ guideOn() }, 400)
    }
    /* ---------- record with a template: one part at a time, then the editor makes the video ---------- */
    private var guideV: LinearLayout? = null; private var guiding = false
    private fun guideOn() {
        val o = TplRec.load(this) ?: return; if (TplRec.parts(o) == 0) return
        if (resumeFile != null) { resumeFile = null; paintModeFn?.invoke() }
        guiding = true; paintGuide()
    }
    private fun guideOff() { guiding = false; guideV?.visibility = View.GONE }
    private fun paintGuide() {
        val st = stageV as FrameLayout; val px = { n: Int -> Ui.px(this, n) }
        val o = TplRec.load(this); if (!guiding || o == null) { guideOff(); return }
        val n = TplRec.parts(o); val k = TplRec.files(o).size
        if (k >= n) { guideOff(); return }
        val g = guideV ?: LinearLayout(this).also { v -> v.orientation = LinearLayout.VERTICAL; v.background = Ui.round(0xCC141210.toInt(), Ui.dp(this, 16f), 0x55E6C27A, px(1))
            v.setPadding(px(14), px(10), px(14), px(12)); guideV = v
            st.addView(v, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply { leftMargin = px(16); rightMargin = px(16); topMargin = px(116) }) }
        g.removeAllViews(); g.visibility = View.VISIBLE; g.bringToFront()
        val hd = LinearLayout(this); hd.gravity = Gravity.CENTER_VERTICAL
        hd.addView(Ui.label(this, o.optString("name").uppercase() + "  ·  " + (k + 1) + " / " + n, 12f, 0xFFE6C27A.toInt(), true).apply { letterSpacing = 0.08f }, LinearLayout.LayoutParams(0, -2, 1f))
        if (k > 0) hd.addView(Ui.label(this, "↶ " + t("Redo", "Ulang"), 12f, Color.WHITE, true).apply { setPadding(px(8), px(4), px(8), px(4)); setOnClickListener {
            if (enc != null) return@setOnClickListener; TplRec.undo(this@DirectorActivity); paintGuide() } })
        hd.addView(Ui.label(this, "✕", 15f, Color.WHITE, true).apply { setPadding(px(10), px(4), px(4), px(4)); setOnClickListener {
            if (enc != null) return@setOnClickListener; guideOff(); toast(t("Kept as a draft — Template to continue", "Disimpan sebagai draf — tekan Template untuk sambung")) } })
        g.addView(hd)
        val pt = TplRec.partText(o, k).ifEmpty { t("Part", "Bahagian") + " ${k + 1}" }
        g.addView(Ui.label(this, pt, 17f, Color.WHITE, true), Ui.lp(this, 4))
        g.addView(Ui.label(this, t("Record about ", "Rakam lebih kurang ") + String.format(Locale.US, "%.0f", maxOf(2.0, TplRec.partSecs(o, k) * 2)) + t(" s", " saat"), 12f, 0xFFB8AC9A.toInt()), Ui.lp(this, 2))
        val bar = LinearLayout(this)
        for (i in 0 until n) bar.addView(View(this).apply { background = Ui.round(when { i < k -> 0xFFE6C27A.toInt(); i == k -> 0xFF8A7448.toInt(); else -> 0x33FFFFFF }, Ui.dp(this@DirectorActivity, 2f)) },
            LinearLayout.LayoutParams(0, px(4), 1f).apply { if (i > 0) leftMargin = px(4) })
        g.addView(bar, Ui.lp(this, 8))
    }
    private fun guidePartDone(f: File) {
        TplRec.add(this, f.absolutePath); val o = TplRec.load(this) ?: return
        val n = TplRec.parts(o); val k = TplRec.files(o).size
        if (k < n) { paintGuide(); toast(t("Part $k done — next: part ${k + 1}", "Bahagian $k siap — seterusnya bahagian ${k + 1}")); return }
        guideOff(); toast(t("All parts done — making the video…", "Semua bahagian siap — membuat video…"))
        main.postDelayed({ startActivity(Intent(this, EditorActivity::class.java).putExtra("tplFill", true)) }, 600)
    }
    /* ---------- the new layout: "cam" = Camera tab (photos only, tabs at the bottom); "vid" = video recorder opened from Studio ---------- */
    private var navMode = "vid"; private var tabV: View? = null; private var setModeFn: ((Boolean) -> Unit)? = null
    private val navBack = object : androidx.activity.OnBackPressedCallback(true) { override fun handleOnBackPressed() {
        if (navMode == "cam") finishAffinity() else { if (enc != null) { toast(t("Stop recording first", "Tamatkan rakaman dahulu")); return }; Tabs.go(this@DirectorActivity, Tabs.STUDIO) } } }
    private fun applyNav() {
        if (!::rootV.isInitialized) return
        val cam = navMode == "cam"
        if (cam && enc == null) { shootPhoto = true; sp.edit().putBoolean("shootPhoto", true).apply(); paintModeFn?.invoke(); applyEis() }
        if (!cam && shootPhoto) { shootPhoto = false; sp.edit().putBoolean("shootPhoto", false).apply(); paintModeFn?.invoke(); applyEis() }
        val top = topV as LinearLayout
        top.getChildAt(0)?.visibility = if (cam) View.GONE else View.VISIBLE   // ✕ back to Studio
        (top.getChildAt(0) as? android.widget.ImageButton)?.setImageResource(R.drawable.ic_back)
        top.getChildAt(2)?.visibility = if (cam) View.GONE else View.VISIBLE   // saved videos
        top.getChildAt(3)?.visibility = if (cam) View.GONE else View.VISIBLE   // recording studio
        modesV?.visibility = if (cam) View.GONE else View.VISIBLE
        tilesV.visibility = if (cam) View.GONE else View.VISIBLE
        if (tabV == null) tabV = Tabs.bar(this, Tabs.CAM)
        prog.layout = if (cam) "full" else layout; if (!cam) pickSecond()   // Camera: one full picture; Video: the chosen layout
        arrangeNow(); if (::phThumb.isInitialized) refreshThumb(); locFollow()
    }
    /* ---------- turning the phone (like the web): the screen turns, and when not recording the video format follows so the logo and names sit right ---------- */
    private lateinit var turn: Turn
    /* "Continue" from Videos comes back to this same Director (no second Director behind it) */
    override fun onNewIntent(i: Intent) { super.onNewIntent(i)
        if (i.getBooleanExtra("tplRec", false)) main.postDelayed({ guideOn() }, 300) else if (i.getStringExtra("mode") != null || i.getStringExtra("resume") != null) guideOff()
        val nm = if (i.getStringExtra("resume") != null) "vid" else i.getStringExtra("mode")
        if (nm != null && nm != navMode) { if (enc != null) toast(t("Stop recording first", "Tamatkan rakaman dahulu")) else { navMode = nm; applyNav() } }
        i.getStringExtra("resume")?.let { if (enc == null) { resumeFile = File(it); paintModeFn?.invoke(); stillReady = false; main.postDelayed({ loadStill(); lockResumeFmt() }, 300); toast(t("Continue: the next recording joins this video", "Sambung: rakaman seterusnya masuk ke video ini")) } } }
    /* if the camera picture stops (phone was busy, app was in the back), start the camera again */
    private var camAlive = false; @Volatile private var camFixing = false
    private val camWatch = object : Runnable { override fun run() {
        if (!camAlive || stopped) return
        val c = cam; val now = android.os.SystemClock.elapsedRealtime()
        if (c != null && !camFixing && now - c.last > 3500) { camFixing = true
            Thread { c.restart(); main.postDelayed({ camFixing = false; if (!stopped) applyEis() }, 1200) }.start() }
        main.postDelayed(this, 2000) } }
    override fun onStart() { super.onStart(); camAlive = true; main.removeCallbacks(camWatch); main.postDelayed(camWatch, 1500) }
    override fun onStop() { super.onStop(); camAlive = false; main.removeCallbacks(camWatch) }
    override fun onResume() { super.onResume(); if (::turn.isInitialized) { turn.screen = sp.getBoolean("followTurn", false); turn.enable() }; if (::phThumb.isInitialized) refreshThumb() }   // photos may have been deleted elsewhere
    override fun onPause() { super.onPause(); if (::turn.isInitialized) turn.disable() }
    /* like the web: the screen turns and the picture stays upright, but the video format you chose (9:16 or 16:9) never changes by itself */
    /* like a phone camera: the screen stays upright, the icons turn, and held sideways the video is horizontal 16:9 and upright */
    private fun phoneTurn() {
        if (!::turn.isInitialized || turn.screen) { Rtc.extraRot = 0; if (::prog.isInitialized && prog.pvRot != 0) { prog.pvRot = 0; main.post { fitSv() } }; return }
        val n = turn.cur; val c = cam
        // the picture always stays upright, also while recording (the video size stays as it started)
        Rtc.extraRot = if (n == 0 || c == null) 0 else if (c.front) (360 - n) % 360 else n
        if (enc == null && resumeFmt == null) {
            val side = n == 90 || n == 270; val want = side
            if (want != land) { sp.edit().putString("fmt", if (want) "l" else "p").apply(); prog.resize(W, H); sendFmt() }
        }
        val deg = if (n == 90) -90f else if (n == 270) 90f else if (n == 180) 180f else 0f
        val pr = ((deg.toInt() % 360) + 360) % 360; if (prog.pvRot != pr) { prog.pvRot = pr; main.post { fitSv() } }
        val icons = ArrayList<View>(); (topV as? LinearLayout)?.let { tp -> for (k in 0 until tp.childCount) if (k != 1) icons.add(tp.getChildAt(k)) }
        flipV?.let { icons.add(it) }; if (::phThumb.isInitialized) icons.add(phThumb); if (::shutter.isInitialized) icons.add(shutter)
        icons.forEach { it.animate().rotation(deg).setDuration(250).start() }
    }
    private fun onTurn(n: Int) {
        if (!turn.screen) { phoneTurn(); return }
        val side = n == 90 || n == 270
        // same rule in both screen modes: upright = 9:16, sideways = 16:9 (not while recording)
        if (side != land && enc == null && resumeFmt == null) { sp.edit().putString("fmt", if (side) "l" else "p").apply(); prog.resize(W, H); sendFmt(); main.post { arrangeNow(); fitSv() } }
    }
    override fun onConfigurationChanged(c: android.content.res.Configuration) { super.onConfigurationChanged(c); if (full) { placeFull(); return }; arrange(c.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) }
    private lateinit var rootV: LinearLayout; private lateinit var topV: View; private lateinit var stageV: View; private lateinit var tilesV: View; private lateinit var rowV: View
    private var flipV: View? = null; private var chipsV: View? = null; private var modesV: LinearLayout? = null; private var barV: FrameLayout? = null
    /* sideways: Photo / Video stacked beside a smaller big button, so the bottom row stays thin */
    private fun rowCompact(on: Boolean) {
        val row = rowV as? LinearLayout ?: return; val m = modesV ?: return; val b = barV ?: return
        row.orientation = LinearLayout.VERTICAL; row.gravity = if (on) Gravity.TOP or Gravity.CENTER_HORIZONTAL else Gravity.NO_GRAVITY
        m.orientation = LinearLayout.HORIZONTAL; m.gravity = Gravity.CENTER
        for (k in 0 until m.childCount) (m.getChildAt(k) as? TextView)?.let { tv -> val p = Ui.px(this, if (on) 6 else 24); tv.setPadding(p, Ui.px(this, if (on) 4 else 6), p, Ui.px(this, if (on) 4 else 6)); tv.textSize = if (on) 14f else 15f; tv.gravity = Gravity.CENTER }
        b.layoutParams = if (on) LinearLayout.LayoutParams(Ui.px(this, 150), Ui.px(this, 130)).apply { topMargin = Ui.px(this@DirectorActivity, 14) } else LinearLayout.LayoutParams(-1, Ui.px(this, 92)).apply { topMargin = Ui.px(this@DirectorActivity, 4) }
        (shutter.layoutParams as? FrameLayout.LayoutParams)?.let { it.width = Ui.px(this, 88); it.height = Ui.px(this, if (on) 72 else 88); it.gravity = if (on) Gravity.TOP or Gravity.CENTER_HORIZONTAL else Gravity.CENTER; shutter.layoutParams = it }
        (pauseBtn.layoutParams as? FrameLayout.LayoutParams)?.let { it.width = if (on) Ui.px(this, 92) else -2; it.height = Ui.px(this, if (on) 44 else 46); it.gravity = if (on) Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL else Gravity.CENTER_VERTICAL or Gravity.END; pauseBtn.layoutParams = it }
        pauseBtn.textSize = if (on) 12f else 13f
        phBtnV?.let { pb -> (pb.layoutParams as? FrameLayout.LayoutParams)?.let { it.width = if (on) Ui.px(this, 92) else -2; it.height = Ui.px(this, if (on) 44 else 46); it.gravity = if (on) Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL else Gravity.CENTER_VERTICAL or Gravity.END; pb.layoutParams = it }; pb.textSize = if (on) 12f else 13f }
        row.setPadding(Ui.px(this, 8), Ui.px(this, if (on) 28 else 6), Ui.px(this, 8), Ui.px(this, 12))
    }
    /* ---------- new look (upright): the picture fills the screen, the buttons float over it ---------- */
    private var topSp: View? = null; private var topFull: View? = null
    private var flashB: View? = null; private var zoomPill: LinearLayout? = null; private var fmtPill: TextView? = null; private var qPill: TextView? = null
    private fun glass(r: Float) = Ui.round(0x6B0C0C0C, Ui.dp(this, r), 0x29FFFFFF, Ui.px(this, 1))
    private fun buildNewLook(c: android.content.Context) {
        val top = topV as LinearLayout; val st = stageV as FrameLayout
        top.addView(View(c).also { topSp = it }, LinearLayout.LayoutParams(0, 1, 1f))   // 6: space
        val cl = Ui.label(c, "📍", 16f, Color.WHITE, true); cl.gravity = Gravity.CENTER; cl.contentDescription = t("Location", "Lokasi"); cl.setOnClickListener { toggleLoc() }; camLocB = cl
        val fb = Ui.label(c, "⛶", 20f, Color.WHITE, true); fb.gravity = Gravity.CENTER; fb.background = glass(22f)
        fb.contentDescription = t("Full screen", "Skrin penuh"); fb.setOnClickListener { setFull(true) }
        top.addView(fb, LinearLayout.LayoutParams(Ui.px(c, 44), Ui.px(c, 44))); topFull = fb   // 7: full screen
        val fl = Ui.label(c, "🔦", 18f, Color.WHITE, true); fl.gravity = Gravity.CENTER; fl.background = glass(22f); fl.contentDescription = "Flash"
        fl.setOnClickListener { val m = mainSrc ?: return@setOnClickListener
            if (m.local) { Focus.torch = !Focus.torch; cam?.let { k -> Focus.light(k.capturer, k.front, Focus.torch, Focus.ev) }
                fl.setTextColor(if (Focus.torch) Ui.GOLD2 else Color.WHITE); toast(if (Focus.torch) t("Flash on", "Flash hidup") else t("Flash off", "Flash mati")) } }
        st.addView(fl, Ui.fl(Ui.px(c, 44), Ui.px(c, 44), Gravity.TOP or Gravity.END)); flashB = fl
        val zp = LinearLayout(c); zp.orientation = LinearLayout.HORIZONTAL; zp.background = glass(22f); val q = Ui.px(c, 4); zp.setPadding(q, q, q, q)
        val zs = listOf(1f, 2f, 3f); val zb = ArrayList<TextView>()
        fun paintZ(z: Float) = zb.forEachIndexed { i, v -> val on = kotlin.math.abs(zs[i] - z) < 0.05f; v.background = if (on) Ui.round(0xEBFFFFFF.toInt(), Ui.dp(c, 17f)) else null; v.setTextColor(if (on) 0xFF111111.toInt() else Color.WHITE) }
        zs.forEachIndexed { i, z -> val v = Ui.label(c, if (i == 0) "1×" else "${z.toInt()}", 12f, Color.WHITE, true); v.gravity = Gravity.CENTER
            v.setOnClickListener { val m = mainSrc ?: return@setOnClickListener; m.zoom = z; prog.zoomMain = z; paintZ(z) }
            zb.add(v); zp.addView(v, LinearLayout.LayoutParams(Ui.px(c, 40), Ui.px(c, 34))) }
        paintZ(1f); st.addView(zp, Ui.fl(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)); zoomPill = zp
        (chipsV as? LinearLayout)?.let { ch ->
            val f = Ui.label(c, "", 12f, Color.WHITE, true); val h = Ui.label(c, "", 12f, Color.WHITE, true)
            for (v in listOf(f, h)) { v.background = glass(17f); v.setPadding(Ui.px(c, 12), Ui.px(c, 7), Ui.px(c, 12), Ui.px(c, 7)); v.setOnClickListener { settingsSheet() } }
            ch.addView(f, 0, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = Ui.px(c, 6) }); ch.addView(h, 1, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = Ui.px(c, 6) })
            fmtPill = f; qPill = h
            val lp0 = Ui.label(c, "📍", 15f, Color.WHITE, true); lp0.gravity = Gravity.CENTER; lp0.contentDescription = t("Location", "Lokasi"); lp0.setOnClickListener { toggleLoc() }
            ch.addView(lp0, LinearLayout.LayoutParams(Ui.px(c, 34), Ui.px(c, 34)).apply { leftMargin = Ui.px(c, 6); gravity = Gravity.CENTER_VERTICAL }); locPill = lp0; paintLoc(); main.postDelayed({ myLoc() }, 3000) }
    }
    private fun newLook(sideUi: Boolean) {
        val st = stageV as FrameLayout; val top = topV as LinearLayout; val camT = navMode == "cam"; val px = { n: Int -> Ui.px(this, n) }
        // the Camera extras go back to the stage first (they join the top row again below, Camera upright only)
        listOfNotNull(flashB, camLocB).forEach { v -> if (v.parent !== st) { (v.parent as? android.view.ViewGroup)?.removeView(v); st.addView(v, FrameLayout.LayoutParams(px(40), px(40))) } }
        val sp6 = topSp!!; val fs7 = topFull!!
        // the Fast/HDR button goes back into the bottom bar whenever it was lifted out
        phBtnV?.let { pb -> if (pb.parent !== barV) { (pb.parent as? android.view.ViewGroup)?.removeView(pb); barV?.addView(pb, FrameLayout.LayoutParams(-2, px(46), Gravity.CENTER_VERTICAL or Gravity.END)) } }
        (modesV)?.let { m -> for (k in 0 until m.childCount) m.getChildAt(k).visibility = View.VISIBLE }
        // 📍 of Video goes back into its pills (it joins the left column only when sideways)
        locPill?.let { lp -> val ch = chipsV as? LinearLayout; if (ch != null && lp.parent !== ch) { (lp.parent as? android.view.ViewGroup)?.removeView(lp); ch.addView(lp, LinearLayout.LayoutParams(px(34), px(34)).apply { leftMargin = px(6); gravity = Gravity.CENTER_VERTICAL }) } }
        if (sideUi) {
            // sideways: every button of the top line sits in the left column (fps too); the right side keeps the logo, photo, flip
            listOfNotNull(fmtPill, qPill).forEach { it.visibility = View.GONE }; fullBtn?.visibility = View.GONE; srcChip.visibility = View.VISIBLE
            modesV?.let { m -> m.visibility = View.VISIBLE; m.getChildAt(0)?.visibility = if (camT) View.VISIBLE else View.GONE; m.getChildAt(1)?.visibility = if (camT) View.GONE else View.VISIBLE }
            val sq = px(38)
            top.setPadding(px(10), px(8), px(10), px(8))
            for (k in 0 until top.childCount) { val v = top.getChildAt(k); if (k != 1) v.layoutParams = LinearLayout.LayoutParams(sq, sq).apply { topMargin = px(4); gravity = Gravity.CENTER_HORIZONTAL } }
            sp6.visibility = View.GONE
            val extras = ArrayList<View>()
            if (camT) { camLocB?.let { extras.add(it) }; extras.add(fpsTx); phBtnV?.let { extras.add(it) }; flashB?.let { extras.add(it) } }
            else { locPill?.let { extras.add(it) }; extras.add(fpsTx); listOfNotNull(camLocB, flashB).forEach { it.visibility = View.GONE } }
            for (v in extras) { (v.parent as? android.view.ViewGroup)?.removeView(v); v.visibility = View.VISIBLE
                val lp = when { v === fpsTx -> LinearLayout.LayoutParams(-2, -2); v === phBtnV -> LinearLayout.LayoutParams(-2, px(32)); else -> LinearLayout.LayoutParams(sq, sq) }
                lp.topMargin = px(4); lp.gravity = Gravity.CENTER_HORIZONTAL; top.addView(v, top.indexOfChild(sp6), lp) }
            fpsTx.background = null; fpsTx.textSize = 11f; fpsTx.setPadding(0, px(2), 0, px(2))
            phBtnV?.let { pb -> pb.background = glass(16f); (pb as? TextView)?.textSize = 11f; pb.setPadding(px(6), 0, px(6), 0); (pb as? TextView)?.setTextColor(0xFFE6C27A.toInt()) }
            fs7.visibility = View.VISIBLE
            camLocB?.textSize = 15f; locPill?.textSize = 15f; paintLoc()
            // zoom: bottom middle of the picture
            zoomPill?.let { z -> z.visibility = View.VISIBLE
                z.layoutParams = FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { leftMargin = bandL; rightMargin = bandR; bottomMargin = (if (camT) 0 else bandB) + px(12) }; z.bringToFront() }
            return }
        listOfNotNull(topV, tilesV, rowV, tabV).forEach { (it.parent as? android.view.ViewGroup)?.removeView(it) }
        rootV.removeAllViews(); rootV.addView(st, LinearLayout.LayoutParams(-1, -1)); bandL = 0; bandR = 0; bandB = 0
        // top row: ✕ · the four square buttons · full screen (Camera: style + settings, full screen)
        top.background = null; top.setPadding(px(16), px(12), px(16), 0); top.orientation = LinearLayout.HORIZONTAL; top.gravity = Gravity.CENTER_VERTICAL
        val tc = top.getChildAt(1); tc.visibility = View.INVISIBLE; tc.layoutParams = LinearLayout.LayoutParams(0, 1, if (camT) 0f else 1f)
        sp6.visibility = View.VISIBLE; sp6.layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        fs7.visibility = View.VISIBLE; fs7.layoutParams = LinearLayout.LayoutParams(px(44), px(44)); fullBtn?.visibility = View.GONE
        top.getChildAt(0).let { it.background = glass(22f); it.layoutParams = LinearLayout.LayoutParams(px(44), px(44)) }
        var first = true
        for (k in 2..5) { val v = top.getChildAt(k); v.background = Ui.round(0xD11C1B19.toInt(), Ui.dp(this, 14f), 0xFF34302B.toInt(), px(1))
            v.layoutParams = LinearLayout.LayoutParams(px(44), px(44)).apply { if (!(first && v.visibility == View.VISIBLE)) leftMargin = px(8) }; if (v.visibility == View.VISIBLE) first = false }
        st.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        fun at(v: View?, g: Int, f: (FrameLayout.LayoutParams) -> Unit) { v ?: return; val l = (v.layoutParams as? FrameLayout.LayoutParams) ?: FrameLayout.LayoutParams(-2, -2); l.gravity = g; l.leftMargin = 0; l.rightMargin = 0; l.topMargin = 0; l.bottomMargin = 0; f(l); v.layoutParams = l }
        // video: 9:16 · 1080p · source · look under the top row
        fmtPill?.text = if (W < H) "9:16" else if (W == H) "1:1" else "16:9"; qPill?.text = if (maxOf(W, H) >= 1920) "1080p" else "720p"
        listOfNotNull(fmtPill, qPill).forEach { it.visibility = View.VISIBLE }
        chipsV?.visibility = if (camT) View.GONE else View.VISIBLE; srcChip.visibility = View.GONE
        at(chipsV, Gravity.TOP or Gravity.START) { it.leftMargin = px(16); it.topMargin = px(68) }
        // fps: Camera = on the top row; Video = at the end of the pills
        (fpsTx.parent as? android.view.ViewGroup)?.removeView(fpsTx)
        if (!camT) { fpsTx.background = glass(17f); fpsTx.textSize = 12f; fpsTx.setPadding(px(12), px(7), px(12), px(7)) }
        if (!camT) (chipsV as? LinearLayout)?.addView(fpsTx, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = px(6); gravity = Gravity.CENTER_VERTICAL })
        lookChip.maxWidth = px(110); lookChip.maxLines = 1; lookChip.ellipsize = android.text.TextUtils.TruncateAt.END
        at(timeTx, Gravity.TOP or Gravity.CENTER_HORIZONTAL) { it.topMargin = px(112) }
        if (::histV.isInitialized) at(histV, Gravity.TOP or Gravity.START) { it.leftMargin = px(16); it.topMargin = px(if (camT) 68 else 112); it.width = px(112); it.height = px(56) }
        // camera: flash + Fast/HDR on the right
        flashB?.visibility = if (camT) View.VISIBLE else View.GONE
        // Camera: one line — 🎨 ⚙ 📍 fps · · · ⚡Fast 🔦 ⛶ (sizes shrink a little so all fit)
        camLocB?.visibility = if (camT) View.VISIBLE else View.GONE
        if (camT) {
            val sq = px(40)
            for (k in listOf(4, 5)) top.getChildAt(k)?.layoutParams = LinearLayout.LayoutParams(sq, sq).apply { if (k == 5) leftMargin = px(6) }
            fs7.layoutParams = LinearLayout.LayoutParams(sq, sq).apply { leftMargin = px(6) }
            camLocB?.let { v -> (v.parent as? android.view.ViewGroup)?.removeView(v); top.addView(v, top.indexOfChild(sp6), LinearLayout.LayoutParams(sq, sq).apply { leftMargin = px(6) }) }
            fpsTx.background = null; fpsTx.textSize = 11f; fpsTx.setPadding(px(4), 0, 0, 0)
            top.addView(fpsTx, top.indexOfChild(sp6), LinearLayout.LayoutParams(-2, -2).apply { leftMargin = px(4) })
            phBtnV?.let { pb -> (pb.parent as? android.view.ViewGroup)?.removeView(pb); pb.background = glass(17f); (pb as? TextView)?.setTextColor(0xFFE6C27A.toInt()); (pb as? TextView)?.textSize = 12f
                pb.setPadding(px(10), 0, px(10), 0); top.addView(pb, top.indexOfChild(fs7), LinearLayout.LayoutParams(-2, px(34))) }
            flashB?.let { v -> (v.parent as? android.view.ViewGroup)?.removeView(v); v.visibility = View.VISIBLE; top.addView(v, top.indexOfChild(fs7), LinearLayout.LayoutParams(sq, sq).apply { leftMargin = px(6) }) }
            paintLoc()
        }
        // bottom: (tabs or camera tiles) · logo row · FOTO/VIDEO · zoom
        val bot = if (camT) px(80) else px(112)
        if (camT) tabV?.let { st.addView(it, FrameLayout.LayoutParams(-1, px(66), Gravity.BOTTOM).apply { leftMargin = px(12); rightMargin = px(12); bottomMargin = px(10) }) }
        else { tilesV.visibility = View.VISIBLE; st.addView(tilesV, FrameLayout.LayoutParams(-1, px(108), Gravity.BOTTOM).apply { bottomMargin = px(8) }) }
        rowV.background = null
        (rowV as LinearLayout).setPadding(px(20), 0, px(20), px(4))
        st.addView(rowV, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { bottomMargin = bot })
        modesV?.let { m -> m.visibility = View.VISIBLE; (m.getChildAt(0) as? TextView)?.let { v -> v.visibility = if (camT) View.VISIBLE else View.GONE; v.text = t("PHOTO", "FOTO") }
            (m.getChildAt(1) as? TextView)?.let { v -> v.visibility = if (camT) View.GONE else View.VISIBLE; v.text = "VIDEO"; v.setTextColor(0xFFFF6B6B.toInt()) }
            for (k in 0 until m.childCount) (m.getChildAt(k) as? TextView)?.let { v -> v.textSize = 12f; v.letterSpacing = 0.15f; v.setPadding(0, px(2), 0, px(2)) } }
        barV?.layoutParams = LinearLayout.LayoutParams(-1, px(100)).apply { topMargin = px(2) }
        at(shutter, Gravity.CENTER) { it.width = px(108); it.height = px(100) }
        at(pauseBtn, Gravity.START or Gravity.CENTER_VERTICAL) { it.width = px(72); it.height = px(48) }
        pauseBtn.background = glass(24f); pauseBtn.setTextColor(Color.WHITE)
        at(phThumb, Gravity.START or Gravity.CENTER_VERTICAL) { it.width = px(48); it.height = px(48) }
        if (camT) phThumb.visibility = if (phThumb.drawable != null) View.VISIBLE else View.GONE else paintThumbPause()
        flipV?.background = glass(24f)
        at(flipV, Gravity.BOTTOM or Gravity.END) { it.rightMargin = px(20); it.bottomMargin = bot + px(4) + px(26); it.width = px(48); it.height = px(48) }
        zoomPill?.visibility = View.VISIBLE
        at(zoomPill, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL) { it.bottomMargin = bot + px(140) }
        listOfNotNull(top, rowV, flipV, zoomPill, flashB, chipsV, fpsTx, timeTx).forEach { if (it.parent === st) it.bringToFront() }   // (bringing a row member to the front would move it to the row's end)
        if (camT) tabV?.bringToFront() else tilesV.bringToFront()
    }
    private fun arrangeNow() = arrange(resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
    private fun arrange(sideUi: Boolean) {
        if (!::rootV.isInitialized || full) return
        listOfNotNull(topV, stageV, tilesV, rowV, tabV).forEach { (it.parent as? android.view.ViewGroup)?.removeView(it) }
        rootV.removeAllViews(); rootV.orientation = LinearLayout.VERTICAL
        val d0 = Ui.px(this, 12); val st = stageV as FrameLayout; val top = topV as LinearLayout; val tc = top.getChildAt(1)
        if (!sideUi) {
            bandL = 0; bandR = 0; bandB = 0
            top.orientation = LinearLayout.HORIZONTAL; top.gravity = Gravity.CENTER_VERTICAL; top.background = null; top.setPadding(d0, d0 * 2, d0, d0); tc.visibility = View.VISIBLE
            tc.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            for (k in 0 until top.childCount) if (k != 1) top.getChildAt(k).layoutParams = LinearLayout.LayoutParams(Ui.px(this, 46), Ui.px(this, 46)).apply { if (k > 1) leftMargin = Ui.px(this@DirectorActivity, 5) }
            rootV.addView(top, LinearLayout.LayoutParams(-1, -2))
            if (land) {   // 16:9 on an upright phone: the picture sits right under the top bar
                val sw = resources.displayMetrics.widthPixels; rootV.addView(st, LinearLayout.LayoutParams(-1, sw * 9 / 16 + Ui.px(this, 120)))
                rootV.addView(tilesV, LinearLayout.LayoutParams(-1, Ui.px(this, 108))); rootV.addView(View(this), LinearLayout.LayoutParams(-1, 0, 1f))
            } else { rootV.addView(st, LinearLayout.LayoutParams(-1, 0, 1f)); rootV.addView(tilesV, LinearLayout.LayoutParams(-1, Ui.px(this, 108))) }
            rootV.addView(rowV, LinearLayout.LayoutParams(-1, -2))
            tabV?.let { tb -> (tb.parent as? android.view.ViewGroup)?.removeView(tb)
                if (navMode == "cam") rootV.addView(tb, LinearLayout.LayoutParams(-1, Ui.px(this, 66)).apply { val m = Ui.px(this@DirectorActivity, 12); leftMargin = m; rightMargin = m; bottomMargin = Ui.px(this@DirectorActivity, 10) }) }
        } else {
            // sideways: the picture fills the screen; buttons sit in the dark bands at the left and right, the camera tiles along the bottom
            rootV.addView(st, LinearLayout.LayoutParams(-1, -1))
            val shade = { o: android.graphics.drawable.GradientDrawable.Orientation -> android.graphics.drawable.GradientDrawable(o, intArrayOf(0x99000000.toInt(), 0x00000000)) }
            top.orientation = LinearLayout.VERTICAL; top.gravity = Gravity.CENTER_HORIZONTAL; tc.visibility = View.GONE
            top.background = shade(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT); top.setPadding(d0, d0, d0 * 2, d0)
            for (k in 0 until top.childCount) if (k != 1) top.getChildAt(k).layoutParams = LinearLayout.LayoutParams(Ui.px(this, 44), Ui.px(this, 44)).apply { if (k > 1) topMargin = Ui.px(this@DirectorActivity, 6) }
            st.addView(top, FrameLayout.LayoutParams(-2, -1, Gravity.START))
            bandL = Ui.px(this, 76); bandR = Ui.px(this, 168); bandB = Ui.px(this, 64)
            st.addView(tilesV, FrameLayout.LayoutParams(-1, bandB, Gravity.BOTTOM).apply { leftMargin = bandL; rightMargin = bandR })
            rowV.background = null
            st.addView(rowV, FrameLayout.LayoutParams(bandR, -2, Gravity.END or Gravity.TOP))
        }
        if (!sideUi) rowV.background = null
        // camera tiles: thinner when sideways, the "+" centred (its word hidden)
        val dd = Ui.px(this, 12); tiles.setPadding(dd, if (sideUi) dd / 2 else dd, dd, if (sideUi) dd / 2 else 0)
        addLbl?.visibility = if (sideUi) View.GONE else View.VISIBLE
        rowCompact(sideUi)
        (chipsV?.layoutParams as? FrameLayout.LayoutParams)?.let { it.topMargin = d0; it.leftMargin = bandL + d0; chipsV?.layoutParams = it }
        (fpsTx.layoutParams as? FrameLayout.LayoutParams)?.let { it.topMargin = d0; it.rightMargin = bandR + d0; fpsTx.layoutParams = it }
        (fullBtn?.layoutParams as? FrameLayout.LayoutParams)?.let { it.topMargin = d0 + Ui.px(this, 40); it.rightMargin = bandR + d0; fullBtn?.layoutParams = it }
        // the last photo: upright = left of the big button (under the camera tiles); sideways = right band, above the front/back button
        (phThumb.parent as? android.view.ViewGroup)?.removeView(phThumb)
        val tb = Ui.px(this, 54)
        if (sideUi) st.addView(phThumb, FrameLayout.LayoutParams(tb, tb, Gravity.BOTTOM or Gravity.END).apply { rightMargin = (bandR - tb) / 2; bottomMargin = d0 + Ui.px(this@DirectorActivity, 62) })
        else barV?.addView(phThumb, FrameLayout.LayoutParams(tb, tb, Gravity.START or Gravity.CENTER_VERTICAL).apply { leftMargin = d0 })
        (flipV?.layoutParams as? FrameLayout.LayoutParams)?.let { it.rightMargin = if (sideUi) (bandR - Ui.px(this, 48)) / 2 else d0; it.bottomMargin = d0; flipV?.layoutParams = it }
        if (sideUi) { listOf(top, tilesV, rowV, phThumb).forEach { it.bringToFront() }; flipV?.bringToFront() }   // (in the upright column this would change the order)
        newLook(sideUi)
        main.post { fitSv() }
    }

    override fun onDestroy() {
        Iso.rec?.let { r -> Iso.rec = null; r.stop { } }; try { isoOut?.close() } catch (e: Exception) {}
        super.onDestroy(); stopped = true; main.removeCallbacksAndMessages(null)
        enc?.let { e -> prog.detachEncoder { e.stop { } } }
        links.values.toList().forEach { it.close() }; sig?.close()
        srcs.forEach { s -> s.track?.let { t -> try { t.removeSink(prog.mainSink); t.removeSink(prog.secSink) } catch (e: Exception) {} }; s.tileView?.let { v -> s.track?.removeSink(v); v.release() } }
        cam?.stop(); prog.release()
    }

    /* ---------- screen (same layout as the web Director) ---------- */
    private lateinit var srcChip: TextView
    private lateinit var lookChip: TextView
    private lateinit var camsTx: TextView
    private lateinit var zoomTx: TextView
    private lateinit var countTx: TextView

    private fun buildUi(): View {
        val c = this; val d = Ui.px(c, 10)
        val root = LinearLayout(c); root.orientation = LinearLayout.VERTICAL; root.setBackgroundColor(Ui.BG); rootV = root
        // top bar: back · name + cameras live · videos · studio · style · settings
        val top = LinearLayout(c); top.orientation = LinearLayout.HORIZONTAL; top.gravity = Gravity.CENTER_VERTICAL; top.setPadding(d, d * 2, d, d)
        val ib = { ic: Int, f: () -> Unit -> Ui.iconBtn(c, ic) { f() } }
        top.addView(ib(R.drawable.ic_back) { navBack.handleOnBackPressed() }, LinearLayout.LayoutParams(Ui.px(c, 46), Ui.px(c, 46)))
        val tc = LinearLayout(c); tc.orientation = LinearLayout.VERTICAL; tc.setPadding(d, 0, d / 2, 0)
        val nm = sp.getString("devName", "")?.takeIf { it.isNotEmpty() } ?: "ProMultiCam"
        tc.addView(Ui.label(c, nm, 18f, Ui.TEXT, true).apply { maxLines = 1 })
        camsTx = Ui.label(c, "", 12f, 0xFF6FCF97.toInt(), true); tc.addView(camsTx)
        top.addView(tc, LinearLayout.LayoutParams(0, -2, 1f))
        for ((ic, f) in listOf<Pair<Int, () -> Unit>>(R.drawable.ic_video to { startActivity(Intent(c, VideosActivity::class.java)) },
            R.drawable.ic_studio to { studioSheet() }, R.drawable.ic_palette to { styleSheet() }, R.drawable.ic_sliders to { settingsSheet() }))
            top.addView(ib(ic, f), LinearLayout.LayoutParams(Ui.px(c, 46), Ui.px(c, 46)).apply { leftMargin = Ui.px(c, 5) })
        root.addView(top); topV = top

        // the program picture
        val stage = FrameLayout(c); stage.background = Ui.checker(c)
        val sv = SurfaceView(c); mainSv = sv
        sv.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(h: SurfaceHolder) {}
            override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) { prog.setPreview(h.surface, w, hh) }
            override fun surfaceDestroyed(h: SurfaceHolder) { prog.setPreview(null, 0, 0) }
        })
        stage.addView(sv, Ui.fl(-1, -1, Gravity.CENTER)); stage.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> stage.post { fitSv() } }
        // tap = focus there (like the phone camera); hold = back to auto focus
        val tapper = android.view.GestureDetector(c, object : android.view.GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: android.view.MotionEvent) = true
            override fun onSingleTapUp(e: android.view.MotionEvent): Boolean { focusAt(stage, e.x + sv.left, e.y + sv.top, false); return true }
            override fun onLongPress(e: android.view.MotionEvent) { focusAt(stage, e.x + sv.left, e.y + sv.top, true) }
        })
        var pinching = false
        val pinch = android.view.ScaleGestureDetector(c, object : android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(g: android.view.ScaleGestureDetector): Boolean { pinching = true; return mainSrc != null }
            override fun onScale(g: android.view.ScaleGestureDetector): Boolean {
                val s = mainSrc ?: return false; val z = (s.zoom * g.scaleFactor).coerceIn(1f, 4f); s.zoom = z; prog.zoomMain = z
                zoomTx.text = String.format(Locale.US, "%.1f×", z); zoomTx.animate().cancel(); zoomTx.alpha = 1f; return true }
            override fun onScaleEnd(g: android.view.ScaleGestureDetector) { zoomTx.animate().alpha(0f).setStartDelay(900).setDuration(300).start() }
        })
        sv.setOnTouchListener { v, e ->
            if (dragFree(v, e)) return@setOnTouchListener true   // Free text: drag a line or the box
            pinch.onTouchEvent(e)
            if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN) pinching = false
            if (e.actionMasked == android.view.MotionEvent.ACTION_POINTER_DOWN) { val cx = android.view.MotionEvent.obtain(e); cx.action = android.view.MotionEvent.ACTION_CANCEL; tapper.onTouchEvent(cx); cx.recycle() }
            if (e.pointerCount > 1 || pinching) { if (e.actionMasked == android.view.MotionEvent.ACTION_UP) pinching = false; true } else tapper.onTouchEvent(e)
        }
        val chips = LinearLayout(c); chips.orientation = LinearLayout.HORIZONTAL; chipsV = chips
        srcChip = Ui.label(c, "", 13f, Ui.GOLD, true); srcChip.background = Ui.round(0xB0000000.toInt(), Ui.dp(c, 99f)); srcChip.setPadding(d, d / 2, d, d / 2)
        lookChip = Ui.label(c, "", 13f, Ui.TEXT, true); lookChip.background = Ui.round(0xB0000000.toInt(), Ui.dp(c, 99f)); lookChip.setPadding(d, d / 2, d, d / 2)
        lookChip.setOnClickListener { styleSheet() }
        cueChip = Ui.label(c, "📣", 13f, Ui.TEXT, true); cueChip.background = Ui.round(0xB0000000.toInt(), Ui.dp(c, 99f)); cueChip.setPadding(d, d / 2, d, d / 2); cueChip.visibility = View.GONE
        cueChip.setOnClickListener { cueSheet() }
        chips.addView(srcChip); chips.addView(lookChip, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = d / 2 }); chips.addView(cueChip, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = d / 2 })
        stage.addView(chips, Ui.fl(-2, -2, Gravity.TOP or Gravity.START).apply { leftMargin = d; topMargin = d })
        timeTx = Ui.label(c, "", 13f, Color.WHITE, true); timeTx.setPadding(d, d / 3, d, d / 3); timeTx.background = Ui.round(Ui.RED, Ui.dp(c, 99f)); timeTx.visibility = View.GONE
        stage.addView(timeTx, Ui.fl(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = Ui.px(c, 46) })
        fpsTx = Ui.label(c, "", 11f, Color.WHITE, true); fpsTx.setPadding(d / 2, d / 4, d / 2, d / 4); fpsTx.background = Ui.round(0x88000000.toInt(), Ui.dp(c, 8f))
        stage.addView(fpsTx, Ui.fl(-2, -2, Gravity.TOP or Gravity.END).apply { rightMargin = d; topMargin = d })
        // full screen: only the picture and the big button
        val fb = Ui.label(c, "⛶", 20f, Color.WHITE, true); fb.gravity = Gravity.CENTER; fb.background = Ui.round(0x88000000.toInt(), Ui.dp(c, 99f)); fullBtn = fb
        fb.contentDescription = t("Full screen", "Skrin penuh"); fb.setOnClickListener { setFull(true) }
        stage.addView(fb, Ui.fl(Ui.px(c, 42), Ui.px(c, 42), Gravity.TOP or Gravity.END).apply { rightMargin = d; topMargin = d + Ui.px(c, 40) })
        // front / back camera of the angle on screen
        val flipB = android.widget.ImageView(c); flipV = flipB; flipB.setImageResource(R.drawable.ic_flip); flipB.imageTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
        flipB.background = Ui.round(0x88000000.toInt(), Ui.dp(c, 99f)); flipB.setPadding(d, d, d, d)
        flipB.setOnClickListener { val s = mainSrc ?: return@setOnClickListener
            if (s.local) { cam?.flip(); Focus.torch = false } else s.data?.send(mapOf("t" to "cc", "op" to "flip"))
            camState[s.id]?.set(0, 0); toast(t("Front / back camera", "Kamera depan / belakang")) }
        stage.addView(flipB, Ui.fl(Ui.px(c, 48), Ui.px(c, 48), Gravity.BOTTOM or Gravity.END).apply { rightMargin = d; bottomMargin = d })
        // photo: a still of the picture on screen, or a full-size HD photo from the camera
        val shotB = android.widget.ImageView(c); shotB.setImageResource(R.drawable.ic_camera); shotB.imageTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
        shotB.background = Ui.round(0x88000000.toInt(), Ui.dp(c, 99f)); shotB.setPadding(d, d, d, d)
        shotB.setOnClickListener { val n = sp.getInt("ptimer", 0); if (n > 0) countdown(n) { askHd() } else askHd() }   // one tap: HD photo (after the timer, when set)
        shotB.setOnLongClickListener { photoSheet(); true }   // hold: choose screen photo / brand on or off
        shotBtn = shotB
        stage.addView(shotB, Ui.fl(Ui.px(c, 48), Ui.px(c, 48), Gravity.BOTTOM or Gravity.END).apply { rightMargin = d; bottomMargin = d + Ui.px(c, 58) })
        // shooting aids (screen only): grid lines, brightness graph, photo countdown
        gridV = GridView(c, { W }, { H }); stage.addView(gridV, 0.let { Ui.fl(-1, -1) }); gridV.isClickable = false
        histV = HistView(c); stage.addView(histV, Ui.fl(Ui.px(c, 112), Ui.px(c, 56), Gravity.TOP or Gravity.START).apply { leftMargin = d; topMargin = Ui.px(c, 52) })
        cdTx = Ui.label(c, "", 96f, Color.WHITE, true); cdTx.setShadowLayer(12f, 0f, 0f, Color.BLACK); cdTx.visibility = View.GONE
        stage.addView(cdTx, Ui.fl(-2, -2, Gravity.CENTER)); applyAids()
        // the last photo, small, like a phone camera: tap to look, then save / share / delete
        phThumb = android.widget.ImageView(c); phThumb.scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
        phThumb.background = Ui.round(0xFF000000.toInt(), Ui.dp(c, 10f), Ui.GOLD, Ui.px(c, 2)); phThumb.setPadding(Ui.px(c, 2), Ui.px(c, 2), Ui.px(c, 2), Ui.px(c, 2)); phThumb.clipToOutline = true
        phThumb.setOnClickListener { if (navMode == "vid") startActivity(Intent(c, VideosActivity::class.java)) else photoViewer(0) }
        stage.addView(phThumb, Ui.fl(Ui.px(c, 54), Ui.px(c, 54), Gravity.BOTTOM or Gravity.START).apply { leftMargin = d; bottomMargin = d })
        refreshThumb()
        // zoom: upright slider on the right, like the web
        zoomTx = Ui.label(c, "1.0×", 13f, Ui.GOLD, true)
        // zoom with two fingers on the picture; the level shows for a moment
        zoomTx.textSize = 22f; zoomTx.setPadding(d, d / 2, d, d / 2); zoomTx.background = Ui.round(0x99000000.toInt(), Ui.dp(c, 99f)); zoomTx.alpha = 0f
        stage.addView(zoomTx, Ui.fl(-2, -2, Gravity.CENTER))
        zoomBar = SeekBar(c); zoomBar.max = 100; zoomBar.rotation = 270f
        zoomBar.progressTintList = android.content.res.ColorStateList.valueOf(Ui.GOLD); zoomBar.thumbTintList = android.content.res.ColorStateList.valueOf(Ui.GOLD)
        zoomBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(b: SeekBar?, p: Int, user: Boolean) { val z = 1f + p / 100f * 3f; zoomTx.text = String.format(Locale.US, "%.1f×", z); if (!user) return; mainSrc?.zoom = z; prog.zoomMain = z }
            override fun onStartTrackingTouch(b: SeekBar?) {}
            override fun onStopTrackingTouch(b: SeekBar?) {}
        })
        zoomBar.visibility = View.GONE
        countTx = Ui.label(c, "", 96f, Color.WHITE, true); countTx.visibility = View.GONE; countTx.setShadowLayer(12f, 0f, 2f, Color.BLACK)
        stage.addView(countTx, Ui.fl(-2, -2, Gravity.CENTER))
        root.addView(stage, LinearLayout.LayoutParams(-1, 0, 1f)); stageV = stage

        // camera tiles + "add camera"
        val hs = HorizontalScrollView(c); hs.isHorizontalScrollBarEnabled = false
        tiles = LinearLayout(c); tiles.orientation = LinearLayout.HORIZONTAL; tiles.setPadding(d, d, d, 0)
        hs.addView(tiles)
        root.addView(hs, LinearLayout.LayoutParams(-1, Ui.px(c, 108))); tilesV = hs
        addTile = LinearLayout(c); addTile.orientation = LinearLayout.VERTICAL; addTile.gravity = Gravity.CENTER
        addTile.background = GradientDrawable().apply { setColor(0xFF15140F.toInt()); cornerRadius = Ui.dp(c, 10f); setStroke(Ui.px(c, 2), Ui.GOLD, Ui.dp(c, 6f), Ui.dp(c, 4f)) }
        val pc = android.widget.ImageView(c); pc.setImageResource(R.drawable.ic_plus); pc.setColorFilter(0xFF1A1407.toInt())
        pc.background = Ui.goldFace(c, Ui.dp(c, 16f)); val pp = Ui.px(c, 7); pc.setPadding(pp, pp, pp, pp)
        // "+" in the middle of the box, the word on the same line as the camera names
        addTile.addView(View(c), LinearLayout.LayoutParams(1, 0, 1f))
        addTile.addView(pc, LinearLayout.LayoutParams(Ui.px(c, 32), Ui.px(c, 32)))
        addTile.addView(View(c), LinearLayout.LayoutParams(1, 0, 1f))
        addLbl = Ui.center(Ui.label(c, t("Camera", "Kamera"), 11f, Ui.GOLD, true)); addTile.addView(addLbl, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = Ui.px(c, 6) })
        addTile.setOnClickListener { connectSheet() }
        tiles.addView(addTile, LinearLayout.LayoutParams(Ui.px(c, 60), -1))

        // like a phone camera: Photo | Video, then one big round button in the middle
        val row = LinearLayout(c); row.orientation = LinearLayout.VERTICAL; row.setPadding(d, d / 2, d, d)
        pauseBtn = Ui.btn(c, "‖ " + t("Pause", "Jeda")) { togglePause() }; pauseBtn.isEnabled = false; pauseBtn.alpha = 0.5f
        recBtn = Ui.btn(c, "● " + t("Start Recording", "Mula Rakam"), true) { if (enc == null) countdown() else stopRec() }
        val modes = LinearLayout(c); modes.orientation = LinearLayout.HORIZONTAL; modes.gravity = Gravity.CENTER
        val mPhoto = Ui.label(c, t("Photo", "Foto"), 15f, Ui.SUB, true); val mVideo = Ui.label(c, "Video", 15f, Ui.SUB, true)
        for (mv in listOf(mPhoto, mVideo)) { mv.setPadding(d * 2, d / 2, d * 2, d / 2); modes.addView(mv) }
        shutter = Shutter(c)
        val bar = android.widget.FrameLayout(c)
        bar.addView(shutter, android.widget.FrameLayout.LayoutParams(Ui.px(c, 88), Ui.px(c, 88), Gravity.CENTER))
        pauseBtn.textSize = 13f; pauseBtn.minWidth = 0; pauseBtn.minimumWidth = 0
        bar.addView(pauseBtn, android.widget.FrameLayout.LayoutParams(-2, Ui.px(c, 46), Gravity.CENTER_VERTICAL or Gravity.END))
        // Photo mode: quick switch ⚡ Fast <-> HDR (where Pause sits in Video mode)
        val phBtn = Ui.btn(c, "") { if (phMode() == "fast" && !Auth.isPro) { needPro(); return@btn }; sp.edit().putString("phMode2", if (phMode() == "fast") "hdr" else "fast").apply(); paintModeFn?.invoke()
            toast(if (phMode() == "fast") t("⚡ Fast: instant", "⚡ Laju: terus jadi") else t("HDR: sharper, hold ~2 s", "HDR: lebih tajam, pegang ~2 saat")) }
        phBtn.textSize = 13f; phBtn.minWidth = 0; phBtn.minimumWidth = 0; phBtnV = phBtn
        bar.addView(phBtn, android.widget.FrameLayout.LayoutParams(-2, Ui.px(c, 46), Gravity.CENTER_VERTICAL or Gravity.END))
        fun paintMode() { if (resumeFile != null) shootPhoto = false   // continuing a video: video only
            val ph = shootPhoto; mPhoto.alpha = if (resumeFile != null) 0.35f else 1f
            mPhoto.setTextColor(if (ph) Ui.GOLD else Ui.SUB); mVideo.setTextColor(if (ph) Ui.SUB else 0xFFFF6B6B.toInt())
            pauseBtn.visibility = if (ph) View.INVISIBLE else View.VISIBLE; shotBtn?.visibility = View.GONE; paintThumbPause()
            phBtn.visibility = if (ph) View.VISIBLE else View.GONE
            phBtn.text = when (phMode()) { "fast" -> "⚡ " + t("Fast", "Laju"); "night" -> "🌙 " + t("Night", "Malam"); "bokeh" -> "👤 " + t("Portrait", "Potret"); else -> "HDR" }
            paintShutter() }
        fun setMode(ph: Boolean) { if (enc != null && ph != shootPhoto) { toast(t("Stop recording first", "Tamatkan rakaman dahulu")); return }
            if (ph && resumeFile != null) { toast(t("Photo is off while continuing a video", "Foto tak boleh semasa sambung video")); return }
            shootPhoto = ph; sp.edit().putBoolean("shootPhoto", ph).apply(); paintMode(); applyEis() }
        mPhoto.setOnClickListener { setMode(true) }; mVideo.setOnClickListener { setMode(false) }
        shutter.setOnClickListener {
            if (shootPhoto) { val n = sp.getInt("ptimer", 0); if (n > 0) countdown(n) { askHd() } else askHd() }
            else if (recBtn.isEnabled) recBtn.performClick() }
        shutter.setOnLongClickListener { if (shootPhoto) { photoSheet(); true } else false }
        recBtn.addTextChangedListener(object : android.text.TextWatcher { override fun beforeTextChanged(a: CharSequence?, b: Int, cc: Int, e: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, cc: Int, e: Int) {}; override fun afterTextChanged(e: android.text.Editable?) { paintShutter() } })
        row.addView(modes); row.addView(bar, LinearLayout.LayoutParams(-1, Ui.px(c, 92)).apply { topMargin = d / 3 }); modesV = modes; barV = bar
        shootPhoto = sp.getBoolean("shootPhoto", false); paintMode(); paintModeFn = { paintMode() }
        root.addView(row); rowV = row
        qBtn = Ui.btn(c, "") {}   // quality lives in Settings
        lookBtn = Ui.btn(c, "") {}; layBtn = Ui.btn(c, "") {}; trBtn = Ui.btn(c, "") {}
        buildNewLook(c)
        paintChips(); fpsLoop(); afOn = sp.getBoolean("autoframe", false); main.postDelayed(afTick, 500); cmOn = sp.getBoolean("cm", true); main.postDelayed({ colourLoop() }, 2000); main.postDelayed({ visLoop() }, 500)
        main.post { arrangeNow() }
        return root
    }
    private lateinit var addTile: LinearLayout; private var addLbl: TextView? = null
    private var paintModeFn: (() -> Unit)? = null
    private var shootPhoto = false; private var shotBtn: View? = null; private lateinit var shutter: Shutter
    private fun paintShutter() { if (!::shutter.isInitialized) return; shutter.photo = shootPhoto; shutter.rec = enc != null; shutter.alpha = if (shootPhoto || recBtn.isEnabled) 1f else 0.5f; shutter.invalidate()
        shutter.contentDescription = if (shootPhoto) t("Take photo", "Ambil foto") else recBtn.text }
    /* the big button has the app logo's shape: red = ready (photo or record), green = recording */
    private class Shutter(c: android.content.Context) : View(c) {
        var photo = false; var rec = false; private val pa = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); private val glow = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        init { isClickable = true; isFocusable = true; setLayerType(LAYER_TYPE_SOFTWARE, null) }
        private fun rr(g: android.graphics.Canvas, x: Float, y: Float, k: Float, ox: Float, oy: Float) = g.drawRoundRect(ox + x * k, oy + y * k, ox + (x + 46) * k, oy + (y + 34) * k, 7 * k, 7 * k, pa)
        override fun onDraw(g: android.graphics.Canvas) {
            val k = minOf(width / 74f, height / 62f) * (if (isPressed) 0.92f else 1f); val ox = width / 2f - 50 * k; val oy = height / 2f - 50 * k
            val col = if (rec) 0xFF2FBF62.toInt() else 0xFFE53935.toInt()
            // soft gold glow under the logo (drawn once per frame of the button only, not the video)
            glow.shader = android.graphics.RadialGradient(width / 2f, height / 2f + 4 * k, 40 * k, intArrayOf(0x40E6C27A, 0x00E6C27A), null, android.graphics.Shader.TileMode.CLAMP)
            g.drawCircle(width / 2f, height / 2f + 4 * k, 40 * k, glow)
            pa.setShadowLayer(6 * k, 0f, 3 * k, 0x99000000.toInt())
            pa.style = android.graphics.Paint.Style.STROKE; pa.strokeWidth = 4.5f * k; pa.color = 0xFF9FB1CC.toInt(); rr(g, 16f, 22f, k, ox, oy)
            pa.style = android.graphics.Paint.Style.FILL; pa.color = 0xFF171718.toInt(); rr(g, 27f, 33f, k, ox, oy)
            pa.style = android.graphics.Paint.Style.STROKE; pa.color = 0xFFC8C4BB.toInt(); rr(g, 27f, 33f, k, ox, oy)
            pa.style = android.graphics.Paint.Style.FILL; pa.color = col; rr(g, 38f, 44f, k, ox, oy)
            val cx = ox + 61 * k; val cy = oy + 61 * k; pa.color = 0xFF17130B.toInt(); g.drawCircle(cx, cy, 9 * k, pa); pa.color = Color.WHITE
            when { rec -> g.drawRoundRect(cx - 3.6f * k, cy - 3.6f * k, cx + 3.6f * k, cy + 3.6f * k, k, k, pa)
                photo -> { pa.style = android.graphics.Paint.Style.STROKE; pa.strokeWidth = 1.8f * k; g.drawCircle(cx, cy, 5 * k, pa); pa.style = android.graphics.Paint.Style.FILL; g.drawCircle(cx, cy, 2.6f * k, pa) }
                else -> g.drawCircle(cx, cy, 4 * k, pa) }
            pa.clearShadowLayer() }
        override fun drawableStateChanged() { super.drawableStateChanged(); invalidate() }
    }
    private var lastSwitch = 0L
    private var slowN = 0; private val hdrOff = HashSet<String>()
    /* colour match: every 2 s, each camera's grey is compared with the reference camera (the Director's own, or the one chosen) */
    private var cmOn = true; private var cmRef = ""
    private fun colourLoop() {
        if (stopped) return
        srcs.forEach { s -> val tr = s.track; if (tr != null && !s.statOn) { try { tr.addSink(s.stat); s.statOn = true } catch (e: Exception) {} } }
        val ref = srcs.firstOrNull { it.id == cmRef && it.n >= 20 } ?: srcs.firstOrNull { it.track != null && it.n >= 20 }
        srcs.forEach { s -> val nu = s.neu; val rn = ref?.neu
            val target = when { !cmOn || ref == null || s === ref -> floatArrayOf(1f, 1f, 1f); s.n < 20 || nu == null || rn == null -> s.cg.clone(); else -> Colour.gains(rn, ref!!.lum, nu, s.lum) }
            for (k in 0..2) s.cg[k] = s.cg[k] * 0.7f + target[k] * 0.3f }
        prog.cgMain = mainSrc?.cg?.clone() ?: floatArrayOf(1f, 1f, 1f); prog.cgSec = secSrc?.cg?.clone() ?: floatArrayOf(1f, 1f, 1f)
        prog.cgX = Array(4) { k -> xSrc[k]?.cg?.clone() ?: floatArrayOf(1f, 1f, 1f) }
        main.postDelayed({ colourLoop() }, 2000)
    }
    /* the picture keeps its own shape; the squares show around it */
    /* full screen: the picture fills the screen, only the big button (and a small ✕) stay */
    private var full = false; private var fullBtn: View? = null; private var fullX: View? = null
    private val fullBack = object : androidx.activity.OnBackPressedCallback(false) { override fun handleOnBackPressed() { setFull(false) } }
    private fun setFull(on: Boolean) {
        if (on == full) return; full = on; fullBack.isEnabled = on
        val st = stageV as FrameLayout
        if (on) {
            listOfNotNull(topV, stageV, tilesV, rowV, tabV).forEach { (it.parent as? android.view.ViewGroup)?.removeView(it) }
            rootV.removeAllViews(); rootV.addView(st, LinearLayout.LayoutParams(-1, -1)); bandL = 0; bandR = 0; bandB = 0
            listOfNotNull(chipsV, fpsTx, flipV, fullBtn, if (::phThumb.isInitialized) phThumb else null, flashB, zoomPill, phBtnV).forEach { it.visibility = View.GONE }
            (shutter.parent as? android.view.ViewGroup)?.removeView(shutter)
            st.addView(shutter, FrameLayout.LayoutParams(Ui.px(this, 88), Ui.px(this, 88), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = Ui.px(this@DirectorActivity, 28) })
            val x = Ui.label(this, "✕", 18f, Color.WHITE, true); x.gravity = Gravity.CENTER; x.background = Ui.round(0x88000000.toInt(), Ui.dp(this, 99f)); x.setOnClickListener { setFull(false) }
            st.addView(x, FrameLayout.LayoutParams(Ui.px(this, 42), Ui.px(this, 42), Gravity.TOP or Gravity.END).apply { topMargin = Ui.px(this@DirectorActivity, 14); rightMargin = Ui.px(this@DirectorActivity, 14) }); fullX = x
            // Visual style stays at hand in full screen
            val vs = android.widget.ImageView(this); vs.setImageResource(R.drawable.ic_palette); vs.setColorFilter(Color.WHITE); val pd = Ui.px(this, 11); vs.setPadding(pd, pd, pd, pd)
            vs.background = Ui.round(0x88000000.toInt(), Ui.dp(this, 99f)); vs.setOnClickListener { styleSheet() }
            st.addView(vs, FrameLayout.LayoutParams(Ui.px(this, 52), Ui.px(this, 52), Gravity.BOTTOM or Gravity.START).apply { leftMargin = Ui.px(this@DirectorActivity, 28); bottomMargin = Ui.px(this@DirectorActivity, 46) }); fullVs = vs
            // Photo mode: ⚡ Fast / HDR switch, bottom right
            phBtnV?.let { pb -> val q = Ui.label(this, pb.text.toString(), 14f, Color.WHITE, true); q.gravity = Gravity.CENTER
                q.background = Ui.round(0x88000000.toInt(), Ui.dp(this, 99f)); q.setPadding(Ui.px(this, 14), 0, Ui.px(this, 14), 0)
                q.setOnClickListener { pb.performClick(); q.text = pb.text }
                q.visibility = if (shootPhoto) View.VISIBLE else View.GONE
                st.addView(q, FrameLayout.LayoutParams(-2, Ui.px(this, 46), Gravity.BOTTOM or Gravity.END).apply { rightMargin = Ui.px(this@DirectorActivity, 24); bottomMargin = Ui.px(this@DirectorActivity, 48) }); fullQ = q }
            if (android.os.Build.VERSION.SDK_INT >= 30) window.insetsController?.let { it.hide(android.view.WindowInsets.Type.systemBars()); it.systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE }
            else @Suppress("DEPRECATION") { window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY }
            placeFull()
        } else {
            fullX?.let { st.removeView(it) }; fullX = null; fullVs?.let { st.removeView(it) }; fullVs = null; fullQ?.let { st.removeView(it) }; fullQ = null
            (shutter.parent as? android.view.ViewGroup)?.removeView(shutter)
            barV?.addView(shutter, FrameLayout.LayoutParams(Ui.px(this, 88), Ui.px(this, 88), Gravity.CENTER))
            listOfNotNull(chipsV, fpsTx, flipV, fullBtn, if (::phThumb.isInitialized) phThumb else null).forEach { it.visibility = View.VISIBLE }
            if (android.os.Build.VERSION.SDK_INT >= 30) window.insetsController?.show(android.view.WindowInsets.Type.systemBars()) else @Suppress("DEPRECATION") { window.decorView.systemUiVisibility = 0 }
            arrangeNow()
        }
    }
    private var fullVs: View? = null; private var fullQ: View? = null
    /* full screen buttons: sideways = all in one column on the right (picture moves left); upright = along the bottom */
    private fun placeFull() {
        if (!full) return
        val land = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        fun lp(v: View?, f: (FrameLayout.LayoutParams) -> Unit) { v ?: return; val l = v.layoutParams as? FrameLayout.LayoutParams ?: return; l.leftMargin = 0; l.rightMargin = 0; l.topMargin = 0; l.bottomMargin = 0; f(l); v.layoutParams = l }
        val px = { n: Int -> Ui.px(this, n) }
        if (land) {
            bandL = 0; bandR = px(116); bandB = 0
            lp(shutter) { it.gravity = Gravity.CENTER_VERTICAL or Gravity.END; it.rightMargin = px(14) }
            lp(fullVs) { it.gravity = Gravity.BOTTOM or Gravity.END; it.rightMargin = px(32); it.bottomMargin = px(18) }
            lp(fullQ) { it.gravity = Gravity.TOP or Gravity.END; it.rightMargin = px(14); it.topMargin = px(68) }
        } else {
            bandL = 0; bandR = 0; bandB = 0
            lp(shutter) { it.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; it.bottomMargin = px(28) }
            lp(fullVs) { it.gravity = Gravity.BOTTOM or Gravity.START; it.leftMargin = px(28); it.bottomMargin = px(46) }
            lp(fullQ) { it.gravity = Gravity.BOTTOM or Gravity.END; it.rightMargin = px(24); it.bottomMargin = px(48) }
        }
        main.post { fitSv() }
    }
    private var bandL = 0; private var bandR = 0; private var bandB = 0   // sideways: room kept for the buttons
    private fun fitSv() { val sv = mainSv ?: return; val st = sv.parent as? View ?: return; val sw = st.width - bandL - bandR; val sh = st.height - bandB; if (sw <= 0 || sh <= 0) return
        val tn = prog.pvRot == 90 || prog.pvRot == 270; val aw = if (tn) H else W; val ah = if (tn) W else H
        var w = sw; var h = w * ah / aw; if (h > sh) { h = sh; w = h * aw / ah }
        val lm = bandL + (sw - w) / 2; val tm = (sh - h) / 2
        val lp = sv.layoutParams as FrameLayout.LayoutParams; if (lp.width != w || lp.height != h || lp.leftMargin != lm || lp.topMargin != tm) { lp.width = w; lp.height = h; lp.gravity = Gravity.TOP or Gravity.START; lp.leftMargin = lm; lp.topMargin = tm; sv.layoutParams = lp } }
    private fun fpsLoop() {
        if (::turn.isInitialized && !turn.screen) phoneTurn()   // after front/back flips or a recording ends
        fitSv()
        fpsTx.text = "${prog.fps} fps"
        // the phone's own HDR (backlight fix) can slow some phones: after 5 s under 24 fps, turn it off for that camera
        mainSrc?.let { m -> if (blOn && prog.fps in 1..23 && m.id !in hdrOff) { slowN++; if (slowN >= 5) { slowN = 0; hdrOff.add(m.id)
            if (m.local) cam?.let { c -> Focus.hdrBlock = true; Focus.light(c.capturer, c.front, Focus.torch, Focus.ev) } else m.data?.send(mapOf("t" to "cc", "op" to "hdrOff")) } } else slowN = 0 }
        val n = sp.getInt("auto", 0)
        if (n == -2 && !voiceOn) voiceLoop()
        if (::cueChip.isInitialized) { val v = if (srcs.any { !it.local && it.data != null }) View.VISIBLE else View.GONE; if (cueChip.visibility != v && chipsV?.visibility == View.VISIBLE) cueChip.visibility = v }
        // smart: go to the camera where something is happening (most movement), hold each angle at least 4 s
        if (n == -1 && System.currentTimeMillis() - lastSwitch >= 4000L) {
            val l = srcs.filter { it.track != null }; val m = mainSrc
            val best = l.maxByOrNull { it.motion }
            if (best != null && m != null && best !== m && best.motion > 2.5f && best.motion > m.motion * 1.6f) { lastSwitch = System.currentTimeMillis(); setMain(best) }
            else if (l.size >= 2 && m != null && System.currentTimeMillis() - lastSwitch >= 15_000L) {   // nothing moves: change the view now and then
                val o = l.filter { it !== m }.maxByOrNull { it.motion }; if (o != null) { lastSwitch = System.currentTimeMillis(); setMain(o) } }
        }
        if (n > 0 && System.currentTimeMillis() - lastSwitch >= n * 1000L) {
            val l = srcs.filter { it.track != null }
            if (l.size >= 2) { val i = l.indexOf(mainSrc); lastSwitch = System.currentTimeMillis(); setMain(l[(i + 1) % l.size]) }
        }
        main.postDelayed({ if (!stopped) fpsLoop() }, 1000)
    }
    /* Photo mode: no video steadying, so the screen shows exactly what the photo will hold (steadying crops the edges) */
    private fun applyEis() { val v = !shootPhoto; Focus.eis = v
        cam?.let { c -> Focus.light(c.capturer, c.front, Focus.torch, Focus.ev)
            // Photo mode: keep a full-size photo output ready (instant sharp photos); Video mode: video only, as before
            if (shootPhoto && enc == null && sp.getBoolean("zsl", true)) Zsl.on(c.capturer, c.front) else Zsl.off(c.capturer, c.front) }
        srcs.filter { !it.local }.forEach { it.data?.send(mapOf("t" to "cc", "op" to "eis", "v" to v)) } }
    private fun sendFmt() { srcs.forEach { it.data?.send(mapOf("t" to "fmt", "v" to if (land) "l" else "p")) }; refreshOverlay() }
    private lateinit var cueChip: TextView
    private fun paintChips() { if (::cueChip.isInitialized) cueChip.visibility = if (srcs.any { !it.local && it.data != null }) View.VISIBLE else View.GONE; srcChip.text = mainSrc?.name ?: t("Director phone", "Telefon Pengarah"); lookChip.text = (if (blOn) "🌗 " else "") + (if (autoLook) "Auto · " else "") + lookName(look) }

    /* Auto style: every 1.5 s look at the scene (dark place, food, faces, white product); change only after it is the same 3 times, and slowly */
    private var autoLook = false; private var autoVote = ""; private var autoN = 0
    /* auto framing: zoom in a little (1.3×) and slowly follow the movement on the main camera */
    private var afOn = false; private var afX = 0f; private var afY = 0f; private var afZ = 1f
    private val afTick: Runnable = object : Runnable { override fun run() {
        if (isDestroyed) return
        val m = mainSrc; val fresh = m != null && android.os.SystemClock.uptimeMillis() - m.mAt < 3000
        val tx = if (afOn && fresh) m!!.mx - 0.5f else 0f; val ty = if (afOn && fresh) m!!.my - 0.5f else 0f
        afX += (tx - afX) * 0.06f; afY += (ty - afY) * 0.06f; afZ += ((if (afOn && !shootPhoto) 1.3f else 1f) - afZ) * 0.08f   // photo: the whole picture, no auto-framing zoom
        prog.panX = afX; prog.panY = afY; prog.afZoom = afZ
        main.postDelayed(this, 100) } }
    private lateinit var gridV: GridView; private lateinit var histV: HistView; private lateinit var cdTx: TextView
    private fun applyAids() {
        if (!::gridV.isInitialized) return
        prog.zebra = sp.getBoolean("zebra", false); prog.peak = sp.getBoolean("peak", false)
        gridV.visibility = if (sp.getBoolean("grid", false)) View.VISIBLE else View.GONE; gridV.invalidate()
        histV.visibility = if (sp.getBoolean("hist", false)) View.VISIBLE else View.GONE
    }
    /* photo timer: big 3, 2, 1 in the middle, then the photo */
    private fun countdown(n: Int, done: () -> Unit) {
        if (n <= 0) { cdTx.visibility = View.GONE; done(); return }
        cdTx.text = n.toString(); cdTx.visibility = View.VISIBLE; cdTx.alpha = 1f; cdTx.scaleX = 1.4f; cdTx.scaleY = 1.4f
        cdTx.animate().scaleX(1f).scaleY(1f).alpha(0.6f).setDuration(900).start()
        main.postDelayed({ if (!isDestroyed) countdown(n - 1, done) }, 1000)
    }
    private val autoTick: Runnable = object : Runnable { override fun run() {
        if (isDestroyed) return
        val hist = ::histV.isInitialized && histV.visibility == View.VISIBLE
        if ((autoLook || blMode == "auto" || hist) && mainSrc != null) prog.sample { px -> val sc = Looks.scene(px); val bk = Looks.backlit(px); if (hist) histV.update(px); main.post { autoVote(sc); blVote(bk) } }
        main.postDelayed(this, 1500) } }
    /* Backlight fix (off / auto / on): the cameras go one stop darker (and use the phone's own HDR when it has it), the Director lifts the dark parts */
    private var blMode = "off"; private var blOn = false; private var blN = 0; private var blSince = 0L
    private fun blSet(on: Boolean) {
        if (on == blOn) return; blOn = on; blSince = android.os.SystemClock.uptimeMillis(); prog.setBacklight(on)
        srcs.forEach { blSend(it) }; paintChips()
    }
    private fun blSend(s: Src) {
        if (s.local) cam?.let { c -> Focus.backlight(c.capturer, c.front, blOn) }
        else s.data?.send(mapOf("t" to "cc", "op" to "bl", "v" to blOn))
    }
    private fun blVote(b: Int) {
        if (blMode != "auto") return
        if (!blOn) { blN = if (b > 0) blN + 1 else 0; if (blN >= 3) { blN = 0; blSet(true); toast(t("🌗 Backlight fix on (bright light behind)", "🌗 Lawan cahaya dihidupkan (cahaya terang di belakang)")) } }
        else { blN = if (b < 0) blN + 1 else 0; if (blN >= 5 && android.os.SystemClock.uptimeMillis() - blSince > 20_000) { blN = 0; blSet(false) } }
    }
    private fun autoVote(sc: String) {
        if (!autoLook) return
        if (sc == autoVote) autoN++ else { autoVote = sc; autoN = 1 }
        if (autoN >= 3 && sc != look.id) { look = Looks.byId(sc); prog.setLookSmooth(look.f); refreshOverlay(); paintChips() }
    }

    private fun lookName(l: Looks.Look) = if (Ui.ms) l.ms else l.en
    private fun setLookNow(l: Looks.Look) { autoLook = false; val oldEv = look.ev; look = l; sp.edit().putString("look", l.id).apply(); prog.setLook(l.f); refreshOverlay(); paintChips(); if (oldEv != l.ev) applyEv() }
    /* Drama Mode on: short-drama look + straight cuts (old choices kept); off: the old choices come back */
    private fun setDrama(on: Boolean) {
        if (on) {
            sp.edit().putBoolean("drama", true).putString("dramaLook", if (autoLook) "auto" else look.id).putString("dramaTrans", trans).apply()
            Looks.ALL.firstOrNull { it.id == "pendek" }?.let { setLookNow(it) }; trans = "none"; prog.trans = "none"
            toast(t("Drama Mode on · hold the phone sideways for wide 16:9", "Mod Drama hidup · pusing phone melintang untuk 16:9"))
        } else {
            val pl = sp.getString("dramaLook", "std") ?: "std"; val pt = sp.getString("dramaTrans", "auto") ?: "auto"
            sp.edit().putBoolean("drama", false).apply()
            if (pl == "auto") { autoLook = true; autoVote = ""; autoN = 0; sp.edit().putString("look", "auto").apply(); paintChips() }
            else (Looks.ALL.firstOrNull { it.id == pl } ?: Looks.ALL[0]).let { setLookNow(it) }
            trans = pt; prog.trans = pt; toast(t("Drama Mode off", "Mod Drama tutup"))
        }
    }
    private fun needPro(): Boolean { if (Auth.isPro) return false; toast(t("Pro feature", "Ciri Pro")); Nav.open(this, "pro"); return true }

    /* 3-2-1 before recording (Settings) */
    private fun countdown() {
        if (mainSrc?.track == null) { toast(t("No camera yet", "Belum ada kamera")); return }
        if (!sp.getBoolean("count", true)) { startRec(); return }
        recBtn.isEnabled = false; paintShutter(); countTx.visibility = View.VISIBLE
        fun step(n: Int) { if (n == 0) { countTx.visibility = View.GONE; recBtn.isEnabled = true; startRec(); paintShutter(); return }; countTx.text = n.toString(); main.postDelayed({ step(n - 1) }, 1000) }
        step(3)
    }

    /* ---------- the panels (same as the web sheets) ---------- */
    private fun styleSheet() {
        val s = Ui.sheet(this, t("Visual Style", "Gaya Visual")); Ui.seeThrough(s)
        // 🎬 Drama Mode: one tap for the short-drama look + straight cuts; off puts back what was there
        val dramaOn = sp.getBoolean("drama", false)
        s.body.addView(Ui.pill(this, "🎬 " + t("Drama Mode", "Mod Drama") + if (dramaOn) " ✓" else "", dramaOn) {
            if (!dramaOn && needPro()) return@pill
            setDrama(!dramaOn); s.dialog.dismiss(); styleSheet() }, Ui.lp(this, 4))
        s.body.addView(Ui.label(this, "Look", 13f, Ui.SUB, true))
        val pills = ArrayList<Button>()
        // Auto: the app picks the style from the scene by itself
        var autoB: Button? = null
        autoB = Ui.pill(this, t("✨ Auto (picks by scene)", "✨ Auto (ikut suasana)"), autoLook) {
            if (!Auth.isPro) { needPro(); return@pill }
            autoLook = true; autoVote = ""; autoN = 0; sp.edit().putString("look", "auto").apply(); paintChips()
            autoB?.let { Ui.setPill(this, it, true) }; pills.forEach { p -> Ui.setPill(this, p, false) }
            toast(t("Auto: the style follows the scene (night, food, faces, products)", "Auto: gaya ikut suasana (malam, makanan, muka, produk)"))
        }
        s.body.addView(autoB, Ui.lp(this, 4))
        val order = ArrayList<Looks.Look>()
        for (g in Looks.GROUPS + Triple("…", "…", Looks.ALL.map { it.id }.filter { id -> Looks.GROUPS.none { id in it.third } })) {
          val ls = g.third.mapNotNull { id -> Looks.ALL.firstOrNull { it.id == id } }; if (ls.isEmpty()) continue
          s.body.addView(Ui.label(this, if (Ui.ms) g.second else g.first, 12f, Ui.SUB, true), Ui.lp(this, 6))
          val grid = android.widget.GridLayout(this); grid.columnCount = 3
          ls.forEachIndexed { i, l ->
            order.add(l)
            val b = Ui.pill(this, lookName(l), l === look && !autoLook) {
                if (l.id !in Looks.BASIC && !Auth.isPro) { needPro(); return@pill }
                autoLook = false; autoB?.let { Ui.setPill(this, it, false) }
                val oldEv = look.ev; look = l; sp.edit().putString("look", l.id).apply(); prog.setLook(l.f); refreshOverlay(); paintChips(); if (oldEv != l.ev) applyEv()
                pills.forEachIndexed { j, p -> Ui.setPill(this, p, order[j] === look) }
            }
            b.maxLines = 1; b.textSize = 14f; b.setAutoSizeTextTypeUniformWithConfiguration(9, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP)   // long names shrink to one line
            pills.add(b)
            val p = android.widget.GridLayout.LayoutParams(android.widget.GridLayout.spec(i / 3), android.widget.GridLayout.spec(i % 3, 1f)); p.width = 0; p.setMargins(4, 6, 4, 6)
            grid.addView(b, p)
          }
          s.body.addView(grid)
        }
        s.body.addView(Ui.section(this, "🌗 " + t("Backlight fix", "Lawan cahaya")))
        val blRow = LinearLayout(this); blRow.orientation = LinearLayout.HORIZONTAL; val blb = ArrayList<Button>()
        for ((id, name) in listOf("off" to t("Off", "Tutup"), "auto" to "Auto", "on" to t("On", "Buka"))) {
            val b = Ui.pill(this, name, blMode == id) { blMode = id; sp.edit().putString("bl", id).apply(); blN = 0; blSet(id == "on"); blb.forEachIndexed { j, p -> Ui.setPill(this, p, listOf("off", "auto", "on")[j] == blMode) } }
            blb.add(b); blRow.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(4, 6, 4, 6) }) }
        s.body.addView(blRow)
        // shooting aids: on this screen only, never in the recording
        s.body.addView(Ui.section(this, "🛠 " + t("Shooting aids", "Alat bantu")))
        val aid = Flow(this, Ui.px(this, 6))
        for ((k, nm) in listOf("zebra" to "🦓 Zebra", "peak" to "🎯 " + t("Focus edges", "Tepi fokus"), "hist" to "📊 Histogram", "grid" to "▦ Grid")) {
            var on = sp.getBoolean(k, false); lateinit var b: Button
            b = Ui.pill(this, nm, on) { on = !on; sp.edit().putBoolean(k, on).apply(); Ui.setPill(this, b, on); applyAids() }; aid.addView(b) }
        s.body.addView(aid, Ui.lp(this, 6))
        s.body.addView(Ui.section(this, "🎥 " + t("Auto framing", "Bingkai automatik")))
        val afr = LinearLayout(this); afr.orientation = LinearLayout.HORIZONTAL; val afb = ArrayList<Button>()
        for (on in listOf(false, true)) { val b = Ui.pill(this, if (on) t("On", "Buka") else t("Off", "Tutup"), afOn == on) { afOn = on; sp.edit().putBoolean("autoframe", on).apply(); afb.forEachIndexed { q, x -> Ui.setPill(this, x, (q == 1) == on) } }
            afb.add(b); afr.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(4, 6, 4, 6) }) }
        s.body.addView(afr)
        s.body.addView(Ui.section(this, "⏱ " + t("Photo timer", "Pemasa gambar")))
        val tmr = LinearLayout(this); tmr.orientation = LinearLayout.HORIZONTAL; val tb2 = ArrayList<Button>()
        for (n in listOf(0, 3, 10)) { val b = Ui.pill(this, if (n == 0) t("Off", "Tutup") else "${n}s", sp.getInt("ptimer", 0) == n) { sp.edit().putInt("ptimer", n).apply(); tb2.forEachIndexed { q, x -> Ui.setPill(this, x, listOf(0, 3, 10)[q] == n) } }
            tb2.add(b); tmr.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(4, 6, 4, 6) }) }
        s.body.addView(tmr)
        // colour match: all cameras look like the same camera (white stays white when the angle changes)
        s.body.addView(Ui.section(this, "🎨 " + t("Match camera colours", "Padankan warna kamera")))
        val cr = LinearLayout(this); cr.orientation = LinearLayout.HORIZONTAL; val cb = ArrayList<Button>()
        for (on in listOf(false, true)) { val b = Ui.pill(this, if (on) t("On", "Buka") else t("Off", "Tutup"), cmOn == on) { cmOn = on; sp.edit().putBoolean("cm", on).apply(); cb.forEachIndexed { j, p -> Ui.setPill(this, p, (j == 1) == on) } }
            cb.add(b); cr.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(4, 6, 4, 6) }) }
        s.body.addView(cr)
        val layHead = Ui.section(this, t("Layout", "Susun atur")); s.body.addView(layHead)
        val lay = Flow(this, Ui.px(this, 6))
        val lb = ArrayList<Button>()
        // two cameras at once: top/bottom, side by side, big & small, corner, reaction
        val lays = listOf("full" to t("Full", "Penuh"), "split" to "⬒ " + t("Top & bottom", "Atas & bawah"), "side" to "◧ " + t("Side by side", "Kiri & kanan"),
            "big" to "▭ " + t("Big & small", "Besar & kecil"), "pip" to t("Small frame", "Bingkai kecil"), "corner" to "◳ " + t("Corner", "Penjuru"), "react" to "◰ " + t("Reaction", "Reaksi"),
            "g3" to "☰ " + t("3 cameras", "3 kamera"), "g4" to "⊞ " + t("4 cameras", "4 kamera"), "b13" to "⬓ " + t("1 big + 3", "1 besar + 3"), "g6" to "▦ " + t("6 cameras", "6 kamera"))
        for ((id, name) in lays) {
            val b = Ui.pill(this, name, layout == id) {
                if (id != "full" && !Auth.isPro) { needPro(); return@pill }
                if (id != "full" && srcs.count { it.track != null } < 2) { toast(t("Needs 2 cameras. Connect another phone.", "Perlu 2 kamera. Sambung telefon lain.")); return@pill }
                layout = id; prog.layout = id; pickSecond(); lb.forEachIndexed { j, p -> Ui.setPill(this, p, lays[j].first == layout) }
            }
            lb.add(b); lay.addView(b)
        }
        s.body.addView(lay, Ui.lp(this, 6))
        if (navMode == "cam") { layHead.visibility = View.GONE; lay.visibility = View.GONE }   // layouts are for video only
        s.dialog.show()
    }

    private fun settingsSheet() {
        val camTab = navMode == "cam"
        val s = Ui.sheet(this, if (camTab) t("Settings", "Tetapan") else t("Recording settings", "Tetapan Rakaman"), t("Save settings", "Simpan Tetapan") to { refreshOverlay(); paintChips() })
        val b = s.body
        val hide = ArrayList<IntRange>()   // video-only parts, hidden on the Camera tab
        if (!camTab) {   // use this phone as an extra camera for another Director
            val cb = LinearLayout(this); cb.orientation = LinearLayout.VERTICAL; cb.setPadding(Ui.px(this, 14), Ui.px(this, 12), Ui.px(this, 14), Ui.px(this, 12))
            cb.background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = Ui.dp(this@DirectorActivity, 14f); setColor(0x14C8A45C); setStroke(Ui.px(this@DirectorActivity, 1), Ui.GOLD, Ui.dp(this@DirectorActivity, 6f), Ui.dp(this@DirectorActivity, 4f)) }
            cb.addView(Ui.label(this, "📱 " + t("Be an extra camera", "Jadi kamera tambahan"), 15f, Ui.GOLD2, true))
            cb.addView(Ui.label(this, t("Use this phone as a camera for another Director", "Guna phone ini sebagai kamera untuk Director lain"), 12f, Ui.SUB))
            cb.setOnClickListener { if (enc != null) { toast(t("Stop recording first", "Tamatkan rakaman dahulu")); return@setOnClickListener }; s.dialog.dismiss(); startActivity(Intent(this, CameraActivity::class.java)) }
            b.addView(cb, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.px(this@DirectorActivity, 12) })
        }
        // video shape follows the phone: upright = 9:16, sideways = 16:9 (no setting needed)
        b.addView(Ui.label(this, t("Quality", "Kualiti"), 13f, Ui.SUB, true))
        val qr = LinearLayout(this); qr.orientation = LinearLayout.HORIZONTAL
        lateinit var q7: Button; lateinit var q10: Button
        q7 = Ui.pill(this, "720p", !brand.hd) { if (enc == null) { brand.hd = false; prog.resize(W, H); Ui.setPill(this, q7, true); Ui.setPill(this, q10, false) } }
        q10 = Ui.pill(this, "1080p", brand.hd) { if (enc != null) return@pill; if (!Auth.isPro) { needPro(); return@pill }; brand.hd = true; prog.resize(W, H); Ui.setPill(this, q7, false); Ui.setPill(this, q10, true) }
        qr.addView(q7, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = 6 }); qr.addView(q10, LinearLayout.LayoutParams(0, -2, 1f))
        b.addView(qr, Ui.lp(this, 6))
        // file size: about how much 10 minutes takes
        b.addView(Ui.label(this, t("File size", "Saiz fail"), 13f, Ui.SUB, true), Ui.lp(this, 12))
        val fr0 = LinearLayout(this); fr0.orientation = LinearLayout.HORIZONTAL; val fb0 = ArrayList<Button>(); val fsHint = Ui.hint(this, "")
        fun fsText() { val hd = brand.hd; val mb = (if (hd) intArrayOf(5, 8, 14) else intArrayOf(3, 5, 8))[sp.getInt("fsize", 1)] * 600 / 8 + 10
            fsHint.text = t("10 minutes ≈ $mb MB", "10 minit ≈ $mb MB") }
        listOf(t("Small", "Kecil"), t("Normal", "Sederhana"), t("High", "Tinggi")).forEachIndexed { k, nm ->
            val pb = Ui.pill(this, nm, sp.getInt("fsize", 1) == k) { if (enc != null) return@pill; sp.edit().putInt("fsize", k).apply(); fb0.forEachIndexed { j, x -> Ui.setPill(this, x, j == k) }; fsText() }
            fb0.add(pb); fr0.addView(pb, LinearLayout.LayoutParams(0, -2, 1f).apply { if (k < 2) rightMargin = 6 }) }
        b.addView(fr0, Ui.lp(this, 6)); b.addView(fsHint); fsText()
        val h1 = b.childCount
        b.addView(Ui.label(this, t("Title (optional)", "Tajuk (pilihan)"), 13f, Ui.SUB, true), Ui.lp(this, 12))
        val ti = Ui.input(this, t("e.g. Nasi Lemak Sambal Sotong", "cth: Nasi Lemak Sambal Sotong"), brand.title); multi(ti); b.addView(ti, Ui.lp(this, 6))
        hide.add(h1 until b.childCount)
        b.addView(Ui.hr(this))
        // brand + when to show, kept as 6 styles: tap a style to use it, "Edit" to change it
        b.addView(Ui.section(this, t("Brand styles", "Gaya Jenama")))
        val sf = Flow(this, Ui.px(this, 6)); val sbs = ArrayList<Button>()
        val editB = Ui.btn(this, "", true) { brandSheet() }
        fun paintSlots() { val c = sp.getInt("brandSlot", 1); sbs.forEachIndexed { j, q -> Ui.setPill(this, q, j + 1 == c) }; editB.text = "✎ " + t("Edit style ", "Ubah Gaya ") + c }
        for (n in 1..6) { val pb = Ui.pill(this, t("Style ", "Gaya ") + n, false) { switchSlot(n); paintSlots() }; pb.textSize = 13f; sbs.add(pb); sf.addView(pb) }
        b.addView(sf, Ui.lp(this, 6)); b.addView(editB, Ui.lp(this, 8)); paintSlots()
        slotPaint = { paintSlots() }
        b.addView(Ui.hr(this))
        b.addView(Ui.check(this, t("Turn the screen with the phone", "Skrin ikut putaran telefon"), sp.getBoolean("followTurn", false)) { v -> sp.edit().putBoolean("followTurn", v).apply(); turn.screen = v; turn.apply(); if (v) { Rtc.extraRot = 0; prog.pvRot = 0; listOfNotNull(flipV, shutter).forEach { it.rotation = 0f } }; phoneTurn() })
        b.addView(Ui.check(this, t("Use this phone's camera", "Guna kamera telefon ini"), sp.getBoolean("selfCam", true)) { v -> sp.edit().putBoolean("selfCam", v).apply(); toast(t("Applies next time you open the Director", "Berkuat kuasa bila buka Pengarah semula")) })
        val h2 = b.childCount
        b.addView(Ui.check(this, t("3s countdown", "Kiraan 3 saat"), sp.getBoolean("count", true)) { v -> sp.edit().putBoolean("count", v).apply() })
        val h3 = b.childCount
        b.addView(Ui.label(this, t("Auto-switch angles", "Tukar sudut automatik"), 13f, Ui.SUB, true), Ui.lp(this, 12))
        fun demo(m: String) = DemoView(this).also { it.mode = m; b.addView(it, LinearLayout.LayoutParams(-1, Ui.px(this, 110)).apply { topMargin = Ui.px(this@DirectorActivity, 6) }) }
        val dAuto = demo("auto"); dAuto.auto = sp.getInt("auto", 0).let { if (it < 0) 6 else it }
        val ar = LinearLayout(this); ar.orientation = LinearLayout.HORIZONTAL; val ap = ArrayList<Button>()
        for (n in listOf(0, -1, -2, 5, 10, 15)) { val pb = Ui.pill(this, when (n) { 0 -> t("Off", "Tutup"); -1 -> t("Smart", "Pintar"); -2 -> "🎙 " + t("Voice", "Suara"); else -> "${n}s" }, sp.getInt("auto", 0) == n) {
                if ((n > 0 || n == -2) && !Auth.isPro) { needPro(); return@pill }
                if (n == -2) toast(t("Switches to whoever is talking (each camera phone's mic)", "Tukar ke orang yang bercakap (mic setiap telefon kamera)"))
                sp.edit().putInt("auto", n).apply(); dAuto.auto = maxOf(n, 0).let { if (n < 0) 6 else it }; ap.forEachIndexed { j, q -> Ui.setPill(this, q, listOf(0, -1, -2, 5, 10, 15)[j] == n) }; lastSwitch = System.currentTimeMillis(); if (n == -2) voiceLoop() }
            pb.maxLines = 1; pb.setPadding(0, pb.paddingTop, 0, pb.paddingBottom)
            pb.setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP)   // one line, same height as the others
            ap.add(pb); ar.addView(pb, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = 6 }) }
        b.addView(ar, Ui.lp(this, 6))
        b.addView(Ui.label(this, "⏱ " + t("Timelapse (1 picture every…)", "Timelapse (1 gambar setiap…)"), 13f, Ui.SUB, true), Ui.lp(this, 12))
        val lr = LinearLayout(this); lr.orientation = LinearLayout.HORIZONTAL; val lb = ArrayList<Button>(); val lv = listOf(0, 1, 2, 5)
        for (n in lv) { val pb = Ui.pill(this, if (n == 0) t("Off", "Tutup") else "${n}s", sp.getInt("lapse", 0) == n) {
                if (n > 0 && needPro()) return@pill
                sp.edit().putInt("lapse", n).apply(); lb.forEachIndexed { j, q -> Ui.setPill(this, q, lv[j] == n) }
                if (n > 0) toast(t("Timelapse on · no sound · 30 min → about ${30 * 60 / n / 30}s", "Timelapse hidup · tiada bunyi · 30 min → lebih kurang ${30 * 60 / n / 30}s")) }
            lb.add(pb); lr.addView(pb, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = 6 }) }
        b.addView(lr, Ui.lp(this, 6))
        b.addView(Ui.label(this, t("Switch effect", "Kesan tukar"), 13f, Ui.SUB, true), Ui.lp(this, 12))
        // same switch effects as the editor
        val tr = Flow(this, Ui.px(this, 6)); val tb = ArrayList<Button>(); val tIds = listOf("auto", "autos", "custom", "none") + JoinFx.ALL
        fun cur() = if (trans == "cut") "none" else trans
        fun trN(k: String) = JoinFx.name(k) ?: Fx.transName(k)
        val dTr = demo("trans"); dTr.trans = if (cur() == "custom") "auto" else cur()
        // Custom: each video part (1–10) gets its own start effect and end
        val cBox = LinearLayout(this); cBox.orientation = LinearLayout.VERTICAL
        fun paintCustom() {
            cBox.removeAllViews(); cBox.visibility = if (cur() == "custom") View.VISIBLE else View.GONE
            if (cur() != "custom") return
            val l = tcList(); val ends = listOf("none" to t("None", "Tiada"), "black" to t("Black", "Hitam"), "white" to t("White", "Putih"))
            val starts = listOf("none") + JoinFx.ALL
            for (n in 0 until 10) {
                val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL; row.gravity = Gravity.CENTER_VERTICAL
                row.addView(Ui.label(this, "Vid ${n + 1}", 13f, Ui.TEXT, true), LinearLayout.LayoutParams(Ui.px(this, 52), -2))
                val sb = Ui.pill(this, "▶ " + (if (l[n * 2] == "none") t("None", "Tiada") else trN(l[n * 2])), false) {
                    AlertDialog.Builder(this).setTitle("Vid ${n + 1} · " + t("Start", "Mula"))
                        .setItems(starts.map { if (it == "none") t("None", "Tiada") else trN(it) }.toTypedArray()) { _, k -> l[n * 2] = starts[k]; sp.edit().putString("tc", l.joinToString(",")).apply(); paintCustom() }.show() }
                val eb = Ui.pill(this, "⏹ " + (ends.firstOrNull { it.first == l[n * 2 + 1] }?.second ?: t("Black", "Hitam")), false) {
                    AlertDialog.Builder(this).setTitle("Vid ${n + 1} · " + t("End", "Tamat"))
                        .setItems(ends.map { it.second }.toTypedArray()) { _, k -> l[n * 2 + 1] = ends[k].first; sp.edit().putString("tc", l.joinToString(",")).apply(); paintCustom() }.show() }
                sb.textSize = 12f; eb.textSize = 12f; sb.maxLines = 1; eb.maxLines = 1
                row.addView(sb, LinearLayout.LayoutParams(0, -2, 1.4f).apply { rightMargin = 6 }); row.addView(eb, LinearLayout.LayoutParams(0, -2, 1f))
                cBox.addView(row, Ui.lp(this, 4))
            }
        }
        for (id in tIds) {
            val pb = Ui.pill(this, when (id) { "auto" -> "🎲 Auto Standard"; "autos" -> "✨ Auto Stylist"; "custom" -> "✏️ " + t("Custom", "Pilih sendiri"); else -> trN(id) }, cur() == id) { trans = id; prog.trans = id; dTr.trans = if (id == "custom") "auto" else id; tb.forEachIndexed { j, q -> Ui.setPill(this, q, tIds[j] == cur()) }; paintCustom() }
            pb.textSize = 12f; tb.add(pb); tr.addView(pb) }
        b.addView(tr, Ui.lp(this, 6))
        b.addView(cBox, Ui.lp(this, 6)); paintCustom()
        // fade at the start and end of each recording (also each Continue / Resume)
        b.addView(Ui.label(this, t("Recording fade", "Pudar rakaman"), 13f, Ui.SUB, true), Ui.lp(this, 12))
        val dFade = demo("fade"); dFade.fi = recFi(); dFade.fo = recFo()
        val fr = Flow(this, Ui.px(this, 6)); val fbs = ArrayList<Button>()
        val fadeRows = LinearLayout(this); fadeRows.orientation = LinearLayout.VERTICAL
        fun fmode() = when { recFi() > 0 && recFo() > 0 -> "both"; recFi() > 0 -> "in"; recFo() > 0 -> "out"; else -> "none" }
        val ids = listOf("none", "in", "out", "both")
        fun secRow(label: String, key: String): View { val r = LinearLayout(this); r.gravity = Gravity.CENTER_VERTICAL
            r.addView(Ui.label(this, label, 13f, Ui.SUB, true), LinearLayout.LayoutParams(Ui.px(this, 110), -2))
            val cur = sp.getFloat(key, 0f).takeIf { it > 0 } ?: 1f; val vt = Ui.label(this, String.format(Locale.US, "%.1fs", cur), 13f, Ui.TEXT, true)
            val sb = SeekBar(this); sb.max = 28; sb.progress = ((cur - 0.2f) * 10).toInt().coerceIn(0, 28); sb.progressTintList = android.content.res.ColorStateList.valueOf(Ui.GOLD); sb.thumbTintList = android.content.res.ColorStateList.valueOf(Ui.GOLD)
            sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(x: SeekBar?, p: Int, u: Boolean) { if (!u) return; val v = 0.2f + p / 10f; vt.text = String.format(Locale.US, "%.1fs", v); if (sp.getFloat(key, 0f) > 0) sp.edit().putFloat(key, v).apply() }
                override fun onStartTrackingTouch(x: SeekBar?) {}; override fun onStopTrackingTouch(x: SeekBar?) {} })
            r.addView(sb, LinearLayout.LayoutParams(0, -2, 1f)); r.addView(vt, LinearLayout.LayoutParams(Ui.px(this, 48), -2)); r.tag = sb; return r }
        val inR = secRow(t("Fade in", "Pudar masuk"), "recFi"); val outR = secRow(t("Fade out", "Pudar keluar"), "recFo")
        fun paintF() { val m = fmode(); dFade.fi = recFi(); dFade.fo = recFo(); fbs.forEachIndexed { j, q -> Ui.setPill(this, q, ids[j] == m) }; inR.visibility = if (recFi() > 0) View.VISIBLE else View.GONE; outR.visibility = if (recFo() > 0) View.VISIBLE else View.GONE }
        for ((j, l) in listOf(t("None", "Tiada"), t("Start", "Awal"), t("End", "Akhir"), t("Both", "Kedua")).withIndex()) {
            val pb = Ui.pill(this, l, false) { val wantIn = ids[j] == "in" || ids[j] == "both"; val wantOut = ids[j] == "out" || ids[j] == "both"
                fun v(r: View) = 0.2f + (r.tag as SeekBar).progress / 10f
                sp.edit().putFloat("recFi", if (wantIn) v(inR) else 0f).putFloat("recFo", if (wantOut) v(outR) else 0f).apply(); paintF() }
            pb.textSize = 12f; fbs.add(pb); fr.addView(pb) }
        b.addView(fr, Ui.lp(this, 4)); fadeRows.addView(inR, Ui.lp(this, 6)); fadeRows.addView(outR, Ui.lp(this, 4)); b.addView(fadeRows); paintF()
        b.addView(Ui.check(this, t("Noise filter", "Penapis bunyi"), sp.getBoolean("noise", false)) { v -> sp.edit().putBoolean("noise", v).apply() }, Ui.lp(this, 8))
        hide.add(h2 until h2 + 1); hide.add(h3 until b.childCount)
        if (camTab) hide.forEach { r -> r.forEach { k -> b.getChildAt(k)?.visibility = View.GONE } }
        ti.addTextChangedListener(watch { brand.title = it; brand.refreshText(); refreshOverlay() })
        s.dialog.setOnDismissListener { refreshOverlay(); paintChips(); logoView = null }
        s.dialog.show()
    }
    /* ---------- brand styles (6 saved sets of brand + when to show) ---------- */
    private var slotPaint: (() -> Unit)? = null
    private var mainSv: SurfaceView? = null
    private val SLOT_S = listOf("price", "phone", "ovStyle", "ovColor", "ovFont", "logoPos", "shop", "desc", "menu", "loc", "hrs", "tags") + listOf("logo", "title", "price", "phone").map { "vis_$it" }
    private val SLOT_B = listOf("brand", "logoBg"); private val SLOT_I = listOf("logo", "title", "price", "phone").flatMap { listOf("dur_$it", "every_$it") }
    private fun saveSlot(n: Int) {
        val j = org.json.JSONObject(); val all = sp.all
        (SLOT_S + SLOT_B + SLOT_I + FreeText.KEYS).forEach { k -> all[k]?.let { j.put(k, it) } }
        sp.edit().putString("slot$n", j.toString()).apply()
        for ((a, b) in listOf("logo.png" to "logo_s$n.png", "logo_orig.png" to "logo_orig_s$n.png")) { val src = File(filesDir, a); val dst = File(filesDir, b); if (src.exists()) src.copyTo(dst, true) else dst.delete() }
    }
    private fun loadSlot(n: Int) {
        val js = sp.getString("slot$n", null) ?: return   // a new style starts as a copy of the current one
        val j = try { org.json.JSONObject(js) } catch (e: Exception) { return }
        val ed = sp.edit()
        (SLOT_S + SLOT_B + SLOT_I).forEach { k -> if (!j.has(k)) ed.remove(k) else when (k) { in SLOT_B -> ed.putBoolean(k, j.getBoolean(k)); in SLOT_I -> ed.putInt(k, j.getInt(k)); else -> ed.putString(k, j.getString(k)) } }
        FreeText.KEYS.forEach { k -> if (!j.has(k)) ed.remove(k) else try { when { k.startsWith("fs") -> ed.putInt(k, j.getInt(k)); k.startsWith("fz") || k == "fbSz" -> ed.putFloat(k, j.getDouble(k).toFloat())
            k == "fbOn" -> ed.putBoolean(k, j.getBoolean(k)); else -> ed.putString(k, j.getString(k)) } } catch (e: Exception) {} }
        ed.apply()
        for ((a, b) in listOf("logo.png" to "logo_s$n.png", "logo_orig.png" to "logo_orig_s$n.png")) { val src = File(filesDir, b); val dst = File(filesDir, a); if (src.exists()) src.copyTo(dst, true) else dst.delete() }
    }
    private fun switchSlot(n: Int) {
        val cur = sp.getInt("brandSlot", 1); if (n == cur) return
        saveSlot(cur); sp.edit().putInt("brandSlot", n).apply(); loadSlot(n)
        brand.loadLogo(); brand.refresh(); visKey = ""; visTick(true); refreshOverlay()
        toast(t("Style ", "Gaya ") + n)
    }
    private fun brandSheet() {
        val n = sp.getInt("brandSlot", 1)
        val s = Ui.sheet(this, t("Style ", "Gaya ") + n, t("Done", "Siap") to { refreshOverlay() })
        val b = s.body
        // the live picture stays on top while the settings scroll below, so every change shows at once
        val outer = (b.parent as View).parent as LinearLayout
        val pv = android.view.SurfaceView(this)
        pv.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(h: SurfaceHolder) {}
            override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) { prog.setPreview(h.surface, w, hh) }
            override fun surfaceDestroyed(h: SurfaceHolder) { mainSv?.let { m -> if (m.holder.surface.isValid) prog.setPreview(m.holder.surface, m.width, m.height) else prog.setPreview(null, 0, 0) } }
        })
        val box = FrameLayout(this); box.setBackgroundColor(android.graphics.Color.BLACK); box.addView(pv, FrameLayout.LayoutParams(-1, -1))
        pv.setOnTouchListener { v, e -> dragFree(v, e) }
        outer.addView(box, 1, LinearLayout.LayoutParams(-1, (resources.displayMetrics.heightPixels * 0.42f).toInt()).apply { topMargin = Ui.px(this@DirectorActivity, 6); bottomMargin = Ui.px(this@DirectorActivity, 6) })
        s.dialog.window?.setLayout(-1, -1); s.dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val full = (resources.displayMetrics.heightPixels * 0.42f).toInt(); val small = (resources.displayMetrics.heightPixels * 0.2f).toInt()
        outer.viewTreeObserver.addOnGlobalLayoutListener {
            val r = android.graphics.Rect(); outer.getWindowVisibleDisplayFrame(r); val kb = resources.displayMetrics.heightPixels - r.bottom > resources.displayMetrics.heightPixels * 0.15f
            val want = if (kb) small else full; val lp = box.layoutParams; if (lp.height != want) { lp.height = want; box.layoutParams = lp } }
        val lr = LinearLayout(this); lr.orientation = LinearLayout.HORIZONTAL; lr.gravity = Gravity.CENTER_VERTICAL
        val lv = android.widget.ImageView(this); logoView = lv; lv.background = Ui.round(0xFF121110.toInt(), Ui.dp(this, 12f), Ui.LINE, 2); lv.setImageBitmap(brand.logo); lv.scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        lr.addView(lv, LinearLayout.LayoutParams(Ui.px(this, 54), Ui.px(this, 54)))
        lr.addView(Ui.btn(this, t("Upload logo", "Muat naik logo")) { if (!needPro()) pickLogo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = 12 })
        lr.addView(Ui.dangerBtn(this, t("Remove", "Buang")) { brand.clearLogo(); lv.setImageBitmap(null); refreshOverlay() }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = 8 })
        b.addView(lr, Ui.lp(this, 6))
        b.addView(Ui.check(this, t("Remove logo background (see-through)", "Buang latar logo (lutsinar)"), brand.removeBg) { v -> brand.removeBg = v; lv.setImageBitmap(brand.logo); refreshOverlay() })
        b.addView(Ui.label(this, t("Price / tagline (optional)", "Harga / slogan (pilihan)"), 13f, Ui.SUB, true), Ui.lp(this, 12))
        val pr = Ui.input(this, t("e.g. RM12.90 or Buy 2 Free 1", "cth: RM12.90 atau Beli 2 Percuma 1"), brand.price); multi(pr); b.addView(pr, Ui.lp(this, 6))
        b.addView(Ui.label(this, t("Phone / contact (optional)", "Telefon / hubungi (pilihan)"), 13f, Ui.SUB, true), Ui.lp(this, 12))
        val ph = Ui.input(this, t("e.g. 012-345 6789 or Order via the bio link", "cth: 012-345 6789 atau Tempah di pautan bio"), brand.phone); multi(ph); b.addView(ph, Ui.lp(this, 6))
        b.addView(Ui.check(this, t("Brand in the video", "Jenama dalam video"), brand.on) { v -> brand.on = v; refreshOverlay() }, Ui.lp(this, 8))
        // each part: always, hidden, or shown for some seconds (once at the start, or again and again)
        b.addView(Ui.label(this, t("When to show", "Bila dipaparkan"), 15f, Ui.TEXT, true), Ui.lp(this, 14))
        for ((k, nm) in listOf("logo" to "Logo", "title" to t("Title", "Tajuk"), "price" to t("Price", "Harga"), "phone" to t("Phone", "Telefon"))) {
            val box = Ui.card(this); box.addView(Ui.label(this, nm, 14f, Ui.GOLD, true))
            val modes = Flow(this, Ui.px(this, 6)); val more = LinearLayout(this); more.orientation = LinearLayout.VERTICAL
            val mb = ArrayList<Button>()
            fun paintMode() { val m = sp.getString("vis_$k", "on"); mb.forEachIndexed { j, q -> Ui.setPill(this, q, listOf("on", "off", "timed")[j] == m) }; more.visibility = if (m == "timed") View.VISIBLE else View.GONE }
            for ((id, l) in listOf("on" to t("Always", "Sentiasa"), "off" to t("Hidden", "Tiada"), "timed" to t("Timed", "Ikut masa"))) {
                val p = Ui.pill(this, l, false) { sp.edit().putString("vis_$k", id).apply(); paintMode(); visTick(true) }; p.textSize = 13f; mb.add(p); modes.addView(p) }
            box.addView(modes, Ui.lp(this, 6))
            val r1 = LinearLayout(this); r1.gravity = Gravity.CENTER_VERTICAL
            r1.addView(Ui.label(this, t("Show", "Papar"), 13f, Ui.SUB, true), LinearLayout.LayoutParams(Ui.px(this, 110), -2))
            val du = Ui.input(this, "5", sp.getInt("dur_$k", 5).toString(), android.text.InputType.TYPE_CLASS_NUMBER); du.addTextChangedListener(watch { v -> sp.edit().putInt("dur_$k", v.toIntOrNull()?.coerceIn(1, 3600) ?: 5).apply() })
            r1.addView(du, LinearLayout.LayoutParams(Ui.px(this, 90), -2)); r1.addView(Ui.label(this, "  " + t("seconds", "saat"), 13f, Ui.SUB))
            more.addView(r1, Ui.lp(this, 8))
            more.addView(Ui.label(this, t("Repeat", "Ulang"), 13f, Ui.SUB, true), Ui.lp(this, 8))
            val reps = Flow(this, Ui.px(this, 6)); val rb = ArrayList<Button>(); val ev = listOf(0, 30, 60, 120, 300)
            fun paintRep() { val e = sp.getInt("every_$k", 0); rb.forEachIndexed { j, q -> Ui.setPill(this, q, ev[j] == e) } }
            for (e in ev) { val p = Ui.pill(this, when (e) { 0 -> t("Once", "Sekali"); 30 -> "30s"; 60 -> "1 min"; 120 -> "2 min"; else -> "5 min" }, false) { sp.edit().putInt("every_$k", e).apply(); paintRep() }
                p.textSize = 12f; rb.add(p); reps.addView(p) }
            more.addView(reps, Ui.lp(this, 4))
            box.addView(more); paintMode(); paintRep()
            b.addView(box, Ui.lp(this, 8))
        }
        b.addView(Ui.hr(this))
        b.addView(Ui.section(this, t("Overlay", "Paparan")))
        val og = android.widget.GridLayout(this); og.columnCount = 2
        val cards = ArrayList<LinearLayout>()
        val shopIn = Ui.input(this, t("e.g. Dapur Mak Long", "cth. Dapur Mak Long"), brand.shop)
        val descIn = Ui.input(this, t("e.g. Fish broth, fresh herbs", "cth. Kuah ikan, ulam segar"), brand.desc)
        val menuIn = Ui.input(this, "Laksam - RM5\nNasi kerabu - RM8", brand.menu, android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE); menuIn.minLines = 3; menuIn.gravity = Gravity.TOP
        val shopL = Ui.label(this, t("Shop name or @account", "Nama kedai atau @akaun"), 13f, Ui.SUB, true); val descL = Ui.label(this, t("Short description", "Penerangan ringkas"), 13f, Ui.SUB, true)
        val menuL = Ui.label(this, t("Menu (name - price, one per line)", "Menu (nama - harga, satu baris)"), 13f, Ui.SUB, true)
        val locIn = Ui.input(this, t("e.g. Opposite the mosque", "cth. Depan masjid"), brand.loc); val locL = Ui.label(this, t("📍 Location", "📍 Lokasi"), 13f, Ui.SUB, true)
        val hrsIn = Ui.input(this, t("e.g. 5pm - 11pm", "cth. 5ptg - 11mlm"), brand.hrs); val hrsL = Ui.label(this, t("🕒 Hours", "🕒 Waktu buka"), 13f, Ui.SUB, true)
        val tagL = Ui.label(this, t("Badges", "Lencana"), 13f, Ui.SUB, true)
        val TAGS = listOf("Halal", "COD", "Delivery", "Pickup", "QR Pay", t("Open now", "Buka sekarang"), t("New", "Baru"))
        val tagRow = android.widget.HorizontalScrollView(this); val tagIn = LinearLayout(this); tagRow.addView(tagIn); tagRow.isHorizontalScrollBarEnabled = false
        TAGS.forEach { tg -> lateinit var pb: Button
            pb = Ui.pill(this, tg, tg in brand.tags.split(",").map { it.trim() }) { val cur = brand.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
                if (tg in cur) cur.remove(tg) else cur.add(tg); brand.tags = cur.joinToString(","); Ui.setPill(this, pb, tg in cur); refreshOverlay() }
            tagIn.addView(pb, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = Ui.px(this@DirectorActivity, 6) }) }
        val freeBox = freeEditor()
        lateinit var fontBtn: Button
        fun showRows() { val st = brand.style
            val shopOn = st in listOf("band", "menu", "minimal", "polaroid", "gold", "panel", "shop")
            for (v in listOf(locL, locIn)) v.visibility = if (st in listOf("stall", "shop", "deliver")) View.VISIBLE else View.GONE
            for (v in listOf(hrsL, hrsIn)) v.visibility = if (st in listOf("stall", "shop")) View.VISIBLE else View.GONE
            for (v in listOf(tagL, tagRow)) v.visibility = if (st == "deliver") View.VISIBLE else View.GONE
            for (v in listOf(shopL, shopIn)) v.visibility = if (shopOn) View.VISIBLE else View.GONE
            for (v in listOf(descL, descIn)) v.visibility = if (st == "panel") View.VISIBLE else View.GONE
            for (v in listOf(menuL, menuIn)) v.visibility = if (st == "menu") View.VISIBLE else View.GONE
            freeBox.visibility = if (st == "free") View.VISIBLE else View.GONE
            cards.forEachIndexed { j, cv -> cv.background = Ui.round(if (Overlay.STYLES[j] == st) 0xFF2A2416.toInt() else 0xFF15140F.toInt(), Ui.dp(this, 12f), if (Overlay.STYLES[j] == st) Ui.GOLD else Ui.LINE, Ui.px(this, if (Overlay.STYLES[j] == st) 2 else 1)) }
            fontBtn.text = (Overlay.FONTS[brand.font.ifEmpty { Overlay.DEF_FONT[st] ?: "bricolage" }]?.let { if (Ui.ms) it.ms else it.en } ?: "") + "  ▾"
            refreshOverlay() }
        Overlay.STYLES.forEachIndexed { k, st ->
            val cv = LinearLayout(this); cv.orientation = LinearLayout.VERTICAL; cv.setPadding(Ui.px(this, 10), Ui.px(this, 8), Ui.px(this, 10), Ui.px(this, 8))
            val nm = Overlay.STYLE_NAMES[st]!!; val ds = Overlay.STYLE_DESC[st]!!
            cv.addView(Ui.label(this, "${k + 1}. " + (if (Ui.ms) nm.second else nm.first), 13f, Ui.TEXT, true)); cv.addView(Ui.label(this, if (Ui.ms) ds.second else ds.first, 11f, Ui.SUB))
            cv.setOnClickListener { if (st != "card" && !Auth.isPro) { needPro(); return@setOnClickListener }; brand.style = st; showRows() }
            cards.add(cv)
            (cv.getChildAt(0) as TextView).maxLines = 1; (cv.getChildAt(1) as TextView).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }
            val gp = android.widget.GridLayout.LayoutParams(android.widget.GridLayout.spec(k / 2), android.widget.GridLayout.spec(k % 2, 1f)); gp.width = 0; gp.height = Ui.px(this, 78); gp.setMargins(4, 5, 4, 5); og.addView(cv, gp)
        }
        b.addView(og, Ui.lp(this, 6))
        b.addView(Ui.label(this, t("Colour", "Warna"), 13f, Ui.SUB, true), Ui.lp(this, 12))
        val sw = LinearLayout(this); sw.orientation = LinearLayout.HORIZONTAL; val sws = ArrayList<View>()
        Overlay.COLORS.keys.forEach { k -> val v = View(this); sws.add(v)
            v.setOnClickListener { if (k != "gold" && !Auth.isPro) { needPro(); return@setOnClickListener }; brand.col = k; sws.forEachIndexed { j, x -> val ck = Overlay.COLORS.keys.elementAt(j); x.background = Ui.round(Overlay.COLORS[ck]!!.c, Ui.dp(this, 99f), if (ck == brand.col) Ui.TEXT else Ui.LINE, Ui.px(this, if (ck == brand.col) 3 else 1)) }; refreshOverlay() }
            v.background = Ui.round(Overlay.COLORS[k]!!.c, Ui.dp(this, 99f), if (k == brand.col) Ui.TEXT else Ui.LINE, Ui.px(this, if (k == brand.col) 3 else 1))
            sw.addView(v, LinearLayout.LayoutParams(Ui.px(this, 40), Ui.px(this, 40)).apply { rightMargin = Ui.px(this@DirectorActivity, 10) }) }
        b.addView(sw, Ui.lp(this, 6))
        b.addView(Ui.label(this, t("Font", "Fon"), 13f, Ui.SUB, true), Ui.lp(this, 12))
        fontBtn = Ui.btn(this, "") {
            if (!Auth.isPro) { needPro(); return@btn }
            val keys = Overlay.FONTS.keys.toList(); val names = keys.map { k -> Overlay.FONTS[k]!!.let { if (Ui.ms) it.ms else it.en } }.toTypedArray()
            AlertDialog.Builder(this).setTitle(t("Font", "Fon")).setItems(names) { _, w -> brand.font = keys[w]; showRows() }.show()
        }
        b.addView(fontBtn, Ui.lp(this, 6))
        b.addView(freeBox, Ui.lp(this, 10))
        for (v in listOf(shopL, shopIn, locL, locIn, hrsL, hrsIn, tagL, tagRow, descL, descIn, menuL, menuIn)) b.addView(v, Ui.lp(this, if (v is TextView && v !is android.widget.EditText) 12 else 6))
        locIn.addTextChangedListener(watch { brand.loc = it; refreshOverlay() }); hrsIn.addTextChangedListener(watch { brand.hrs = it; refreshOverlay() })
        shopIn.addTextChangedListener(watch { brand.shop = it; refreshOverlay() }); descIn.addTextChangedListener(watch { brand.desc = it; refreshOverlay() }); menuIn.addTextChangedListener(watch { brand.menu = it; refreshOverlay() })
        b.addView(Ui.label(this, t("Logo position", "Kedudukan logo"), 13f, Ui.SUB, true), Ui.lp(this, 12))
        val pg = android.widget.GridLayout(this); pg.columnCount = 2; val pbs = ArrayList<Button>()
        Overlay.POS.forEachIndexed { k, (id, nm) -> val pb = Ui.pill(this, if (Ui.ms) nm.second else nm.first, brand.logoPos == id) {
                brand.logoPos = id; pbs.forEachIndexed { j, x -> Ui.setPill(this, x, Overlay.POS[j].first == id) }; refreshOverlay() }
            pbs.add(pb); val gp = android.widget.GridLayout.LayoutParams(android.widget.GridLayout.spec(k / 2), android.widget.GridLayout.spec(k % 2, 1f)); gp.width = 0; gp.setMargins(4, 5, 4, 5); pg.addView(pb, gp) }
        b.addView(pg, Ui.lp(this, 6))
        showRows()
        pr.addTextChangedListener(watch { brand.price = it; brand.refreshText(); refreshOverlay() }); ph.addTextChangedListener(watch { brand.phone = it; brand.refreshText(); refreshOverlay() })
        s.dialog.setOnDismissListener { saveSlot(n); refreshOverlay(); logoView = null; slotPaint?.invoke() }
        s.dialog.show()
    }

    /* text boxes that take more than one line (Enter = new line) */
    private fun multi(e: android.widget.EditText) { e.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES; e.isSingleLine = false; e.maxLines = 3; e.minLines = 1 }
    private fun watch(f: (String) -> Unit) = object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun afterTextChanged(s: android.text.Editable?) { f(s?.toString() ?: "") }
    }

    private fun connectSheet() {
        val s = Ui.sheet(this, t("Live cameras", "Kamera Langsung"))
        val b = s.body
        b.addView(Ui.label(this, t("Studio ID", "ID Studio"), 13f, Ui.SUB, true))
        b.addView(Ui.label(this, code.chunked(3).joinToString(" "), 40f, Ui.GOLD, true), Ui.lp(this, 4))
        val url = "https://promulticam.web.app/join/$code"
        try {
            val m = com.google.zxing.qrcode.QRCodeWriter().encode(url, com.google.zxing.BarcodeFormat.QR_CODE, 600, 600)
            val bmp = android.graphics.Bitmap.createBitmap(600, 600, android.graphics.Bitmap.Config.RGB_565)
            for (x in 0 until 600) for (y in 0 until 600) bmp.setPixel(x, y, if (m[x, y]) Color.BLACK else Color.WHITE)
            val iv = android.widget.ImageView(this); iv.setImageBitmap(bmp); iv.background = Ui.round(Color.WHITE, Ui.dp(this, 14f)); iv.setPadding(16, 16, 16, 16)
            b.addView(iv, LinearLayout.LayoutParams(Ui.px(this, 220), Ui.px(this, 220)).apply { topMargin = Ui.px(this@DirectorActivity, 10); gravity = Gravity.CENTER_HORIZONTAL })
        } catch (e: Exception) {}
        b.addView(Ui.hint(this, t("Camera phones type this ID or scan the QR. With the app installed, the link opens the app.", "Telefon Kamera taip ID ini atau imbas QR. Jika app sudah dipasang, pautan terus buka app.")))
        b.addView(Ui.btn(this, t("Share link", "Kongsi pautan")) {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t("Join my ProMultiCam studio as a camera (code $code): ", "Sertai studio ProMultiCam saya sebagai kamera (kod $code): ") + url +
                "\n\n" + t("Smoother video with the Android app:", "Video lebih lancar dengan app Android:") + " https://promulticam.web.app/apk.html"), t("Share", "Kongsi")))
        }, Ui.lp(this, 12))
        b.addView(Ui.section(this, t("Connected", "Bersambung")))
        srcs.forEach { x -> b.addView(Ui.label(this, "• " + x.name + if (x === mainSrc) "  ★" else "", 15f, Ui.TEXT), Ui.lp(this, 4)) }
        s.dialog.show()
    }

    private fun studioSheet() {
        if (needPro()) return
        studioDialog()
    }

    /* Free text: drag a line or the box on the picture (frame shown fitted inside the view) */
    private var dragKey: String? = null; private var dragAt = 0L
    private fun dragFree(v: View, e: android.view.MotionEvent): Boolean {
        if (brand.style != "free" || !brand.on) return false
        val vw = v.width.toFloat(); val vh = v.height.toFloat(); if (vw <= 0 || vh <= 0) return false
        var w = vw; var h = w * H / W; if (h > vh) { h = vh; w = h * W / H }
        val fx = (e.x - (vw - w) / 2) / w * W; val fy = (e.y - (vh - h) / 2) / h * H
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> { dragKey = FreeText.hit(fx, fy); return dragKey != null }
            android.view.MotionEvent.ACTION_MOVE -> { val k = dragKey ?: return false; FreeText.setPos(this, k, fx / W, fy / H)
                val now = android.os.SystemClock.uptimeMillis(); if (now - dragAt > 45) { dragAt = now; refreshOverlay() }; return true }
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> { val had = dragKey != null; dragKey = null; if (had) refreshOverlay(); return had }
        }
        return dragKey != null
    }
    /* the settings of the Free text style: 6 lines (text, look, size) and the info box */
    private fun freeEditor(): LinearLayout {
        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
        col.addView(Ui.label(this, t("Your lines (drag them on the picture)", "Baris anda (tarik pada gambar)"), 13f, Ui.SUB, true))
        for (n in 1..6) {
            val r = LinearLayout(this); r.orientation = LinearLayout.HORIZONTAL; r.gravity = Gravity.CENTER_VERTICAL
            val e = Ui.input(this, t("Line $n", "Baris $n"), sp.getString("fl$n", "") ?: ""); e.isSingleLine = true
            e.addTextChangedListener(watch { sp.edit().putString("fl$n", it).apply(); refreshOverlay() })
            r.addView(e, LinearLayout.LayoutParams(0, -2, 1f))
            val lk = Ui.btn(this, "🎨") { val names = (0 until FreeText.LOOKS.size).map { FreeText.lookName(it) }.toTypedArray()
                AlertDialog.Builder(this).setTitle(t("Look", "Rupa")).setItems(names) { _, w -> sp.edit().putInt("fs$n", w).apply(); refreshOverlay() }.show() }
            r.addView(lk, LinearLayout.LayoutParams(Ui.px(this, 48), Ui.px(this, 48)).apply { leftMargin = Ui.px(this@DirectorActivity, 6) })
            fun size(k: Float) { sp.edit().putFloat("fz$n", (sp.getFloat("fz$n", 1f) * k).coerceIn(0.5f, 2.5f)).apply(); refreshOverlay() }
            r.addView(Ui.btn(this, "A-") { size(1 / 1.15f) }, LinearLayout.LayoutParams(Ui.px(this, 48), Ui.px(this, 48)).apply { leftMargin = Ui.px(this@DirectorActivity, 4) })
            r.addView(Ui.btn(this, "A+") { size(1.15f) }, LinearLayout.LayoutParams(Ui.px(this, 48), Ui.px(this, 48)).apply { leftMargin = Ui.px(this@DirectorActivity, 4) })
            col.addView(r, Ui.lp(this, 6))
        }
        // the info box (e.g. place, date, time)
        val bx = LinearLayout(this); bx.orientation = LinearLayout.VERTICAL
        val bt = Ui.input(this, t("e.g. 📍 Night market\nSaturday 28/11", "cth: 📍 Pasar malam\nSabtu 28/11"), sp.getString("fbTxt", "") ?: ""); multi(bt)
        bt.addTextChangedListener(watch { sp.edit().putString("fbTxt", it).apply(); refreshOverlay() })
        val bs = LinearLayout(this); bs.orientation = LinearLayout.HORIZONTAL
        fun bsize(k: Float) { sp.edit().putFloat("fbSz", (sp.getFloat("fbSz", 1f) * k).coerceIn(0.5f, 2.2f)).apply(); refreshOverlay() }
        bs.addView(Ui.btn(this, "A-") { bsize(1 / 1.15f) }, LinearLayout.LayoutParams(0, Ui.px(this, 46), 1f).apply { rightMargin = Ui.px(this@DirectorActivity, 6) })
        bs.addView(Ui.btn(this, "A+") { bsize(1.15f) }, LinearLayout.LayoutParams(0, Ui.px(this, 46), 1f))
        bx.addView(bt); bx.addView(bs, Ui.lp(this, 6)); bx.visibility = if (sp.getBoolean("fbOn", false)) View.VISIBLE else View.GONE
        col.addView(Ui.check(this, t("Info box (drag it too)", "Kotak info (boleh tarik juga)"), sp.getBoolean("fbOn", false)) { v -> sp.edit().putBoolean("fbOn", v).apply(); bx.visibility = if (v) View.VISIBLE else View.GONE; refreshOverlay() }, Ui.lp(this, 12))
        col.addView(bx, Ui.lp(this, 6))
        return col
    }
    /* ---------- photos ---------- */
    private fun photoSheet() {
        val s = mainSrc
        val sh = Ui.sheet(this, t("Take a photo", "Ambil gambar"))
        sh.body.addView(Ui.hint(this, t("One tap on 📷 takes an HD photo of the angle on screen. It is kept in the app: tap the small picture at the bottom left to save it to the phone, share or delete.",
            "Tekan sekali 📷 untuk gambar HD sudut di skrin. Gambar disimpan dalam app dulu: tekan gambar kecil di bawah kiri untuk simpan ke telefon, kongsi atau padam.")))
        sh.body.addView(Ui.check(this, t("Put my brand / logo on the photo", "Letak jenama / logo pada gambar"), sp.getBoolean("phBrand", true)) { v -> sp.edit().putBoolean("phBrand", v).apply() }, Ui.lp(this, 8))
        // the phone's own photo modes (when the phone offers them to apps)
        sh.body.addView(Ui.label(this, t("Photo mode", "Mod gambar"), 13f, Ui.SUB, true), Ui.lp(this, 12))
        val mr = LinearLayout(this); mr.orientation = LinearLayout.HORIZONTAL; val mb = ArrayList<Button>(); val ms = listOf("fast", "hdr", "night", "bokeh")
        ms.forEachIndexed { k, m -> val b = Ui.pill(this, listOf("⚡ " + t("Fast", "Laju"), "HDR", "🌙 " + t("Night", "Malam"), "👤 " + t("Portrait", "Potret"))[k], phMode() == m) { sp.edit().putString("phMode2", m).apply(); paintModeFn?.invoke(); mb.forEachIndexed { q, x -> Ui.setPill(this, x, ms[q] == m) } }
            mb.add(b); mr.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(4, 6, 4, 6) }) }
        sh.body.addView(mr)
        sh.body.addView(Ui.hint(this, t("⚡ Fast: instant, no need to hold still. HDR / Night / Portrait: sharper, hold still ~2 s.", "⚡ Laju: terus jadi, tak perlu tunggu. HDR / Malam / Potret: lebih tajam, pegang ~2 saat.")))
        sh.body.addView(Ui.btn(this, t("📸 Photo of the screen (instant)", "📸 Gambar skrin (segera)"), true) { sh.dialog.dismiss(); snapScreen() }, Ui.lp(this, 10))
        sh.body.addView(Ui.hint(this, t("Same look as the video, about 2 MP.", "Gaya sama macam video, lebih kurang 2 MP.")))
        sh.body.addView(Ui.btn(this, t("✨ HD photo from ", "✨ Gambar HD dari ") + (s?.name ?: t("camera", "kamera"))) { sh.dialog.dismiss(); askHd() }, Ui.lp(this, 12))
        sh.body.addView(Ui.hint(this, t("Full camera size (12 MP or more). That angle pauses for about 2 seconds.",
            "Saiz penuh kamera (12 MP ke atas). Sudut itu berhenti lebih kurang 2 saat.")))
        sh.dialog.show()
    }
    private lateinit var phThumb: android.widget.ImageView
    private fun refreshThumb() {
        val vid = navMode == "vid"
        Thread { val b = if (vid) Store.list(this).firstOrNull()?.let { f -> try { android.media.MediaMetadataRetriever().run { setDataSource(f.absolutePath); val x = getFrameAtTime(500_000); release(); x } } catch (e: Exception) { null } }
                else Photo.list(this).firstOrNull()?.let { Photo.thumb(it, 160) }
            main.post { if (vid != (navMode == "vid")) return@post
                if (b != null) { phThumb.setImageBitmap(b); phThumb.visibility = if (enc != null) View.GONE else View.VISIBLE } else { phThumb.setImageDrawable(null); phThumb.visibility = View.GONE }
                paintThumbPause() } }.start()
    }
    /* video recorder: the last video sits left of the logo; while recording, Pause takes its place */
    private fun paintThumbPause() {
        if (navMode != "vid" || !::phThumb.isInitialized || full) return
        val rec = enc != null
        phThumb.visibility = if (!rec && phThumb.drawable != null) View.VISIBLE else View.GONE
        if (!shootPhoto) pauseBtn.visibility = if (rec) View.VISIBLE else View.INVISIBLE
    }
    private fun kept(jpeg: ByteArray?): Boolean {
        val f = jpeg?.let { Photo.keep(this, it, brand.title.ifEmpty { "Photo" }) } ?: return false
        main.post { refreshThumb(); phThumb.animate().scaleX(1.25f).scaleY(1.25f).setDuration(140).withEndAction { phThumb.animate().scaleX(1f).scaleY(1f).setDuration(160).start() }.start() }
        return f.exists()
    }
    /* look at the photos kept in the app; save to the phone, share or delete each one */
    private fun photoViewer(start: Int) = PhotoView.show(this, start) { refreshThumb() }
    private fun brandForPhoto(): android.graphics.Bitmap? = if (sp.getBoolean("phBrand", true) && brand.on) prog.ovShown else null
    private fun snapScreen() {
        if (mainSrc?.track == null) { toast(t("No camera yet", "Belum ada kamera")); return }
        val ov = brandForPhoto()
        prog.snap { b ->
            val ok = b != null && run {
                val out = if (ov != null) b.copy(android.graphics.Bitmap.Config.ARGB_8888, true).also { m -> android.graphics.Canvas(m).drawBitmap(ov, null, android.graphics.Rect(0, 0, m.width, m.height), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)) } else b
                kept(Photo.jpg(out)) }
            main.post { if (!ok) toast(t("Could not take the photo", "Gambar tak dapat diambil")) }
        }
    }
    private val phParts = HashMap<String, Array<ByteArray?>>()
    private var phWait: Runnable? = null; @Volatile private var phRef: android.graphics.Bitmap? = null
    private fun askHd() {
        // fast: the camera's picture right now, no camera pause; with bright light behind, the phone's own HDR photo (sky and face both clear)
        if (phMode() == "fast" && !(blOn && enc == null && mainSrc?.local == true && cam != null)) { fastShot(); return }
        if (enc != null) { snapScreen(); return }   // while recording, an HD photo would pause the camera and freeze the video
        val s = mainSrc ?: run { toast(t("No camera yet", "Belum ada kamera")); return }
        if (s.track == null && !s.local) { toast(t("No camera yet", "Belum ada kamera")); return }
        toast(if (phMode() == "fast") t("🌗 HDR photo… hold still", "🌗 Gambar HDR… pegang sekejap") else t("📸 HD photo…", "📸 Gambar HD…"))
        phRef = null
        // first keep what the screen shows now (the photo is cut to match it), then take the photo — taking it pauses the camera
        if (prog.layout == "full") { var went = false; val go = { if (!went) { went = true; shootHd(s) } }
            prog.snap { b -> phRef = b; main.post { go() } }; main.postDelayed({ go() }, 500) } else shootHd(s)
    }
    /* instant photo: the main camera's own picture (full size, with the look), framed like the screen; other layouts: the screen */
    private fun fastShot() {
        if (mainSrc?.track == null && mainSrc?.local != true) { toast(t("No camera yet", "Belum ada kamera")); return }
        if (prog.layout != "full" || prog.vRect != null) { snapScreen(); return }
        // full-size photo straight from the camera (sharp like the phone's camera), framed like the screen
        val c = cam
        if (c != null && mainSrc?.local == true && enc == null && Zsl.ready(c.capturer)) {
            phRot = if (::turn.isInitialized && !turn.screen) turn.cur else 0
            var went = false
            val go = { if (!went) { went = true
                if (!Zsl.shoot(this, c.capturer, c.front) { j -> main.post { if (j != null) gotHd(j) else { phRef = null; fastRaw() } } }) { phRef = null; fastRaw() } } }
            phRef = null; prog.snap { b -> phRef = b; main.post { go() } }; main.postDelayed({ go() }, 300); return
        }
        if (c != null && mainSrc?.local == true && enc == null && shootPhoto && sp.getBoolean("zsl", true)) Zsl.on(c.capturer, c.front)   // ready for the next one
        fastRaw()
    }
    private fun fastRaw() {
        val ov = brandForPhoto(); val w = W; val h = H
        val z = prog.zoomMain * prog.afZoom; val px = prog.panX; val py = prog.panY
        prog.snapRaw { b ->
            if (b == null) { main.post { snapScreen() }; return@snapRaw }
            val ok = try { kept(Photo.styled(Photo.jpg(Photo.crisp(b), 97), "", ov, w, h, z, px, py)) } catch (e: Throwable) { false }
            if (!ok) main.post { snapScreen() }
        }
    }
    private fun phMode() = sp.getString("phMode2", "fast") ?: "fast"
    @Volatile private var phRot = 0
    private fun shootHd(s: Src) {
        phRot = if (s.local && ::turn.isInitialized && !turn.screen) turn.cur else 0   // phone held sideways: turn the photo upright too
        val pm = phMode().let { if (it == "fast") "hdr" else it }
        if (s.local) { val c = cam ?: run { snapScreen(); return }; Photo.still(this, c, 1920, 1080, mode = pm) { j ->
            if (pm != "hdr" && j != null && Photo.lastMode != pm) toast(t("This phone has no such photo mode — normal photo taken", "Telefon ini tiada mod itu — gambar biasa diambil")); gotHd(j) }; return }
        val d = s.data ?: run { snapScreen(); return }
        if (!d.send(mapOf("t" to "photo", "mode" to pm))) { snapScreen(); return }
        phWait?.let { main.removeCallbacks(it) }
        // no answer (e.g. a camera on the website): take the photo from the screen instead
        phWait = Runnable { phWait = null; snapScreen() }.also { main.postDelayed(it, 10000) }
    }
    private fun onPhoto(s: Src, m: Map<String, Any?>) {
        if (m["fail"] == true) { phWait?.let { main.removeCallbacks(it) }; phWait = null; snapScreen(); return }
        val n = (m["n"] as? Number)?.toInt() ?: return; val i = (m["i"] as? Number)?.toInt() ?: return; val d = m["d"] as? ByteArray ?: return
        val key = s.id + ":" + m["id"]
        val a = phParts.getOrPut(key) { arrayOfNulls(n) }; if (i !in a.indices) return
        a[i] = d; phWait?.let { main.removeCallbacks(it) }
        phWait = Runnable { phWait = null; phParts.remove(key); toast(t("HD photo failed — try again.", "Gambar HD gagal — cuba lagi.")) }.also { main.postDelayed(it, 20000) }
        if (a.all { it != null }) { phParts.remove(key); phWait?.let { main.removeCallbacks(it) }; phWait = null
            val o = java.io.ByteArrayOutputStream(); a.forEach { o.write(it!!) }; gotHd(o.toByteArray()) }
    }
    private fun gotHd(j: ByteArray?) {
        if (j == null) { snapScreen(); return }
        val ov = brandForPhoto(); val f = look.f; val w = W; val h = H
        val z = prog.zoomMain * prog.afZoom; val px = prog.panX; val py = prog.panY   // what the screen showed (zoom, auto framing)
        val ref = phRef; phRef = null
        val rot = phRot; phRot = 0
        Thread { val ok = try { kept(Photo.styled(j, f, ov, w, h, z, px, py, ref, rot)) } catch (e: Throwable) { false }
            main.post { if (!ok) toast(t("Could not take the photo", "Gambar tak dapat diambil")) } }.start()
    }

    /* Basic plan: the ProMultiCam mark moves to a new place every 4 s, so it is hard to cut or blur away */
    private val wmTick = object : Runnable { override fun run() { if (stopped) return
        if (!Auth.isPro && ::prog.isInitialized) prog.setOverlay(brand.render(W, H, look)); main.postDelayed(this, 4000) } }
    private fun refreshOverlay() {
        fadeGen++
        brand.speaker = mainSrc?.name ?: ""
        prog.vRect = if (Auth.isPro && brand.on) Overlay.videoRect(brand.style, W, H) else null
        prog.setOverlay(brand.render(W, H, look))
    }

    /* ---------- Studio: title & closing cards, teleprompter ---------- */
    private val TPL = mapOf(
        "cook" to arrayOf("warm", "pip", "fade", "1", "1", "0"), "music" to arrayOf("cine", "full", "fade", "1", "0", "0"),
        "pod" to arrayOf("std", "split", "cut", "1", "1", "0"), "drama" to arrayOf("drama", "full", "fade", "0", "0", "1"))
    private fun applyTpl(k: String?) {
        sp.edit().putString("tpl", k ?: "").apply()
        val c = TPL[k] ?: arrayOf("superior", "full", "fade", "0", "0", "0")
        autoLook = false; look = Looks.byId(c[0]); sp.edit().putString("look", look.id).putBoolean("intro", c[3] == "1").putBoolean("outro", c[4] == "1").putBoolean("story", c[5] == "1").apply()
        prog.setLook(look.f); trans = c[2]; prog.trans = trans
        layout = if (c[1] != "full" && srcs.count { it.track != null } < 2) "full" else c[1]; prog.layout = layout; pickSecond()
        refreshOverlay(); paintChips()
    }
    private fun studioDialog() {
        val sh = Ui.sheet(this, "Studio Pro", t("Save settings", "Simpan Tetapan") to { })
        val col = sh.body
        // "how to use" next to the title
        col.addView(Ui.btn(this, t("How to use", "Cara Guna")) { Nav.open(this, "manual") }.apply { setTextColor(Ui.GOLD); textSize = 14f }, LinearLayout.LayoutParams(-2, Ui.px(this, 44)))
        // on now
        val now = Ui.card(this)
        now.addView(Ui.label(this, t("On now", "Aktif sekarang"), 14f, Ui.SUB, true))
        val on = ArrayList<String>()
        sp.getString("tpl", "")?.takeIf { it.isNotEmpty() }?.let { on.add(t("Template: ", "Templat: ") + tplName(it)) }
        if (sp.getBoolean("story", false)) on.add(t("Story mode", "Mod Cerita"))
        if (sp.getBoolean("intro", false)) on.add(t("Title card", "Kad tajuk")); if (sp.getBoolean("outro", false)) on.add(t("Closing card", "Kad penutup"))
        now.addView(Ui.label(this, if (on.isEmpty()) t("Nothing on.", "Tiada yang aktif.") else on.joinToString(" · "), 15f, Ui.TEXT), Ui.lp(this, 6))
        now.addView(Ui.btn(this, t("Turn everything off", "Matikan semua")) { applyTpl(null); sp.edit().putBoolean("story", false).putBoolean("intro", false).putBoolean("outro", false).apply(); sh.dialog.dismiss(); studioDialog() }, Ui.lp(this, 10))
        col.addView(now, Ui.lp(this, 10))
        col.addView(Ui.hr(this))
        col.addView(Ui.section(this, t("Quick templates", "Templat Pantas")))
        col.addView(Ui.hint(this, t("Tap to use.", "Tekan untuk guna.")))
        val g = android.widget.GridLayout(this); g.columnCount = 2
        val cur = sp.getString("tpl", "")
        listOf("cook" to t("Warm, order card", "Hangat, kad tempahan"), "music" to t("Cinematic, title card", "Sinematik, kad tajuk"),
               "pod" to t("Split screen, clear voice", "Skrin belah, suara jelas"), "drama" to t("Dramatic, scenes", "Dramatik, babak")).forEachIndexed { i, (k, d) ->
            val cv = LinearLayout(this); cv.orientation = LinearLayout.VERTICAL; cv.setPadding(Ui.px(this, 12), Ui.px(this, 10), Ui.px(this, 12), Ui.px(this, 14))
            cv.background = if (k == cur) Ui.raised(this, 0xFF2A2416.toInt(), 0xFF0E0D0B.toInt(), Ui.dp(this, 12f), Ui.GOLD) else Ui.raised(this, Ui.CARD2, 0xFF0E0D0B.toInt(), Ui.dp(this, 12f), Ui.LINE)
            cv.addView(Ui.label(this, tplName(k), 16f, Ui.TEXT, true)); cv.addView(Ui.label(this, d, 12f, Ui.SUB))
            cv.setOnClickListener { applyTpl(k); sh.dialog.dismiss(); studioDialog(); toast(tplName(k) + " ✓") }
            val p = android.widget.GridLayout.LayoutParams(android.widget.GridLayout.spec(i / 2), android.widget.GridLayout.spec(i % 2, 1f)); p.width = 0; p.setMargins(4, 5, 4, 5); g.addView(cv, p)
        }
        col.addView(g, Ui.lp(this, 6))
        col.addView(Ui.dangerBtn(this, t("Turn template off", "Matikan templat")) { applyTpl(null); sh.dialog.dismiss(); studioDialog() }, Ui.lp(this, 6))
        col.addView(Ui.hr(this))
        col.addView(Ui.check(this, t("Story mode", "Mod Cerita"), sp.getBoolean("story", false)) { v -> sp.edit().putBoolean("story", v).apply() })
        col.addView(Ui.hint(this, t("Record scene by scene; take numbers go up by themselves.", "Rakam babak demi babak; nombor take naik sendiri.")))
        col.addView(Ui.btn(this, "+ " + t("Next scene", "Babak seterusnya")) { val n = sp.getInt("scene", 1) + 1; sp.edit().putInt("scene", n).putInt("take", 0).apply(); toast(t("Scene ", "Babak ") + n) }, Ui.lp(this, 8))
        col.addView(Ui.hr(this))
        col.addView(Ui.section(this, "Teleprompter"))
        col.addView(Ui.hint(this, t("Camera phones only.", "Telefon Kamera sahaja.")))
        val tp = Ui.input(this, t("Your script…", "Skrip anda…"), sp.getString("tpText", "") ?: ""); tp.minLines = 4; tp.gravity = Gravity.TOP; col.addView(tp, Ui.lp(this, 6))
        fun slider(label: String, max: Int, v: Int): SeekBar { val r = LinearLayout(this); r.orientation = LinearLayout.HORIZONTAL; r.gravity = Gravity.CENTER_VERTICAL
            r.addView(Ui.label(this, label, 13f, Ui.SUB, true), LinearLayout.LayoutParams(Ui.px(this, 86), -2))
            val sb = SeekBar(this); sb.max = max; sb.progress = v; sb.progressTintList = android.content.res.ColorStateList.valueOf(Ui.GOLD); sb.thumbTintList = android.content.res.ColorStateList.valueOf(Ui.GOLD)
            r.addView(sb, LinearLayout.LayoutParams(0, -2, 1f)); col.addView(r, Ui.lp(this, 8)); return sb }
        val spd = slider(t("Speed", "Laju"), 9, sp.getInt("tpSpeed", 4) - 1)
        val siz = slider(t("Text size", "Saiz teks"), 40, sp.getInt("tpSize", 34) - 20)
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        fun tpSend(cmd: String) {
            sp.edit().putString("tpText", tp.text.toString()).putInt("tpSpeed", spd.progress + 1).putInt("tpSize", siz.progress + 20).apply()
            val m = mapOf("t" to "tp", "cmd" to cmd, "text" to tp.text.toString(), "speed" to (spd.progress + 1), "size" to (siz.progress + 20))
            srcs.forEach { it.data?.send(m) }
            if (srcs.none { it.data != null }) toast(t("Connect a camera phone first", "Sambung telefon Kamera dahulu"))
        }
        for ((l, cmd) in listOf(t("Start", "Mula") to "start", t("Pause", "Jeda") to "pause", t("From top", "Dari atas") to "reset"))
            row.addView(Ui.btn(this, l, cmd == "start") { tpSend(cmd) }.apply { textSize = 14f }, LinearLayout.LayoutParams(0, Ui.px(this, 50), 1f).apply { rightMargin = 6 })
        col.addView(row, Ui.lp(this, 10))
        col.addView(Ui.btn(this, t("Hide teleprompter", "Sorok teleprompter")) { tpSend("hide") }.apply { setTextColor(Ui.GOLD); textSize = 14f }, Ui.lp(this, 8))
        col.addView(Ui.hr(this))
        col.addView(Ui.section(this, t("Title & closing cards", "Kad Tajuk & Penutup")))
        col.addView(Ui.check(this, t("Title card (3s)", "Kad tajuk (3s)"), sp.getBoolean("intro", false)) { v -> sp.edit().putBoolean("intro", v).apply() })
        val sub = Ui.input(this, t("Subtitle (optional), e.g. Episode 1", "Subtajuk (pilihan), cth. Episod 1"), sp.getString("introSub", "") ?: ""); col.addView(sub, Ui.lp(this, 4))
        sub.addTextChangedListener(watch { sp.edit().putString("introSub", it).apply() })
        col.addView(Ui.check(this, t("Closing card (3s)", "Kad penutup (3s)"), sp.getBoolean("outro", false)) { v -> sp.edit().putBoolean("outro", v).apply() }, Ui.lp(this, 8))
        val ot = Ui.input(this, t("Closing text, e.g. Order now!", "Teks penutup, cth. Tempah sekarang!"), sp.getString("outroTxt", "") ?: ""); col.addView(ot, Ui.lp(this, 4))
        ot.addTextChangedListener(watch { sp.edit().putString("outroTxt", it).apply() })
        col.addView(Ui.hint(this, t("Uses your title, logo, price and contact.", "Guna tajuk, logo, harga dan hubungan anda.")))
        sh.dialog.setOnDismissListener { sp.edit().putString("tpText", tp.text.toString()).putInt("tpSpeed", spd.progress + 1).putInt("tpSize", siz.progress + 20).apply() }
        sh.dialog.show()
    }
    private fun tplName(k: String) = when (k) { "cook" -> t("Cooking", "Masakan"); "music" -> t("Music video", "Video Muzik"); "pod" -> t("Podcast & interview", "Podcast & Temu Bual"); else -> t("Story & drama", "Cerita & Drama") }

    /* ---------- cameras ---------- */
    private fun startAll() {
        refreshOverlay()
        cam = if (sp.getBoolean("selfCam", true)) Rtc.camera(this, false, 1920, 1080, "dir") else null
        Focus.eis = !shootPhoto; if (shootPhoto) main.postDelayed({ applyEis() }, 1500)
        cam?.let { c -> val s = Src("local", t("Director", "Pengarah"), true); s.track = c.track; addSrc(s) }
        if (look.ev != 0) main.postDelayed({ applyEv() }, 1500)
        openStudio()
    }

    private fun openStudio() {
        code = (100000 + (Math.random() * 900000).toInt()).toString()
        paintCode()
        sig?.close(); sig = PeerSignal("pmc2-code-$code", this).also { it.connect() }
    }
    private fun paintCode() { if (::camsTx.isInitialized) camsTx.text = srcs.count { it.track != null }.toString() + " " + t("Cameras live", "Kamera langsung") + "  ·  ID " + code }
    override fun onOpen(id: String) { paintCode() }
    override fun onIdTaken() { openStudio() }
    override fun onClosed() { if (!stopped) main.postDelayed({ if (!stopped) { sig?.close(); sig = PeerSignal("pmc2-code-$code", this).also { it.connect() } } }, 3000) }

    override fun onMsg(type: String, src: String, payload: JSONObject) {
        val cid = payload.optString("connectionId")
        when (type) {
            "OFFER" -> {
                val ty = payload.optString("type")
                val limit = if (Auth.isPro) 6 else 1
                if (srcs.count { !it.local } >= limit && srcs.none { it.id == src }) { if (ty == "data") main.post { toast(t("Camera limit reached. Pro allows up to 6.", "Had kamera dicapai. Pro sehingga 6.")) }; return }
                val l = PeerLink(sig ?: return, src, cid, ty, this); links[cid] = l
                if (ty == "media") { val s = srcFor(src); s.media = l; payload.optJSONObject("metadata")?.optString("name")?.takeIf { it.isNotEmpty() }?.let { s.name = it; label(s) } }
                l.answer(payload)
            }
            "ANSWER" -> links[cid]?.gotAnswer(payload)
            "CANDIDATE" -> links[cid]?.gotCandidate(payload)
            "LEAVE", "EXPIRE" -> removeSrc(src)
        }
    }

    private fun srcFor(id: String): Src = srcs.firstOrNull { it.id == id } ?: Src(id, t("Camera ", "Kamera ") + srcs.size, false).also { addSrc(it) }

    override fun onOpen(link: PeerLink) { if (link.type == "data") srcFor(link.peer).data = link }
    override fun onData(link: PeerLink, msg: Map<String, Any?>) {
        val s = srcFor(link.peer)
        when (msg["t"]) {
            "hello" -> {
                (msg["name"] as? String)?.takeIf { it.isNotEmpty() }?.let { s.name = it; label(s) }
                s.data = link
                link.send(mapOf("t" to "welcome", "name" to t("Director", "Pengarah")))
                link.send(mapOf("t" to "fmt", "v" to if (land) "l" else "p")); if (shootPhoto) link.send(mapOf("t" to "cc", "op" to "eis", "v" to false))
                link.send(mapOf("t" to "q", "hi" to (enc != null)))
                sendLive(); toast(s.name + t(" joined", " menyertai"))
                if (blOn) main.postDelayed({ if (srcs.contains(s)) blSend(s) }, 2500)
            }
            "probe" -> link.send(mapOf("t" to "info", "name" to t("Director", "Pengarah"), "cams" to srcs.size, "code" to code))
            "ph" -> onPhoto(s, msg)
            "pong" -> { val a = (msg["a"] as? Number)?.toLong() ?: 0L; val b = (msg["b"] as? Number)?.toLong() ?: 0L; val now = System.currentTimeMillis(); clockOff[s.id] = b - (a + (now - a) / 2) }
            "isoDone" -> isoInfo[s.id]?.let { i -> i.ok = msg["ok"] == true; i.size = (msg["size"] as? Number)?.toLong() ?: 0L; i.start = ((msg["start"] as? Number)?.toLong() ?: 0L) - (clockOff[s.id] ?: 0L) }
            "isoPart" -> isoPart(s, msg)
            "isoEnd" -> isoEnd(s, msg["ok"] == true)
            "wide" -> if (msg["ok"] == false) toast("📱 " + s.name + ": " + t("no ultra-wide lens", "tiada lensa lebar"))
            "hdr" -> if (msg["ok"] == true) toast("📱 " + s.name + ": " + t("phone's own HDR on", "HDR telefon dihidupkan"))
            "loc" -> { s.loc = (msg["v"] as? String) ?: ""; label(s) }
            "look" -> (msg["id"] as? String)?.let { id -> val l = Looks.byId(id); if (l.id !in Looks.BASIC && !Auth.isPro) return@let
                autoLook = false; val oldEv = look.ev; look = l; sp.edit().putString("look", l.id).apply(); prog.setLook(l.f); refreshOverlay(); paintChips(); if (oldEv != l.ev) applyEv()
                toast("🎨 " + s.name + ": " + lookName(l)) }
            "stat" -> { val b = (msg["batt"] as? Number)?.toInt() ?: -1; if (b in 0..15 && msg["charging"] != true) toast(s.name + ": " + t("battery ", "bateri ") + b + "%") }
        }
    }
    override fun onTrack(link: PeerLink, track: MediaStreamTrack) {
        if (track is AudioTrack) { track.setEnabled(false); return }   // no echo: the Director records its own mic
        if (track !is VideoTrack) return
        val s = srcFor(link.peer); s.track = track
        s.tileView?.let { track.addSink(it) }
        if (mainSrc == null) setMain(s) else pickSecond()
        paintCode()
    }
    override fun onClosed(link: PeerLink) {
        links.remove(link.connectionId)
        val s = srcs.firstOrNull { it.id == link.peer } ?: return
        if (link === s.media || link === s.data) removeSrc(s.id)
    }

    /* the look's camera brightness, on every camera (Supermassive makes them a little brighter) */
    private fun applyEv(only: Src? = null) {
        (if (only != null) listOf(only) else srcs).forEach { s -> val st = camState.getOrPut(s.id) { intArrayOf(0, 0) }; st[1] = look.ev
            if (s.local) cam?.let { c -> Focus.light(c.capturer, c.front, st[0] == 1, look.ev) } else s.data?.send(mapOf("t" to "cc", "op" to "light", "torch" to (st[0] == 1), "ev" to look.ev)) }
    }
    private fun addSrc(s: Src) {
        srcs.add(s)
        if (!s.local && look.ev != 0) main.postDelayed({ if (srcs.contains(s)) applyEv(s) }, 2500)
        val d = Ui.dp(this, 6f).toInt()
        val f = FrameLayout(this); f.background = Ui.round(Ui.CARD, Ui.dp(this, 10f)); f.setPadding(d / 2, d / 2, d / 2, d / 2)
        val v = SurfaceViewRenderer(this); v.init(Rtc.egl.eglBaseContext, null); v.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
        v.setFpsReduction(15f)   // the small boxes only need 15 fps: leaves the phone free for the main 30 fps picture
        v.setZOrderMediaOverlay(true)
        f.addView(v, FrameLayout.LayoutParams(-1, -1))
        val tx = Ui.label(this, s.name, 11f, Color.WHITE, true); tx.setShadowLayer(4f, 0f, 1f, Color.BLACK); tx.tag = "lbl"
        f.addView(tx, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply { leftMargin = d; bottomMargin = d / 2 })
        f.setOnClickListener { tap(s) }; v.setOnClickListener { tap(s) }
        // long press: control that camera from here
        f.setOnLongClickListener { camSheet(s); true }; v.setOnLongClickListener { camSheet(s); true }
        tiles.addView(f, maxOf(0, tiles.childCount - 1), LinearLayout.LayoutParams(Ui.dp(this, 60f).toInt(), -1).apply { rightMargin = d })
        s.tile = f; s.tileView = v
        s.track?.addSink(v)
        if (mainSrc == null && s.track != null) setMain(s)
        paintTiles(); paintCode()
    }
    private fun label(s: Src) { (s.tile?.findViewWithTag<TextView>("lbl"))?.let { it.maxLines = 2; it.text = if (s.loc.isNotEmpty()) s.name + "\n📍 " + s.loc else s.name } }
    /* 📍 location sharing (off by default): area & town of each phone, shown on its tile; only inside the studio */
    private var locPill: TextView? = null
    private fun locKey() = if (navMode == "cam") "locOnCam" else "locOn"   // Camera and Video each have their own 📍 switch
    private val locPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) { sp.edit().putBoolean(locKey(), true).apply(); myLoc() } else toast(t("Location not allowed", "Lokasi tidak dibenarkan")); paintLoc() }
    private fun toggleLoc() {
        if (sp.getBoolean(locKey(), false)) { sp.edit().putBoolean(locKey(), false).apply(); srcs.firstOrNull { it.local }?.let { it.loc = ""; label(it) }; brand.gps = ""; refreshOverlay(); paintLoc()
            toast("📍 " + t("Location off", "Lokasi mati")); return }
        if (Loc.allowed(this)) { sp.edit().putBoolean(locKey(), true).apply(); myLoc(); paintLoc(); toast("📍 " + t("Location on", "Lokasi hidup")) } else locPerm.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    /* 📍 now follows the screen: Camera uses its own switch, Video its own */
    private fun locFollow() { if (sp.getBoolean(locKey(), false)) myLoc() else { if (brand.gps.isNotEmpty()) { brand.gps = ""; refreshOverlay() }; srcs.firstOrNull { it.local }?.let { if (it.loc.isNotEmpty()) { it.loc = ""; label(it) } } }; paintLoc() }
    private var camLocB: TextView? = null
    private fun paintLoc() { camLocB?.let { val on = sp.getBoolean("locOnCam", false); it.setTextColor(if (on) 0xFF6FD4A8.toInt() else Color.WHITE); it.alpha = if (on) 1f else 0.6f
            it.background = Ui.round(if (on) 0x406FD4A8 else 0x6B0C0C0C, Ui.dp(this, 20f), if (on) 0xFF6FD4A8.toInt() else 0x29FFFFFF, Ui.px(this, 1)) }
        locPill?.let { val on = sp.getBoolean("locOn", false); it.alpha = if (on) 1f else 0.6f
            it.background = Ui.round(if (on) 0x406FD4A8 else 0x6B0C0C0C, Ui.dp(this, 17f), if (on) 0xFF6FD4A8.toInt() else 0x29FFFFFF, Ui.px(this, 1)) } }
    private fun myLoc() { if (!sp.getBoolean(locKey(), false)) return
        Loc.get(this) { a -> if (a != null) { srcs.firstOrNull { it.local }?.let { it.loc = a; label(it) }; brand.gps = a; refreshOverlay() } } }

    /* full: tap = main angle. split / small frame: tap another = second view, tap the main one = swap */
    /* change a camera from the Director: front/back, torch, brightness, focus */
    private fun camSheet(s: Src) {
        val sh = Ui.sheet(this, "📷 " + s.name)
        fun send(m: Map<String, Any?>) { if (s.local) { val c = cam ?: return; when (m["op"]) {
                "flip" -> { c.flip(); Focus.torch = false; sTorch = false }
                "light" -> Focus.light(c.capturer, c.front, m["torch"] == true, (m["ev"] as? Int) ?: 0)
                "auto" -> { Focus.lock = false; Focus.tap(c.capturer, 0.5f, 0.5f, c.front, true) }
                "lock" -> { Focus.lock = m["v"] == true; Focus.light(c.capturer, c.front, Focus.torch, Focus.ev) }
                "wide" -> { Focus.wide = m["v"] == true; Focus.light(c.capturer, c.front, Focus.torch, Focus.ev)
                    if (Focus.wide) main.postDelayed({ if (!Focus.wideOk) toast(t("This phone has no ultra-wide lens", "Telefon ini tiada lensa lebar")) }, 700) } } }
            else s.data?.send(mapOf("t" to "cc") + m) }
        val st = camState.getOrPut(s.id) { intArrayOf(0, 0, 0, 0) }   // [torch 0/1, brightness -2..2, wide 0/1, lock 0/1]
        sh.body.addView(Ui.btn(this, "🔄  " + t("Switch front / back", "Tukar depan / belakang")) { st[0] = 0; send(mapOf("op" to "flip")); sh.dialog.dismiss() })
        val tb = Ui.btn(this, "") {}; fun paintT() { tb.text = "🔦  " + t("Torch: ", "Lampu suluh: ") + if (st[0] == 1) t("ON", "HIDUP") else t("OFF", "MATI") }; paintT()
        tb.setOnClickListener { st[0] = 1 - st[0]; paintT(); send(mapOf("op" to "light", "torch" to (st[0] == 1), "ev" to st[1])) }
        sh.body.addView(tb, Ui.lp(this, 8))
        sh.body.addView(Ui.label(this, t("Brightness", "Kecerahan"), 13f, Ui.SUB, true), Ui.lp(this, 14))
        val r = Flow(this, Ui.px(this, 6)); val pills = ArrayList<android.widget.Button>()
        (-2..2).forEach { e -> pills.add(Ui.pill(this, if (e > 0) "+$e" else "$e", e == st[1]) { st[1] = e; pills.forEachIndexed { j, b -> Ui.setPill(this, b, j - 2 == e) }; send(mapOf("op" to "light", "torch" to (st[0] == 1), "ev" to e)) }.also { r.addView(it) }) }
        sh.body.addView(r, Ui.lp(this, 6))
        // 0.5× ultra-wide lens: see the whole kitchen or table from one phone
        val wb = Ui.btn(this, "") {}; fun paintW() { wb.text = "🔭  " + t("Wide lens 0.5×: ", "Lensa lebar 0.5×: ") + if (st[2] == 1) t("ON", "HIDUP") else t("OFF", "MATI") }; paintW()
        wb.setOnClickListener { st[2] = 1 - st[2]; paintW(); send(mapOf("op" to "wide", "v" to (st[2] == 1))) }
        sh.body.addView(wb, Ui.lp(this, 14))
        // keep focus, brightness and colour: a hand or a pot in front of the camera changes nothing
        val lb = Ui.btn(this, "") {}; fun paintL() { lb.text = "🔒  " + t("Lock focus & light: ", "Kunci fokus & cahaya: ") + if (st[3] == 1) t("ON", "HIDUP") else t("OFF", "MATI") }; paintL()
        lb.setOnClickListener { st[3] = 1 - st[3]; paintL(); send(mapOf("op" to "lock", "v" to (st[3] == 1))) }
        sh.body.addView(lb, Ui.lp(this, 8))
        // colour match: the other cameras follow this one's colours
        sh.body.addView(Ui.btn(this, "⭐  " + t("Use as colour reference", "Jadikan rujukan warna") + if (cmRef == s.id) " ✓" else "") { cmRef = s.id; toast(t("Other cameras now match ", "Kamera lain kini ikut warna ") + s.name); sh.dialog.dismiss() }, Ui.lp(this, 8))
        sh.body.addView(Ui.btn(this, "🎯  " + t("Auto focus", "Fokus automatik")) { st[3] = 0; paintL(); send(mapOf("op" to "auto")); toast(t("Auto focus", "Fokus automatik")) }, Ui.lp(this, 14))
        sh.body.addView(Ui.hint(this, t("Tip: long-press a camera to open this.", "Tip: tekan lama pada kamera untuk buka ini.")))
        sh.dialog.show()
    }
    private val camState = HashMap<String, IntArray>(); private var sTorch = false
    private fun tap(s: Src) {
        lastSwitch = System.currentTimeMillis()
        if (layout == "full" || s.track == null) { setMain(s); return }
        if (s === mainSrc) { val o = secSrc; if (o != null) { setSecond(null); setMain(o); setSecond(s) } }
        else setSecond(s)
    }

    private fun removeSrc(id: String) {
        val s = srcs.firstOrNull { it.id == id } ?: return
        if (s.local) return
        srcs.remove(s)
        s.data?.close(); s.media?.close()
        s.tileView?.let { v -> s.track?.removeSink(v); v.release() }
        tiles.removeView(s.tile)
        if (secSrc === s) setSecond(null)
        if (mainSrc === s) { s.track?.let { tr -> try { tr.removeSink(prog.mainSink) } catch (e: Exception) {} }; mainSrc = null; srcs.firstOrNull { it.track != null }?.let { setMain(it) } }
        pickSecond(); toast(s.name + t(" left", " keluar")); paintCode()
    }

    /* Auto by voice: every 0.3 s read how loud each camera phone's microphone is; go to the one clearly talking (held ~0.9 s), keep each angle at least 1.5 s */
    private var voiceOn = false; private var voiceLead: Src? = null; private var voiceN = 0
    private fun voiceLoop() {
        if (voiceOn) return; voiceOn = true
        val tick = object : Runnable { override fun run() {
            if (stopped || sp.getInt("auto", 0) != -2) { voiceOn = false; srcs.forEach { it.voice = 0f }; return }
            srcs.forEach { s -> val pc = s.media?.pc ?: return@forEach
                try { pc.getStats { rep -> var lv = -1.0
                    for (st in rep.statsMap.values) { if (st.type != "inbound-rtp" && st.type != "track") continue
                        if (st.members["kind"] != "audio") continue; (st.members["audioLevel"] as? Number)?.let { lv = maxOf(lv, it.toDouble()) } }
                    if (lv >= 0) s.voice = s.voice * 0.5f + lv.toFloat() * 0.5f } } catch (e: Exception) {} }
            val m = mainSrc; val l = srcs.filter { it.track != null && !it.local }
            val best = l.maxByOrNull { it.voice }
            if (best != null && best !== m && best.voice > 0.02f && best.voice > (m?.voice ?: 0f) * 1.4f) {
                if (voiceLead === best) voiceN++ else { voiceLead = best; voiceN = 1 }
                if (voiceN >= 3 && System.currentTimeMillis() - lastSwitch >= 1500L) { lastSwitch = System.currentTimeMillis(); voiceN = 0; setMain(best) }
            } else { voiceLead = null; voiceN = 0 }
            main.postDelayed(this, 300) } }
        main.post(tick)
    }
    /* 📣 Cue: a big word on the camera phones, e.g. "Zoom", "Smile", "Ready", "Cut" */
    private fun cueSheet() {
        val cams = srcs.filter { !it.local && it.data != null }
        if (cams.isEmpty()) { toast(t("Connect a camera phone first", "Sambung telefon Kamera dahulu")); return }
        val s = Ui.sheet(this, "📣 " + t("Cue", "Isyarat")); Ui.seeThrough(s)
        var toAll = sp.getBoolean("cueAll", true)
        val tr = LinearLayout(this); tr.orientation = LinearLayout.HORIZONTAL; val tb = ArrayList<Button>()
        for ((v, l) in listOf(true to t("All phones", "Semua telefon"), false to t("Live angle", "Sudut aktif"))) {
            val b = Ui.pill(this, l, toAll == v) { toAll = v; sp.edit().putBoolean("cueAll", v).apply(); tb.forEachIndexed { j, q -> Ui.setPill(this, q, (j == 0) == toAll) } }
            tb.add(b); tr.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(4, 4, 4, 4) }) }
        s.body.addView(tr)
        val words = listOf("🎬 " + t("Ready", "Sedia"), "▶ " + t("Action", "Mula"), "✂ Cut", "🔍 Zoom", "↔ " + t("Wider", "Jauhkan"), "😊 " + t("Smile", "Senyum"),
            "⬅ " + t("Turn left", "Pusing kiri"), "➡ " + t("Turn right", "Pusing kanan"), "🐢 " + t("Slower", "Perlahan"), "⚡ " + t("Faster", "Laju"), "🔁 " + t("Again", "Ulang"), "👍 " + t("Good", "Bagus"))
        val g = android.widget.GridLayout(this); g.columnCount = 3
        words.forEachIndexed { i, w -> val b = Ui.pill(this, w, false) {
                val m = mapOf("t" to "cue", "v" to w); val to = if (toAll) cams else listOfNotNull(mainSrc?.takeIf { !it.local })
                if (to.isEmpty()) { toast(t("The live angle is this phone", "Sudut aktif ialah telefon ini")); return@pill }
                to.forEach { it.data?.send(m) }; toast("📣 $w") }
            b.maxLines = 1; b.setAutoSizeTextTypeUniformWithConfiguration(9, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            val p = android.widget.GridLayout.LayoutParams(android.widget.GridLayout.spec(i / 3), android.widget.GridLayout.spec(i % 3, 1f)); p.width = 0; p.setMargins(4, 6, 4, 6); g.addView(b, p) }
        s.body.addView(g, Ui.lp(this, 6))
        val own = Ui.input(this, t("Your own word…", "Perkataan sendiri…"), ""); s.body.addView(own, Ui.lp(this, 8))
        s.body.addView(Ui.btn(this, t("Send", "Hantar"), true) { val w = own.text.toString().trim(); if (w.isEmpty()) return@btn
            val to = if (toAll) cams else listOfNotNull(mainSrc?.takeIf { !it.local }); to.forEach { it.data?.send(mapOf("t" to "cue", "v" to w)) }; toast("📣 $w"); own.setText("") }, Ui.lp(this, 6))
    }
    private fun setMain(s: Src) {
        val tr = s.track ?: return
        val old = mainSrc
        if (old === s) { paintTiles(); return }
        if (isoActive && enc != null) cuts.add(recMs() to s.id)   // where the full-quality copy switches angle
        if (secSrc === s) setSecond(null)
        old?.track?.let { o -> try { o.removeSink(prog.mainSink) } catch (e: Exception) {} }
        mainSrc = s
        if (old != null) prog.switched()
        prog.zoomMain = s.zoom; zoomBar.progress = ((s.zoom - 1f) / 3f * 100).toInt()
        tr.addSink(prog.mainSink)
        pickSecond(); paintTiles(); sendLive(); paintChips()
        if (brand.style == "speaker") refreshOverlay()
    }
    private fun setSecond(s: Src?) {
        secSrc?.track?.let { o -> try { o.removeSink(prog.secSink) } catch (e: Exception) {} }
        secSrc = s; prog.clearSecond(); prog.zoomSec = s?.zoom ?: 1f
        s?.track?.addSink(prog.secSink)
        paintTiles()
    }
    private fun pickSecond() {
        if (layout == "full") { if (secSrc != null) setSecond(null); pickExtras(); return }
        if (secSrc == null || secSrc === mainSrc || secSrc?.track == null) setSecond(srcs.firstOrNull { it !== mainSrc && it.track != null })
        pickExtras()
    }
    /* 3-, 4- and 6-camera layouts: the other cameras fill the remaining boxes */
    private val xSrc = arrayOfNulls<Src>(4)
    private fun pickExtras() {
        val need = when (layout) { "g3" -> 1; "g4", "b13" -> 2; "g6" -> 4; else -> 0 }
        val others = srcs.filter { it.track != null && it !== mainSrc && it !== secSrc }
        for (k in 0 until 4) { val want = if (k < need) others.getOrNull(k) else null
            if (xSrc[k] !== want) { xSrc[k]?.track?.let { tr -> try { tr.removeSink(prog.xSinks[k]) } catch (e: Exception) {} }; prog.clearExtra(k); xSrc[k] = want; want?.track?.addSink(prog.xSinks[k]) } }
    }
    private fun paintTiles() { srcs.forEach { s -> s.tile?.background = Ui.round(if (s === mainSrc) Ui.GOLD else if (s === secSrc) 0xFF7FB3FF.toInt() else Ui.CARD, Ui.dp(this, 10f)) } }
    private fun sendLive() { srcs.forEach { s -> s.data?.send(mapOf("t" to "live", "on" to ((s === mainSrc || s === secSrc) && enc != null))) } }

    /* ---------- recording ---------- */
    private fun startRec() {
        if (mainSrc?.track == null) { toast(t("No camera yet", "Belum ada kamera")); return }
        if (resumeFile != null && sp.getInt("lapse", 0) > 0 && Auth.isPro) { toast(t("Timelapse makes a new video — turn it off to continue", "Timelapse buat video baru — tutup dulu untuk sambung")); return }
        cam?.let { Zsl.off(it.capturer, it.front) }   // recording: video only (full speed)
        var nm = brand.title.ifEmpty { "Video" }
        if (sp.getBoolean("story", false)) { val sc = sp.getInt("scene", 1); val tk = sp.getInt("take", 0) + 1; sp.edit().putInt("take", tk).apply(); nm += "_S${sc}T$tk" }
        val f = Store.newFile(this, nm); recFile = f
        val pfd = try { ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_TRUNCATE) } catch (e: Exception) { toast(t("Cannot save here", "Tidak boleh simpan")); return }
        recPfd = pfd
        val lapse = if (Auth.isPro) sp.getInt("lapse", 0) else 0
        val audio = lapse == 0 && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED   // timelapse: no sound
        prog.lapseMs = lapse * 1000L; prog.lapseReset()
        val e = Encoder(W, H, pfd.fileDescriptor, audio, sp.getInt("fsize", 1))
        try { e.start() } catch (x: Exception) { toast(t("Recording failed", "Rakaman gagal")); pfd.close(); return }
        enc = e; prog.attachEncoder(e); phThumb.visibility = View.GONE   // the small photo hides while recording
        val joinFx = resumeFile != null && useStill() && stillReady
        partN = resumeFile?.let { sp.getInt("pc_" + it.name, 1) + 1 } ?: 1
        if (isCustom()) { customStart(e, partN); if (resumeFile != null) stillReady = false }
        else if (joinFx) { prog.dim = 0f; e.vol = 1f; prog.fadeIn(200, 900f, wait = true) } else { fadeIn(e); if (resumeFile != null) stillReady = false }
        if (sp.getBoolean("intro", false)) { prog.setOverlay(brand.card(W, H, false, sp.getString("introSub", "") ?: "")); main.postDelayed({ if (enc === e && !ending) refreshOverlay() }, 3000) }
        recStart = System.currentTimeMillis(); pausedMs = 0; pauseAt = 0; ending = false
        isoStart()
        recBtn.text = "■ " + t("Stop", "Tamat"); pauseBtn.isEnabled = true; pauseBtn.alpha = 1f; paintThumbPause(); qBtn.isEnabled = false
        timeTx.visibility = View.VISIBLE; tick()
        sendLive(); srcs.forEach { it.data?.send(mapOf("t" to "q", "hi" to true)) }
    }
    /* which parts of the brand show now; the picture is redrawn only when that changes */
    private var visKey = ""
    private fun recSec(): Long = if (enc == null) -1 else ((if (pauseAt > 0) pauseAt else System.currentTimeMillis()) - recStart - pausedMs) / 1000
    private fun visTick(force: Boolean = false) {
        val t0 = recSec(); val h = HashSet<String>()
        for (k in listOf("logo", "title", "price", "phone")) when (sp.getString("vis_$k", "on")) {
            "off" -> h.add(k)
            "timed" -> if (t0 >= 0) { val du = sp.getInt("dur_$k", 5); val ev = sp.getInt("every_$k", 0); val show = if (ev > 0) t0 % maxOf(ev, du + 1) < du else t0 < du; if (!show) h.add(k) }
        }
        val key = h.sorted().joinToString(","); if (key != visKey || force) { visKey = key; val old = brand.hidden; brand.hidden = h
            val card = ending || (enc != null && sp.getBoolean("intro", false) && System.currentTimeMillis() - recStart < 3100)   // title / closing card on screen
            if (!card) { if (force || old == h) refreshOverlay() else fadeOverlay(old, h) } }
    }
    /* parts appear and disappear softly: blend the picture without them into the picture with them */
    private var fadeGen = 0
    private fun fadeOverlay(from: Set<String>, to: Set<String>) {
        val gen = ++fadeGen; val w = W; val hh = H
        Thread {
            brand.hidden = from; val a = brand.render(w, hh, look); brand.hidden = to; val b = brand.render(w, hh, look)
            if (a == null || b == null) { main.post { if (gen == fadeGen) refreshOverlay() }; return@Thread }
            val steps = 10; val add = android.graphics.Paint().apply { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.ADD) }
            for (i in 1..steps) {
                if (gen != fadeGen || stopped) return@Thread
                val p = i / steps.toFloat(); val out = android.graphics.Bitmap.createBitmap(w, hh, android.graphics.Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(out)
                c.drawBitmap(a, 0f, 0f, android.graphics.Paint().apply { alpha = ((1 - p) * 255).toInt() }); add.alpha = (p * 255).toInt(); c.drawBitmap(b, 0f, 0f, add)
                prog.setOverlay(out); Thread.sleep(60)
            }
            main.post { if (gen == fadeGen) { brand.speaker = mainSrc?.name ?: ""; prog.setOverlay(b) } }
        }.start()
    }
    private fun visLoop() { if (stopped) return; visTick(); main.postDelayed({ visLoop() }, 250) }
    private fun tick() {
        val e = enc ?: return
        val ms = (if (pauseAt > 0) pauseAt else System.currentTimeMillis()) - recStart - pausedMs
        val s = ms / 1000
        timeTx.text = (if (prog.lapseMs > 0) "⏱ " else "") + String.format(Locale.US, if (e.paused) "‖ %02d:%02d" else "● %02d:%02d", s / 60, s % 60)
        main.postDelayed({ tick() }, 500)
    }
    /* ---------- full quality from every camera ----------
       Each phone records its own camera at 1080p. The Director notes when it switched angles; after recording
       the files come here over Wi-Fi and a sharper copy is put together in the Editor (sound from the Director's video). */
    private class IsoInfo(val name: String) { var start = 0L; var ok = false; var got = false; var tried = false; var size = 0L; var file: File? = null }
    private val isoInfo = HashMap<String, IsoInfo>(); private val clockOff = HashMap<String, Long>(); private val cuts = ArrayList<Pair<Long, String>>()
    private var isoActive = false; private var isoSid = 0L; private var isoRecStart = 0L; private var isoTotalMs = 0L; private var isoProgram: File? = null
    private val isoQ = java.util.concurrent.Executors.newSingleThreadExecutor()
    private var isoOut: java.io.OutputStream? = null; private var isoCur: String? = null; private var isoStep = -1; private var isoWatch: Runnable? = null
    private fun recMs(): Long = (if (pauseAt > 0) pauseAt else System.currentTimeMillis()) - recStart - pausedMs
    private fun isoStart() {
        if (true) return   // the separate full-quality copy is off (not needed; it also costs speed)
        isoActive = true; isoSid = System.currentTimeMillis(); isoRecStart = recStart; cuts.clear(); isoInfo.clear()
        mainSrc?.let { cuts.add(0L to it.id) }
        srcs.forEach { s -> isoInfo[s.id] = IsoInfo(s.name)
            if (s.local) { if (cam != null) Iso.rec = IsoRec(File(Iso.dir(this), "local_$isoSid.mp4")) }
            else { s.data?.send(mapOf("t" to "ping", "a" to System.currentTimeMillis())); s.data?.send(mapOf("t" to "iso", "on" to true, "sid" to isoSid)) } }
    }
    private fun isoStop(program: File?) {
        isoActive = false; isoProgram = program
        val loc = Iso.rec; Iso.rec = null
        loc?.stop { ok -> main.post { isoInfo["local"]?.let { i -> i.ok = ok; i.got = ok; i.tried = true; i.file = loc.file; i.start = loc.startWall } } }
        srcs.filter { !it.local }.forEach { it.data?.send(mapOf("t" to "iso", "on" to false)) }
        if (program == null) return
        if (isoInfo.size > 0) toast(t("🎞 Collecting full-quality video from the cameras… keep the Director open", "🎞 Mengumpul video kualiti penuh dari kamera… jangan tutup Director"))
        main.postDelayed({ isoNext() }, 4000)
    }
    private fun isoNext() {
        val id = isoInfo.entries.firstOrNull { (k, i) -> i.ok && !i.tried && srcs.any { it.id == k && !it.local && it.data != null } }?.key
        if (id == null) { isoBuild(); return }
        val i = isoInfo[id]!!; i.tried = true; isoCur = id; isoStep = -1
        val f = File(Iso.dir(this), "cam_${id.take(12)}_$isoSid.mp4"); i.file = f
        isoOut = try { java.io.BufferedOutputStream(java.io.FileOutputStream(f), 512 * 1024) } catch (e: Exception) { null }
        srcs.firstOrNull { it.id == id }?.data?.send(mapOf("t" to "isoGet", "sid" to isoSid)); isoArm()
    }
    private fun isoArm() { isoWatch?.let { main.removeCallbacks(it) }; isoWatch = Runnable { isoWatch = null; isoEndFor(isoCur ?: return@Runnable, false) }.also { main.postDelayed(it, 25_000) } }
    private fun isoPart(s: Src, m: Map<String, Any?>) {
        if (s.id != isoCur) return
        val d = m["d"] as? ByteArray ?: return; val i = (m["i"] as? Number)?.toInt() ?: 0; val n = (m["n"] as? Number)?.toInt() ?: 1
        val o = isoOut; isoQ.execute { try { o?.write(d) } catch (e: Exception) {} }
        isoArm(); val step = i * 4 / maxOf(1, n)
        if (step != isoStep) { isoStep = step; toast("🎞 " + s.name + ": " + (step * 25) + "%") }
    }
    private fun isoEnd(s: Src, ok: Boolean) { if (s.id == isoCur) isoEndFor(s.id, ok) }
    private fun isoEndFor(id: String, ok: Boolean) {
        isoWatch?.let { main.removeCallbacks(it) }; isoWatch = null
        val o = isoOut; isoOut = null; isoCur = null
        isoQ.execute { try { o?.close() } catch (e: Exception) {}
            main.post { isoInfo[id]?.let { i -> i.got = ok && (i.file?.length() ?: 0L) > 0; if (!i.got) i.file?.delete() }
                if (ok) srcs.firstOrNull { it.id == id }?.data?.send(mapOf("t" to "isoGot", "sid" to isoSid))
                isoNext() } }
    }
    /* the sharper copy: the same cuts as the Director's video, each part from that camera's own file */
    private fun isoBuild() {
        val prog0 = isoProgram ?: return; isoProgram = null
        val total = isoTotalMs; val clips = ArrayList<Clip>(); var used = 0
        for (k in cuts.indices) {
            val (t0, id) = cuts[k]; val t1 = if (k + 1 < cuts.size) cuts[k + 1].first else total
            if (t1 - t0 < 100) continue
            val inf = isoInfo[id]; val f = inf?.file
            val c = if (inf != null && inf.got && f != null && f.exists()) { used++; val a = maxOf(0L, t0 - (inf.start - isoRecStart)) * 1000; Clip(f, a, a + (t1 - t0) * 1000, false) }
                else Clip(prog0, t0 * 1000, t1 * 1000, false)   // no full-quality file for this part: the Director's own picture
            c.vol = 0f; clips.add(c)
        }
        if (used == 0 || clips.isEmpty()) { if (isoInfo.isNotEmpty()) toast(t("Full-quality files did not arrive — your video is saved as usual.", "Fail kualiti penuh tidak sampai — video anda tetap disimpan seperti biasa.")); return }
        // sound: the Director's (default) or one camera phone's own mic (e.g. the phone closest to the stove)
        val mics = isoInfo.entries.filter { (k, i) -> k != "local" && i.got && i.file?.exists() == true }
        fun save(pick: Int) {
            val snd = if (pick <= 0) Sound("rec", 0L, total * 1000).also { it.file = prog0.absolutePath; it.vol = 1f; it.fade = false }
                else { val i = mics[pick - 1].value; val off = maxOf(0L, i.start - isoRecStart); Sound("rec", off * 1000, (off + total) * 1000).also { it.file = i.file!!.absolutePath; it.vol = 1f; it.fade = false } }
            val id = "iso_$isoSid"; val nm = brand.title.ifEmpty { "Video" } + " HD"
            try { Drafts.save(this, id, nm, "", W, H, 1f, clips, emptyList(), listOf(snd)) } catch (e: Exception) { toast(t("Could not build the HD copy", "Versi HD tak dapat dibina")); return }
            if (isFinishing) return
            AlertDialog.Builder(this).setTitle("🎞 " + t("HD copy ready", "Versi HD siap"))
                .setPositiveButton(t("Open Editor", "Buka Editor")) { _, _ -> startActivity(Intent(this, EditorActivity::class.java).putExtra("draft", id)) }
                .setNegativeButton(t("Later (Drafts)", "Nanti (Draf)"), null).show()
        }
        if (mics.isEmpty() || isFinishing) { save(0); return }
        var pick = 0
        AlertDialog.Builder(this).setTitle("🎤 " + t("Sound from", "Bunyi dari"))
            .setSingleChoiceItems((listOf(t("Director", "Pengarah")) + mics.map { it.value.name }).toTypedArray(), 0) { _, w -> pick = w }
            .setPositiveButton("OK") { _, _ -> save(pick) }.setCancelable(false).show()
    }
    private fun togglePause() {
        val e = enc ?: return
        if (fading) return
        if (!e.paused && needFo() && !fadeOutDone) { fadeOut { togglePause(); prog.dim = 0f }; return }
        if (isoActive) { val p = !e.paused; Iso.rec?.let { if (p) it.pause() else it.resume() }; srcs.forEach { it.data?.send(mapOf("t" to "iso", "pause" to p)) } }
        if (e.paused) { partN++; if (isCustom()) customStart(e, partN) else if (useStill()) { prog.dim = 0f; e.vol = 1f; prog.fadeIn(200, 900f, wait = true) } else fadeIn(e); e.resume(); pausedMs += System.currentTimeMillis() - pauseAt; pauseAt = 0; pauseBtn.text = "‖ " + t("Pause", "Jeda") }
        else { if (useStill()) prog.holdLast(); e.pause(); pauseAt = System.currentTimeMillis(); pauseBtn.text = "▶ " + t("Resume", "Sambung") }
    }
    /* fade in / out of a recording (picture to black and sound), set in Settings */
    /* with a fade in/out set, a continued part simply fades up from black: no picture of the last moment */
    private fun useStill() = trans != "cut" && trans != "none"
    /* Custom: for video part 1..10 its own start effect and end (none / black / white); part 11+ uses part 10 */
    private var partN = 1
    private fun isCustom() = trans == "custom"
    private fun tcList(): MutableList<String> { val l = (sp.getString("tc", "") ?: "").split(",").toMutableList()
        while (l.size < 20) l.add(if (l.size % 2 == 0) "fade" else "black"); return l }
    private fun cStart(n: Int) = tcList()[(n - 1).coerceIn(0, 9) * 2]
    private fun cEnd(n: Int) = tcList()[(n - 1).coerceIn(0, 9) * 2 + 1]
    /* with a switch effect on, parts join smoothly: no dark fade at the end of a part (Custom keeps its own ends) */
    private fun needFo() = if (isCustom()) cEnd(partN) != "none" else recFo() > 0 && !useStill()
    /* start of part n with the Custom effect; the earlier part ended with its own end (black/white/none) */
    private fun customStart(e: Encoder, n: Int) {
        prog.dimWhite = false; prog.dim = 0f; e.vol = 1f
        val st = cStart(n); val pe = if (n > 1) cEnd(n - 1) else "black"
        if (st == "none") return
        prog.fadeIn(if (pe != "none") 0 else 200, 900f, wait = true, black = pe == "black", white = pe == "white", fx = st)
    }   // a part ends with its fade; the next part starts with the switch effect
    private fun recFi() = sp.getFloat("recFi", 0f); private fun recFo() = sp.getFloat("recFo", 0f)
    private var fading = false; private var fadeOutDone = false
    private fun ramp(up: Boolean, sec: Float, done: () -> Unit) {
        val t0 = System.currentTimeMillis(); val ms = (sec * 1000).toLong().coerceAtLeast(50)
        fun step() { val p = ((System.currentTimeMillis() - t0).toFloat() / ms).coerceIn(0f, 1f); val g = if (up) p else 1 - p
            prog.dim = 1 - g; enc?.vol = g; if (p < 1f) main.postDelayed({ step() }, 30) else done() }
        step()
    }
    private fun fadeIn(e: Encoder) { val fi = recFi(); if (fi <= 0f) { prog.dim = 0f; e.vol = 1f; return }; prog.dim = 1f; e.vol = 0f; ramp(true, fi) { } }
    private fun fadeOut(then: () -> Unit) {
        val e = enc
        val fo = if (isCustom()) (if (cEnd(partN) == "none") 0f else recFo().takeIf { it > 0f } ?: 0.8f) else if (useStill()) 0f else recFo()
        prog.dimWhite = isCustom() && cEnd(partN) == "white"
        if (fo <= 0f || e == null || e.paused || fadeOutDone) { fadeOutDone = false; then(); return }
        fading = true; ramp(false, fo) { fading = false; fadeOutDone = true; then(); fadeOutDone = false }
    }
    private fun stopRec() {
        val e = enc ?: return
        if (ending || fading) return
        if (sp.getBoolean("outro", false)) {
            ending = true; if (e.paused) togglePause()
            prog.setOverlay(brand.card(W, H, true, sp.getString("outroTxt", "") ?: ""))
            recBtn.text = t("Closing…", "Penutup…"); recBtn.isEnabled = false
            main.postDelayed({ fadeOut { finishStop(e); prog.dim = 0f } }, 3000)
        } else fadeOut { finishStop(e); prog.dim = 0f }
    }
    private fun finishStop(e: Encoder) {
        recBtn.isEnabled = false; recBtn.text = t("Saving…", "Menyimpan…")
        isoTotalMs = recMs()
        prog.detachEncoder { e.stop { ok -> main.post { prog.lapseMs = 0L; finishRec(ok) } } }
    }
    private fun finishRec(ok: Boolean) {
        enc = null; ending = false; refreshOverlay(); refreshThumb()
        try { recPfd?.close() } catch (e: Exception) {}
        recPfd = null
        val part = recFile; recFile = null
        if (!ok) part?.delete()
        if (isoActive) isoStop(if (ok) part else null)
        val base = resumeFile
        if (ok) (base ?: part)?.let { sp.edit().putInt("pc_" + it.name, partN).apply() }   // how many parts the video has (Custom effects)
        if (ok && base != null && part != null) joinInto(base, part)
        if (ok && base == null && part != null && guiding) main.postDelayed({ guidePartDone(part) }, 300)
        if (resumeFile != null && useStill()) { prog.holdLast(); stillReady = true }
        recBtn.isEnabled = true; recBtn.text = "● " + t("Start Recording", "Mula Rakam"); pauseBtn.isEnabled = false; pauseBtn.alpha = 0.5f; pauseBtn.text = "‖ " + t("Pause", "Jeda"); main.postDelayed({ refreshThumb() }, 1500); qBtn.isEnabled = true
        timeTx.visibility = View.GONE
        sendLive(); srcs.forEach { it.data?.send(mapOf("t" to "q", "hi" to false)) }
        toast(if (ok) t("✅ Saved in Videos. Tap Save to Phone for your gallery.", "✅ Disimpan dalam Video. Tekan Simpan ke Telefon untuk galeri.") else t("Recording failed", "Rakaman gagal"))
    }

    /* Continue: the new part is added to the end of the earlier video, which keeps its name */
    private fun joinInto(base: File, part: File) {
        toast(t("Adding to the same video…", "Menambah ke video yang sama…"))
        joinQ.execute {
            val tmp = File(base.parentFile, "tmp_" + base.name)
            val ok = try { ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_TRUNCATE).use { Joiner.join(this, listOf(Uri.fromFile(base), Uri.fromFile(part)), it.fileDescriptor) } } catch (e: Exception) { false }
            if (ok) { base.delete(); part.delete(); tmp.renameTo(base) } else tmp.delete()
            if (ok) main.post { toast(t("Added — one longer video", "Ditambah — satu video lebih panjang")) }
            // different settings (e.g. the video was edited): make it again as one video (takes about as long as the video)
            else main.post { toast(t("Joining… (about the video length)", "Menggabung… (lebih kurang panjang video)"))
                val tmp2 = File(base.parentFile, "tmp2_" + base.name)
                Joiner.reencode(this, listOf(base, part), tmp2) { ok2 -> joinQ.execute {
                    if (ok2 && tmp2.length() > 0) { base.delete(); part.delete(); tmp2.renameTo(base) } else tmp2.delete()
                    main.post { toast(if (ok2) t("Added — one longer video", "Ditambah — satu video lebih panjang") else t("Could not join; the new part is kept as its own video", "Gagal gabung; bahagian baru disimpan berasingan")) } } } }
        }
    }

    private fun focusAt(stage: FrameLayout, x: Float, y: Float, auto: Boolean) {
        val s = mainSrc ?: return
        val pv = mainSv; val w = (pv?.width ?: stage.width).toFloat(); val hh = (pv?.height ?: stage.height).toFloat(); if (w <= 0 || hh <= 0) return
        var u = (x - (pv?.left ?: 0)) / w; var v = (y - (pv?.top ?: 0)) / hh
        if (u < 0 || u > 1 || v < 0 || v > 1) return
        u = 0.5f + (u - 0.5f) / s.zoom; v = 0.5f + (v - 0.5f) / s.zoom
        if (s.local) { val c = cam ?: return; if (!Focus.tap(c.capturer, u, v, c.front, auto)) { toast(t("This camera cannot focus by tap", "Kamera ini tidak boleh fokus dengan tekan")); return } }
        else { val d = s.data ?: return; d.send(if (auto) mapOf("t" to "cc", "op" to "auto") else mapOf("t" to "cc", "op" to "at", "v" to mapOf("x" to u.toDouble(), "y" to v.toDouble()))) }
        if (auto) toast(t("Auto focus", "Fokus automatik")) else Focus.ring(stage, x, y)
    }

    /* continuing a video: the new part keeps that video's shape (9:16 or 16:9) whatever way the phone is held, so the two can join */
    private var resumeFmt: String? = null; private var resumeHd: Boolean? = null
    private fun lockResumeFmt() {
        val f = resumeFile ?: run { resumeFmt = null; return }
        Thread {
            var big = false
            val l = try { val r = android.media.MediaMetadataRetriever(); r.setDataSource(f.absolutePath)
                val w = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val h = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val ro = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0; r.release()
                if (w <= 0 || h <= 0) null else { big = maxOf(w, h) >= 1900; if (ro == 90 || ro == 270) h > w else w > h } } catch (e: Exception) { null }
            if (l != null) main.post { if (enc != null || resumeFile != f) return@post
                resumeFmt = if (l) "l" else "p"; val hdWas = hdNow; resumeHd = big
                if (l != land || hdWas != big) { if (l != land) sp.edit().putString("fmt", resumeFmt).apply(); prog.resize(W, H); sendFmt(); arrangeNow(); fitSv(); stillReady = false; loadStill() } }
        }.start()
    }
    private val joinQ = java.util.concurrent.Executors.newSingleThreadExecutor()
    private var stillReady = false
    /* the last picture of the video being continued, so the new part starts with the switch effect */
    private fun loadStill() {
        if (!useStill()) return
        val f = resumeFile ?: return
        Thread {
            val b = try { val r = android.media.MediaMetadataRetriever(); r.setDataSource(f.absolutePath)
                val d = (r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) * 1000
                var fr = r.getFrameAtTime(maxOf(0L, d - 50_000), android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: r.getFrameAtTime(maxOf(0L, d - 50_000))
                // the part ended faded to black/white: take the real picture from just before the fade
                if (fr != null && d > 1_600_000) { val sm = android.graphics.Bitmap.createScaledBitmap(fr, 16, 16, true); var m = 0L
                    for (y in 0 until 16) for (x in 0 until 16) { val c = sm.getPixel(x, y); m += android.graphics.Color.red(c) + android.graphics.Color.green(c) + android.graphics.Color.blue(c) }
                    val lum = m / (256f * 765f); if (lum < 0.06f || lum > 0.94f) { val f2 = r.getFrameAtTime(d - 1_300_000, android.media.MediaMetadataRetriever.OPTION_CLOSEST); if (f2 != null) fr = f2 } }
                r.release()
                fr?.let { android.graphics.Bitmap.createScaledBitmap(it, W, H, true) } } catch (e: Exception) { null }
            if (b != null) main.post { prog.fromStill(b); stillReady = true }
        }.start()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
