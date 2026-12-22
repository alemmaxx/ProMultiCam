package com.promulticam.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.promulticam.app.Ui.t
import org.json.JSONObject
import org.webrtc.AudioTrack
import java.io.File
import org.webrtc.MediaStreamTrack
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

/* Camera phone: sends its picture and sound to a Director (web or native) using the 6-digit Studio ID */
class CameraActivity : AppCompatActivity(), PeerSignal.Listener, PeerLink.Cb {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var setup: LinearLayout
    private lateinit var live: FrameLayout
    private lateinit var view: SurfaceViewRenderer
    private lateinit var codeIn: EditText
    private lateinit var labelIn: EditText
    private lateinit var status: TextView
    private lateinit var onAir: TextView; private lateinit var liveRing: View; private lateinit var labelChip: TextView; private lateinit var usingTx: TextView
    private lateinit var scanBox: FrameLayout
    @Volatile private var scanning = false
    private var lastScan = 0L
    private lateinit var tpBox: FrameLayout
    private lateinit var tpTx: TextView
    private var tpY = 0f; private var tpRun = false; private var tpSpd = 4f; private var tpLast = 0L
    private var cam: Rtc.Cam? = null
    private var mic: AudioTrack? = null
    private var sig: PeerSignal? = null
    private var dataLink: PeerLink? = null
    private var mediaLink: PeerLink? = null
    private var target = ""
    private var stopped = false
    private var kicked = false
    private val sp by lazy { getSharedPreferences("pmc", Context.MODE_PRIVATE) }

    private val perms = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r[Manifest.permission.CAMERA] == true) startCam() else { toast(t("Camera permission is needed", "Perlu izin kamera")); finish() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Ui.init(this); Rtc.init(this)
        setContentView(buildUi())
        val need = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (need.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }) startCam() else perms.launch(need)
        linkCode(intent)
        turn = Turn(this) { }
    }
    private lateinit var turn: Turn
    override fun onResume() { super.onResume(); if (::turn.isInitialized) turn.enable() }
    override fun onPause() { super.onPause(); if (::turn.isInitialized) turn.disable() }
    /* opened from a shared link: https://promulticam.web.app/join/123456 → join that studio */
    override fun onNewIntent(i: android.content.Intent) { super.onNewIntent(i); linkCode(i) }
    private fun linkCode(i: android.content.Intent?) {
        val c = i?.data?.let { Regex("(\\d{6})").find(it.toString())?.value } ?: return
        codeIn.setText(c); tryJoin(0)
    }
    private fun tryJoin(n: Int) { if (target.isNotEmpty() || isFinishing) return; if (cam != null || n > 10) join() else main.postDelayed({ tryJoin(n + 1) }, 400) }

    override fun onDestroy() {
        Iso.rec?.let { r -> Iso.rec = null; r.stop { } }
        super.onDestroy(); stopped = true; main.removeCallbacksAndMessages(null)
        dataLink?.close(); mediaLink?.close(); sig?.close()
        cam?.let { it.track.removeSink(view); it.stop() }; mic?.dispose(); view.release()
    }

    private fun buildUi(): View {
        val root = FrameLayout(this); root.setBackgroundColor(Color.BLACK)
        view = SurfaceViewRenderer(this)
        root.addView(view, FrameLayout.LayoutParams(-1, -1))
        // tap = focus there; hold = auto focus again
        val tapper = android.view.GestureDetector(this, object : android.view.GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: android.view.MotionEvent) = true
            override fun onSingleTapUp(e: android.view.MotionEvent): Boolean { val c = cam ?: return true
                if (Focus.tap(c.capturer, e.x / root.width, e.y / root.height, false)) Focus.ring(root, e.x, e.y); return true }
            override fun onLongPress(e: android.view.MotionEvent) { val c = cam ?: return; Focus.tap(c.capturer, 0.5f, 0.5f, c.front, true); toast(t("Auto focus", "Fokus automatik")) }
        })
        view.setOnTouchListener { _, e -> tapper.onTouchEvent(e) }
        live = FrameLayout(this)
        val d = Ui.dp(this, 14f).toInt(); val px = { n: Int -> Ui.px(this, n) }
        fun glass(r: Float) = Ui.round(0x730C0C0C, Ui.dp(this, r), 0x29FFFFFF, px(1))
        // red frame round the picture while the Director uses this camera
        liveRing = View(this); liveRing.background = Ui.round(0, 0f, 0xFFE5383B.toInt(), px(5)); liveRing.visibility = View.GONE
        live.addView(liveRing, FrameLayout.LayoutParams(-1, -1))
        // top: connected · studio, and LIVE
        val sp0 = LinearLayout(this); sp0.gravity = Gravity.CENTER_VERTICAL; sp0.background = glass(20f); sp0.setPadding(px(14), 0, px(14), 0)
        sp0.addView(View(this).apply { background = Ui.round(0xFF6FD4A8.toInt(), Ui.dp(this@CameraActivity, 4f)) }, LinearLayout.LayoutParams(px(8), px(8)))
        status = Ui.label(this, "", 13f, Color.WHITE, true); status.setPadding(px(8), 0, 0, 0); status.maxLines = 1; sp0.addView(status)
        live.addView(sp0, FrameLayout.LayoutParams(-2, px(40), Gravity.TOP or Gravity.START).apply { leftMargin = px(16); topMargin = px(18); rightMargin = px(96) })
        onAir = Ui.label(this, "● LIVE", 13f, Color.WHITE, true); onAir.gravity = Gravity.CENTER; onAir.letterSpacing = 0.08f; onAir.setPadding(px(14), 0, px(14), 0)
        onAir.background = Ui.round(0xFFE5383B.toInt(), Ui.dp(this, 20f)); onAir.visibility = View.GONE
        live.addView(onAir, FrameLayout.LayoutParams(-2, px(40), Gravity.TOP or Gravity.END).apply { rightMargin = px(16); topMargin = px(18) })
        // the angle label
        labelChip = Ui.label(this, "", 13f, 0xFFE6C27A.toInt(), true); labelChip.gravity = Gravity.CENTER; labelChip.background = glass(17f); labelChip.setPadding(px(12), 0, px(12), 0)
        live.addView(labelChip, FrameLayout.LayoutParams(-2, px(34), Gravity.TOP or Gravity.START).apply { leftMargin = px(16); topMargin = px(70) })
        locBtn = Ui.label(this, "", 12f, Color.WHITE, true); locBtn.gravity = Gravity.CENTER; locBtn.background = glass(17f); locBtn.setPadding(px(12), 0, px(12), 0); locBtn.setOnClickListener { toggleLoc() }
        live.addView(locBtn, FrameLayout.LayoutParams(-2, px(34), Gravity.TOP or Gravity.END).apply { rightMargin = px(16); topMargin = px(70) })
        locTx = Ui.label(this, "", 12f, Color.WHITE); locTx.background = Ui.round(0x8C0C0C0C.toInt(), Ui.dp(this, 14f)); locTx.setPadding(px(10), px(5), px(10), px(5)); locTx.visibility = View.GONE
        live.addView(locTx, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { leftMargin = px(16); topMargin = px(112) })
        paintLoc()
        usingTx = Ui.label(this, t("The Director is using this camera", "Pengarah sedang guna kamera ini"), 13f, 0xBFFFFFFF.toInt()); usingTx.setShadowLayer(6f, 0f, 1f, Color.BLACK); usingTx.visibility = View.GONE
        live.addView(usingTx, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = (resources.displayMetrics.heightPixels * 0.39f).toInt() })
        // bottom: leave · auto focus · front/back
        val bar = LinearLayout(this); bar.gravity = Gravity.CENTER_VERTICAL
        val out = Ui.label(this, t("Leave", "Keluar"), 14f, 0xFFFF8A80.toInt(), true); out.gravity = Gravity.CENTER; out.background = glass(26f); out.setPadding(px(18), 0, px(18), 0)
        out.setOnClickListener { finish() }
        bar.addView(out, LinearLayout.LayoutParams(-2, px(52)))
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val vs = android.widget.ImageView(this); vs.setImageResource(R.drawable.ic_palette); vs.setColorFilter(Color.WHITE); vs.background = glass(26f); val vp = px(14); vs.setPadding(vp, vp, vp, vp)
        vs.contentDescription = t("Visual style", "Gaya visual"); vs.setOnClickListener { lookPick() }
        bar.addView(vs, LinearLayout.LayoutParams(px(52), px(52)).apply { rightMargin = px(12) })
        val af = Ui.label(this, "AF", 14f, Color.WHITE, true); af.gravity = Gravity.CENTER; af.background = glass(26f); af.contentDescription = t("Auto focus", "Fokus automatik")
        af.setOnClickListener { val c = cam ?: return@setOnClickListener; Focus.tap(c.capturer, 0.5f, 0.5f, c.front, true); toast(t("Auto focus", "Fokus automatik")) }
        bar.addView(af, LinearLayout.LayoutParams(px(52), px(52)))
        val fl = android.widget.ImageView(this); fl.setImageResource(R.drawable.ic_flip); fl.setColorFilter(Color.WHITE); fl.background = glass(26f); val pp = px(13); fl.setPadding(pp, pp, pp, pp)
        fl.contentDescription = t("Front / back camera", "Tukar kamera"); fl.setOnClickListener { cam?.let { it.flip(); view.setMirror(it.front) } }
        bar.addView(fl, LinearLayout.LayoutParams(px(52), px(52)).apply { leftMargin = px(12) })
        live.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { leftMargin = px(24); rightMargin = px(24); bottomMargin = px(64) })
        live.addView(Ui.label(this, t("Recording is made on the Director's phone", "Rakaman dibuat di phone Pengarah"), 12f, 0xB3FFFFFF.toInt()).apply { setShadowLayer(6f, 0f, 1f, Color.BLACK) },
            FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = px(30) })
        // teleprompter: the script scrolls here only, never in the video
        tpBox = FrameLayout(this); tpBox.setBackgroundColor(0xB0000000.toInt()); tpBox.visibility = View.GONE; tpBox.clipChildren = true
        tpTx = Ui.label(this, "", 30f, Color.WHITE, true); tpTx.setPadding(d * 2, 0, d * 2, 0)
        tpBox.addView(tpTx, FrameLayout.LayoutParams(-1, -2))
        tpBox.setOnClickListener { tpRun = !tpRun; if (tpRun) tpTick() }
        live.addView(tpBox, FrameLayout.LayoutParams(-1, (resources.displayMetrics.heightPixels * 0.38f).toInt(), Gravity.TOP).apply { topMargin = d * 6 })
        live.visibility = View.GONE
        root.addView(live, FrameLayout.LayoutParams(-1, -1))

        setup = LinearLayout(this); setup.orientation = LinearLayout.VERTICAL; setup.setPadding(Ui.px(this, 18), Ui.px(this, 20), Ui.px(this, 18), Ui.px(this, 20)); setup.background = Tabs.PageBg(this)
        val px2 = { n: Int -> Ui.px(this, n) }
        setup.addView(Ui.label(this, "‹  " + t("Back", "Kembali"), 14f, 0xFF8A8A8A.toInt(), true).apply { setOnClickListener { finish() } })
        setup.addView(Ui.label(this, t("EXTRA CAMERA", "KAMERA TAMBAHAN"), 12f, 0xFFE6C27A.toInt(), true).apply { letterSpacing = 0.15f }, Ui.lp(this, 10))
        setup.addView(Ui.label(this, t("Connect to the Director", "Sambung ke Pengarah"), 28f, Ui.TEXT, true), Ui.lp(this, 4))
        setup.addView(Ui.label(this, t("Type the Director's 6-digit ID or scan the QR.", "Taip ID 6 digit Pengarah atau imbas QR."), 13f, 0xFF9A9A9A.toInt()))
        setup.addView(Ui.label(this, t("Studio ID", "ID Studio"), 12f, 0xFFA89E8E.toInt(), true), Ui.lp(this, 18))
        // six boxes over one hidden number field
        val boxes = FrameLayout(this); val br = LinearLayout(this); val bx = ArrayList<TextView>()
        for (i in 0 until 6) { val b0 = Ui.label(this, "", 24f, Ui.TEXT, true); b0.gravity = Gravity.CENTER; bx.add(b0)
            br.addView(b0, LinearLayout.LayoutParams(0, px2(56), 1f).apply { if (i > 0) leftMargin = px2(6) }) }
        codeIn = Ui.input(this, "", sp.getString("lastCode", "") ?: "", InputType.TYPE_CLASS_NUMBER)
        codeIn.filters = arrayOf(android.text.InputFilter.LengthFilter(6)); codeIn.alpha = 0f; codeIn.isCursorVisible = false
        fun paintBoxes() { val v = codeIn.text.toString(); bx.forEachIndexed { i, b0 -> b0.text = v.getOrNull(i)?.toString() ?: ""
            b0.background = Ui.round(0xFF0F0E0C.toInt(), Ui.dp(this, 14f), if (i < v.length || i == v.length) 0xFFE6C27A.toInt() else 0xFF34302B.toInt(), px2(1)) } }
        codeIn.addTextChangedListener(object : android.text.TextWatcher { override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, e: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, e: Int) {}; override fun afterTextChanged(e: android.text.Editable?) { paintBoxes() } })
        boxes.addView(codeIn, FrameLayout.LayoutParams(-1, px2(56))); boxes.addView(br, FrameLayout.LayoutParams(-1, px2(56)))
        br.setOnClickListener { codeIn.requestFocus(); codeIn.setSelection(codeIn.text.length)
            (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showSoftInput(codeIn, 0) }
        paintBoxes(); setup.addView(boxes, Ui.lp(this, 8))
        val jn = Ui.label(this, t("Join", "Sertai"), 16f, 0xFF111111.toInt(), true); jn.gravity = Gravity.CENTER; jn.background = Ui.round(0xFFE6C27A.toInt(), Ui.dp(this, 16f)); jn.setOnClickListener { join() }
        setup.addView(jn, LinearLayout.LayoutParams(-1, px2(54)).apply { topMargin = px2(14) })
        val orr = LinearLayout(this); orr.gravity = Gravity.CENTER_VERTICAL
        orr.addView(View(this).apply { setBackgroundColor(0xFF2A2722.toInt()) }, LinearLayout.LayoutParams(0, px2(1), 1f))
        orr.addView(Ui.label(this, t("or", "atau"), 12f, 0xFF7A746C.toInt()).apply { setPadding(px2(10), 0, px2(10), 0) })
        orr.addView(View(this).apply { setBackgroundColor(0xFF2A2722.toInt()) }, LinearLayout.LayoutParams(0, px2(1), 1f))
        setup.addView(orr, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px2(16); bottomMargin = px2(16) })
        val qr = Ui.label(this, "▦  " + t("Scan the Director's QR", "Imbas QR Pengarah"), 15f, 0xFFE6C27A.toInt(), true); qr.gravity = Gravity.CENTER
        qr.background = Ui.round(0, Ui.dp(this, 16f), 0xFFE6C27A.toInt(), px2(1)); qr.setOnClickListener { startScan() }
        setup.addView(qr, LinearLayout.LayoutParams(-1, px2(54)))
        setup.addView(Ui.label(this, t("Angle label for this camera", "Label sudut untuk kamera ini"), 12f, 0xFFA89E8E.toInt(), true), Ui.lp(this, 20))
        labelIn = Ui.input(this, t("e.g. Wok, Wide, Side", "cth: Kuali, Jauh, Sisi"), sp.getString("camLabel", "") ?: ""); setup.addView(labelIn, Ui.lp(this, 6))
        setup.addView(Ui.label(this, t("Shown on the Director's screen. e.g. Wok, Wide, Side", "Dipapar di skrin Pengarah. cth: Kuali, Jauh, Sisi"), 12f, 0xFF7A746C.toInt()), Ui.lp(this, 6))
        // QR scanning: the camera picture with a gold frame
        scanBox = FrameLayout(this); scanBox.visibility = View.GONE
        val frame = View(this); frame.background = Ui.round(0, Ui.dp(this, 18f), Ui.GOLD, Ui.px(this, 3))
        scanBox.addView(frame, Ui.fl(Ui.px(this, 240), Ui.px(this, 240), Gravity.CENTER))
        scanBox.addView(Ui.center(Ui.label(this, t("Point at the QR on the Director", "Halakan ke QR di Pengarah"), 15f, Color.WHITE, true)), Ui.fl(-2, -2, Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = Ui.px(this@CameraActivity, 80) })
        scanBox.addView(Ui.btn(this, t("Cancel", "Batal")) { stopScan() }, Ui.fl(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = Ui.px(this@CameraActivity, 40) })
        root.addView(scanBox, Ui.fl(-1, -1))
        root.addView(setup, FrameLayout.LayoutParams(-1, -1))
        return root
    }
    private fun lp(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@CameraActivity, top.toFloat()).toInt() }

    private fun startCam() {
        view.init(Rtc.egl.eglBaseContext, null)
        view.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
        cam = Rtc.camera(this, false, 1920, 1080, "cam")   // full 1080p on this phone (full-quality recording); the live picture is sent at 720p
        cam?.source?.adaptOutputFormat(1280, 720, 720, 1280, 30); Iso.clean(this)
        cam?.track?.addSink(view)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) mic = Rtc.mic("cam")
    }

    private fun join() {
        val code = codeIn.text.toString().filter { it.isDigit() }
        if (code.length != 6) { toast(t("Type the 6-digit Studio ID", "Taip ID Studio 6 digit")); return }
        sp.edit().putString("lastCode", code).putString("camLabel", labelIn.text.toString().trim()).apply()
        target = "pmc2-code-$code"
        setup.visibility = View.GONE; live.visibility = View.VISIBLE; labelChip.text = label()
        (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(codeIn.windowToken, 0)
        connect()
    }
    /* 🎨: choose the visual style; the Director's phone puts it on the picture */
    private fun lookPick() {
        val ls = Looks.ORDERED; val names = ls.map { (if (Ui.ms) it.ms else it.en) + if (it.id !in Looks.BASIC && !Auth.isPro) "  👑" else "" }.toTypedArray()
        androidx.appcompat.app.AlertDialog.Builder(this).setTitle(t("Visual style", "Gaya visual")).setItems(names) { _, i ->
            val l = ls[i]; if (l.id !in Looks.BASIC && !Auth.isPro) { ProGate.need(this); return@setItems }
            val d = dataLink; if (d == null) { toast(t("Not connected yet", "Belum bersambung")); return@setItems }
            d.send(mapOf("t" to "look", "id" to l.id)); toast("🎨 " + names[i]) }.show()
    }
    /* 📍 share this phone's area & town with the Director (off by default) */
    private lateinit var locBtn: TextView; private lateinit var locTx: TextView; private var locNow = ""
    private val locPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) { sp.edit().putBoolean("locOn", true).apply(); sendLoc() } else toast(t("Location not allowed", "Lokasi tidak dibenarkan")); paintLoc() }
    private fun toggleLoc() {
        if (sp.getBoolean("locOn", false)) { sp.edit().putBoolean("locOn", false).apply(); locNow = ""; dataLink?.send(mapOf("t" to "loc", "v" to "")); paintLoc(); return }
        if (Loc.allowed(this)) { sp.edit().putBoolean("locOn", true).apply(); sendLoc(); paintLoc() } else locPerm.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    private fun paintLoc() { val on = sp.getBoolean("locOn", false)
        locBtn.text = "📍 " + t("Location: ", "Lokasi: ") + if (on) t("On", "Hidup") else t("Off", "Mati"); locBtn.setTextColor(if (on) 0xFF6FD4A8.toInt() else Color.WHITE)
        locTx.visibility = if (on && locNow.isNotEmpty()) View.VISIBLE else View.GONE; locTx.text = "📍 $locNow · " + t("shared with the Director", "dikongsi dengan Pengarah") }
    private fun sendLoc() { if (!sp.getBoolean("locOn", false)) return
        Loc.get(this) { a -> if (a != null) { locNow = a; dataLink?.send(mapOf("t" to "loc", "v" to a)) }; paintLoc() } }
    private fun setLive(on: Boolean) { onAir.visibility = if (on) View.VISIBLE else View.GONE; liveRing.visibility = onAir.visibility; usingTx.visibility = onAir.visibility }
    private fun label() = labelIn.text.toString().trim().ifEmpty { Build_name() }
    @Suppress("FunctionName") private fun Build_name() = android.os.Build.MODEL ?: t("Camera", "Kamera")
    private fun via(): String {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val c = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "wifi"
        return if (c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) "data" else "wifi"
    }

    /* ---------- connection ---------- */
    private fun connect() {
        if (stopped || kicked) return
        status.text = t("Connecting…", "Menyambung…")
        dataLink?.close(); mediaLink?.close(); dataLink = null; mediaLink = null
        if (sig?.open == true) { onOpen(sig!!.id); return }
        sig?.close(); sig = PeerSignal(null, this).also { it.connect() }
    }
    override fun onOpen(id: String) {
        val s = sig ?: return
        dataLink = PeerLink(s, target, PeerLink.newId("dc_"), "data", this).also { it.offer(null) }
        main.removeCallbacks(retry); main.postDelayed(retry, 12000)
    }
    private val retry = Runnable { if (dataLink?.let { !it.closed && mediaLink != null } != true) lost() }
    override fun onMsg(type: String, src: String, payload: JSONObject) {
        val cid = payload.optString("connectionId")
        val link = listOfNotNull(dataLink, mediaLink).firstOrNull { it.connectionId == cid } ?: return
        when (type) {
            "ANSWER" -> link.gotAnswer(payload)
            "CANDIDATE" -> link.gotCandidate(payload)
            "LEAVE", "EXPIRE" -> lost()
        }
    }
    override fun onClosed() { if (!stopped) main.postDelayed({ sig = null; connect() }, 3000) }

    override fun onOpen(link: PeerLink) {
        if (link !== dataLink) return
        link.send(mapOf("t" to "hello", "name" to label(), "via" to via()))
        link.send(mapOf("t" to "rot", "v" to 0)); main.postDelayed({ sendLoc() }, 800)
        val s = sig ?: return
        val m = PeerLink(s, target, PeerLink.newId("mc_"), "media", this)
        cam?.let { Rtc.tune(m.pc.addTrack(it.track, listOf("pmc"))) }
        mic?.let { m.pc.addTrack(it, listOf("pmc")) }
        mediaLink = m
        m.offer(JSONObject().put("name", label()).put("via", via()))
        sendBattery()
    }
    override fun onData(link: PeerLink, msg: Map<String, Any?>) {
        when (msg["t"]) {
            // full-quality recording on this phone (asked by the Director); clock check so the angles line up later
            "ping" -> link.send(mapOf("t" to "pong", "a" to msg["a"], "b" to System.currentTimeMillis()))
            "iso" -> isoMsg(link, msg)
            "isoGet" -> isoSend(link, (msg["sid"] as? Number)?.toLong() ?: 0L)
            "isoGot" -> { val f = File(Iso.dir(this), "cam_" + ((msg["sid"] as? Number)?.toLong() ?: 0L) + ".mp4"); f.delete() }
            "welcome" -> status.text = t("Connected", "Bersambung") + " · Studio " + target.removePrefix("pmc2-code-")
            "live" -> setLive(msg["on"] == true)
            "tp" -> tp(msg)
            "cue" -> cue((msg["v"] as? String) ?: "")
            "photo" -> cam?.let { c -> toast(t("📸 HD photo…", "📸 Gambar HD…"))
                Photo.still(this, c, 1920, 1080, mode = (msg["mode"] as? String) ?: "hdr") { j -> if (j == null) link.send(mapOf("t" to "ph", "fail" to true)) else sendPhoto(link, j) } }
            "cc" -> cam?.let { c -> when (msg["op"]) {
                "at" -> { val v = msg["v"] as? Map<*, *>; val x = (v?.get("x") as? Number)?.toFloat() ?: 0.5f; val y = (v?.get("y") as? Number)?.toFloat() ?: 0.5f
                    Focus.tap(c.capturer, x, y, c.front); val r = view.parent as? FrameLayout; if (r != null) Focus.ring(r, x * r.width, y * r.height); Unit }
                "auto" -> { Focus.lock = false; Focus.tap(c.capturer, 0.5f, 0.5f, c.front, true) }
                "eis" -> { Focus.eis = msg["v"] == true; Focus.light(c.capturer, c.front, Focus.torch, Focus.ev); Unit }
                "lock" -> { Focus.lock = msg["v"] == true; Focus.light(c.capturer, c.front, Focus.torch, Focus.ev); Unit }
                // 0.5× ultra-wide lens; tell the Director when this phone has none
                "wide" -> { Focus.wide = msg["v"] == true; Focus.light(c.capturer, c.front, Focus.torch, Focus.ev)
                    if (Focus.wide) main.postDelayed({ link.send(mapOf("t" to "wide", "ok" to Focus.wideOk)) }, 600); Unit }
                // the phone's HDR made this camera slow: keep only the app's backlight fix
                "hdrOff" -> { Focus.hdrBlock = true; Focus.light(c.capturer, c.front, Focus.torch, Focus.ev); Unit }
                // the Director changes this camera: front/back, torch, brightness
                "flip" -> { c.flip(); view.setMirror(c.front); Focus.torch = false; toast(t("Camera switched by the Director", "Kamera ditukar oleh Pengarah")) }
                // backlight fix from the Director: darker exposure + the phone's own HDR when it has it; tell the Director which
                "bl" -> { Focus.backlight(c.capturer, c.front, msg["v"] == true); Unit }
                "light" -> { val on = msg["torch"] == true; val e = (msg["ev"] as? Number)?.toInt() ?: 0
                    main.postDelayed({ Focus.light(c.capturer, c.front, on, e) }, 50); Unit }
                else -> {} }; Unit }
            "full" -> { kicked = true; toast(t("Studio full", "Studio penuh")); main.postDelayed({ finish() }, 3000) }
            "kick" -> { kicked = true; toast(t("Removed by the Director", "Dikeluarkan oleh Pengarah")); main.postDelayed({ finish() }, 1500) }
        }
    }
    override fun onTrack(link: PeerLink, track: MediaStreamTrack) {}
    override fun onClosed(link: PeerLink) { if (link === dataLink || link === mediaLink) lost() }

    private fun lost() {
        if (stopped || kicked) return
        setLive(false); status.text = t("Connection lost — retrying…", "Sambungan putus — cuba semula…")
        main.removeCallbacks(reconnect); main.postDelayed(reconnect, 3000)
    }
    private val reconnect = Runnable { connect() }

    private fun sendBattery() {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return
        val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1); val sc = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        dataLink?.send(mapOf("t" to "stat", "batt" to (lvl * 100 / maxOf(1, sc)), "charging" to (st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL)))
        main.postDelayed({ if (!stopped) sendBattery() }, 60000)
    }

    /* 📣 a big word from the Director for ~2.5 s, with a short buzz */
    private var cueTx: TextView? = null
    private fun cue(w: String) {
        if (w.isEmpty()) return
        val tv = cueTx ?: Ui.label(this, "", 44f, Color.WHITE, true).also { v -> v.gravity = Gravity.CENTER; v.setPadding(Ui.px(this, 24), Ui.px(this, 16), Ui.px(this, 24), Ui.px(this, 16))
            v.background = Ui.round(0xE0C8102E.toInt(), Ui.dp(this, 24f)); (tpBox.parent as? FrameLayout)?.addView(v, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); cueTx = v }
        tv.text = w; tv.visibility = View.VISIBLE; tv.bringToFront(); tv.alpha = 0f; tv.scaleX = 0.7f; tv.scaleY = 0.7f
        tv.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).start()
        try { (getSystemService(VIBRATOR_SERVICE) as? android.os.Vibrator)?.vibrate(android.os.VibrationEffect.createOneShot(120, android.os.VibrationEffect.DEFAULT_AMPLITUDE)) } catch (e: Exception) {}
        main.removeCallbacks(cueHide); main.postDelayed(cueHide, 2600)
    }
    private val cueHide = Runnable { cueTx?.animate()?.alpha(0f)?.setDuration(250)?.withEndAction { cueTx?.visibility = View.GONE }?.start() }
    private fun tp(m: Map<String, Any?>) {
        val cmd = m["cmd"] as? String
        if (cmd == "hide") { tpRun = false; tpBox.visibility = View.GONE; return }
        (m["text"] as? String)?.let { if (it != tpTx.text.toString()) { tpTx.text = it; tpY = tpBox.height * 0.3f } }
        (m["size"] as? Number)?.let { tpTx.textSize = it.toFloat() * 0.9f }
        (m["speed"] as? Number)?.let { tpSpd = it.toFloat() }
        tpBox.visibility = View.VISIBLE
        when (cmd) { "reset" -> { tpY = tpBox.height * 0.3f; tpRun = false }; "pause" -> tpRun = false; "start" -> { tpRun = true; tpLast = 0L; tpTick() } }
        tpTx.translationY = tpY
    }
    private fun tpTick() {
        if (!tpRun || stopped) return
        val now = System.currentTimeMillis(); val dt = if (tpLast == 0L) 16L else minOf(100L, now - tpLast); tpLast = now
        tpY -= tpSpd * 9 * resources.displayMetrics.density * dt / 1000f
        if (tpY < -tpTx.height) tpRun = false
        tpTx.translationY = tpY
        main.postDelayed({ tpTick() }, 16)
    }

    /* ---------- QR scan (reads the Director's QR from this camera's own pictures) ---------- */
    private val qrSink = org.webrtc.VideoSink { f ->
        if (!scanning) return@VideoSink
        val now = System.currentTimeMillis(); if (now - lastScan < 350) return@VideoSink; lastScan = now
        f.retain()
        Thread {
            try {
                val b = f.buffer.toI420() ?: return@Thread
                val w = b.width; val h = b.height; val y = ByteArray(w * h); val src = b.dataY; val st = b.strideY
                for (r in 0 until h) { src.position(r * st); src.get(y, r * w, w) }
                b.release()
                val lum = com.google.zxing.PlanarYUVLuminanceSource(y, w, h, 0, 0, w, h, false)
                val res = com.google.zxing.MultiFormatReader().apply { setHints(mapOf(com.google.zxing.DecodeHintType.POSSIBLE_FORMATS to listOf(com.google.zxing.BarcodeFormat.QR_CODE), com.google.zxing.DecodeHintType.TRY_HARDER to true)) }
                    .decode(com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(lum)))
                val m = Regex("join[=/](\\d{6})").find(res.text) ?: Regex("^(\\d{6})$").find(res.text.trim())
                if (m != null) main.post { if (scanning) { stopScan(); codeIn.setText(m.groupValues[1]); toast(t("Studio found. Tap Join.", "Studio dijumpai. Tekan Sertai.")); join() } }
            } catch (e: Exception) {} finally { f.release() }
        }.start()
    }
    private fun startScan() { cam?.track?.addSink(qrSink); scanning = true; setup.visibility = View.GONE; scanBox.visibility = View.VISIBLE }
    private fun stopScan() { scanning = false; cam?.track?.removeSink(qrSink); scanBox.visibility = View.GONE; if (live.visibility != View.VISIBLE) setup.visibility = View.VISIBLE }

    /* the HD photo goes to the Director in small pieces */
    private var isoSid = 0L
    private fun isoMsg(link: PeerLink, msg: Map<String, Any?>) {
        when {
            msg["on"] == true -> { Iso.rec?.stop { }; isoSid = (msg["sid"] as? Number)?.toLong() ?: System.currentTimeMillis()
                Iso.rec = IsoRec(File(Iso.dir(this), "cam_$isoSid.mp4"), mic != null); toast(t("🎞 Full-quality recording on this phone", "🎞 Rakaman kualiti penuh dalam telefon ini")) }
            msg["on"] == false -> { val r = Iso.rec ?: return; Iso.rec = null; val sid = isoSid
                r.stop { ok -> main.post { link.send(mapOf("t" to "isoDone", "sid" to sid, "ok" to ok, "size" to r.file.length(), "start" to r.startWall)) } } }
            msg["pause"] == true -> Iso.rec?.pause()
            msg["pause"] == false -> Iso.rec?.resume()
        }
    }
    /* the full-quality file to the Director, in small pieces (as fast as the connection allows) */
    private fun isoSend(link: PeerLink, sid: Long) {
        val f = File(Iso.dir(this), "cam_$sid.mp4")
        Thread {
            if (!f.exists()) { link.send(mapOf("t" to "isoEnd", "sid" to sid, "ok" to false)); return@Thread }
            val sz = 48 * 1024; val total = f.length(); val n = ((total + sz - 1) / sz).toInt()
            try { f.inputStream().buffered(256 * 1024).use { inp -> val buf = ByteArray(sz)
                for (i in 0 until n) {
                    var w = 0; while (link.buffered() > 2_000_000 && w < 2000) { Thread.sleep(10); w++ }
                    if (link.closed) return@Thread
                    var got = 0; while (got < sz) { val k = inp.read(buf, got, sz - got); if (k < 0) break; got += k }
                    link.send(mapOf("t" to "isoPart", "sid" to sid, "i" to i, "n" to n, "d" to buf.copyOf(got)))
                } }
                link.send(mapOf("t" to "isoEnd", "sid" to sid, "ok" to true))
            } catch (e: Exception) { link.send(mapOf("t" to "isoEnd", "sid" to sid, "ok" to false)) }
        }.start()
    }
    private fun sendPhoto(link: PeerLink, j: ByteArray) {
        Thread {
            val sz = 48 * 1024; val n = (j.size + sz - 1) / sz; val id = System.currentTimeMillis()
            for (i in 0 until n) {
                var w = 0; while (link.buffered() > 1_000_000 && w < 400) { Thread.sleep(15); w++ }
                if (link.closed) return@Thread
                link.send(mapOf("t" to "ph", "id" to id, "i" to i, "n" to n, "d" to j.copyOfRange(i * sz, minOf(j.size, (i + 1) * sz))))
            }
            main.post { toast(t("📸 HD photo sent", "📸 Gambar HD dihantar")) }
        }.start()
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
