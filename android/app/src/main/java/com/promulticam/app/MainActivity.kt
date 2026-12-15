package com.promulticam.app

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.promulticam.app.Ui.t

/* Home: the same page as the web app — name, Director / Camera, tools, language, log in */
class MainActivity : AppCompatActivity() {
    private val sp by lazy { getSharedPreferences("pmc", Context.MODE_PRIVATE) }
    private lateinit var loginBtn: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.init(this); Auth.init(this)
        builtAdmin = Auth.isAdmin
        // opened from the launcher and already logged in: straight to the camera (short opening screen)
        if (savedInstanceState == null && !intent.getBooleanExtra("tab", false) && Auth.signedIn) { splash(); return }
        build()
        Notifier.schedule(this)
        if (android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7)
    }
    private var builtAdmin = false; private var splashing = false
    override fun onResume() { super.onResume(); if (splashing) return; paintLogin(); Auth.refreshProfile { paintLogin(); if (Auth.isAdmin != builtAdmin) recreate() }; alive = true; window.decorView.removeCallbacks(loopR); checkLoop(); if (System.currentTimeMillis() - lastCloud > 30 * 60_000L) { lastCloud = System.currentTimeMillis(); cloud() } }
    private var lastCloud = 0L   // settings sync: at most every 30 minutes (saves database reads)
    private val loopR = Runnable { checkLoop() }
    /* settings, logos and own templates follow the account to any phone */
    private fun cloud() { if (true) return   // everything stays on this phone only (no copy of settings, logos or templates in the cloud)
        if (!Auth.signedIn) return; Thread { val got = CloudSync.sync(this); if (got) runOnUiThread { if (!isFinishing) { Ui.reloadLang(this); recreate() } } }.start() }
    override fun onPause() { super.onPause(); alive = false }
    private var adminBadge: android.widget.TextView? = null; private var supBadge: android.widget.TextView? = null; private var alive = false
    private var apkBadge: android.widget.TextView? = null
    private fun paintBadges() {
        apkBadge?.let { it.text = "NEW"; it.visibility = if (Notifier.newApk.isNotEmpty()) View.VISIBLE else View.GONE }
        adminBadge?.let { it.text = if (Notifier.waiting > 9) "9+" else Notifier.waiting.toString(); it.visibility = if (Notifier.waiting > 0) View.VISIBLE else View.GONE }
        supBadge?.let { it.text = "1"; it.visibility = if (Notifier.userUnread && !Auth.isAdmin) View.VISIBLE else View.GONE }
    }
    private fun askExit() {
        androidx.appcompat.app.AlertDialog.Builder(this).setMessage(t("Close ProMultiCam?", "Tutup ProMultiCam?"))
            .setPositiveButton(t("Close", "Tutup")) { _, _ -> finishAffinity() }.setNegativeButton(t("Cancel", "Batal"), null).show()
    }
    @Deprecated("back") override fun onBackPressed() { if (Auth.signedIn) Tabs.go(this, Tabs.CAM) else askExit() }
    /* opening screen: logo + name for a moment, then the camera */
    private fun splash() { splashing = true
        val c = this; val root = FrameLayout(c); root.background = Tabs.PageBg(c)
        val col = LinearLayout(c); col.orientation = LinearLayout.VERTICAL; col.gravity = Gravity.CENTER
        val iv = ImageView(c); iv.setImageResource(R.drawable.ic_logo); col.addView(iv, LinearLayout.LayoutParams(Ui.px(c, 150), Ui.px(c, 120)))
        val nm = TextView(c); nm.textSize = 34f; nm.typeface = android.graphics.Typeface.DEFAULT_BOLD; nm.setTextColor(Ui.TEXT)
        nm.text = android.text.SpannableString("ProMultiCam").apply { setSpan(android.text.style.ForegroundColorSpan(Ui.GOLD2), 3, 11, 0) }
        col.addView(nm, Ui.lp(c, 28))
        col.addView(Ui.label(c, t("MULTI-CAM STUDIO", "STUDIO MULTI-KAMERA"), 12f, 0xFFA89E8E.toInt(), true).apply { letterSpacing = 0.25f }, Ui.lp(c, 6))
        root.addView(col, Ui.fl(-1, -1))
        setContentView(root)
        Notifier.schedule(this)
        root.postDelayed({ if (!isFinishing) { Tabs.go(this, Tabs.CAM); finish() } }, 900)
    }
    /* new support messages: notification + count on the Super Admin button, every 60 s while the home screen is open */
    private fun checkLoop() {
        if (!alive) return
        Thread { Notifier.checkSync(this); runOnUiThread { paintBadges() } }.start()
        window.decorView.removeCallbacks(loopR); window.decorView.postDelayed(loopR, 60_000)
    }

    private fun build() {
        val c = this
        val root = FrameLayout(c); root.background = Tabs.PageBg(c)
        val sv = ScrollView(c); val col = LinearLayout(c); col.orientation = LinearLayout.VERTICAL
        col.setPadding(Ui.px(c, 16), Ui.px(c, 22), Ui.px(c, 16), Ui.px(c, 110)); sv.addView(col)
        root.addView(sv, Ui.fl(-1, -1))
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)
        col.addView(Tabs.wordmark(c))
        col.addView(Ui.label(c, t("Account", "Akaun"), 30f, Ui.TEXT, true), Ui.lp(c, 8))

        // account card: who + plan, log in / my account, Super Admin
        val card = LinearLayout(c); card.orientation = LinearLayout.HORIZONTAL; card.gravity = Gravity.CENTER_VERTICAL
        card.background = Ui.round(0xFF15130F.toInt(), Ui.dp(c, 18f), 0xFF2A2722.toInt(), Ui.px(c, 1)); card.setPadding(Ui.px(c, 14), Ui.px(c, 12), Ui.px(c, 12), Ui.px(c, 12))
        val av = ImageView(c); av.setImageResource(R.drawable.ic_user); av.setColorFilter(Ui.GOLD2); av.background = Ui.round(0xFF2A2722.toInt(), Ui.dp(c, 22f)); val ap = Ui.px(c, 10); av.setPadding(ap, ap, ap, ap)
        card.addView(av, LinearLayout.LayoutParams(Ui.px(c, 44), Ui.px(c, 44)))
        val who = LinearLayout(c); who.orientation = LinearLayout.VERTICAL; who.setPadding(Ui.px(c, 12), 0, Ui.px(c, 8), 0)
        whoTx = Ui.label(c, "", 15f, Ui.TEXT, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }; who.addView(whoTx)
        planTx = Ui.label(c, "", 12f, Ui.GOLD2, true); who.addView(planTx)
        card.addView(who, LinearLayout.LayoutParams(0, -2, 1f))
        loginBtn = Ui.btn(c, "") { openAccount() }; loginBtn.textSize = 13f
        card.addView(loginBtn, LinearLayout.LayoutParams(-2, Ui.px(c, 42)))
        col.addView(card, Ui.lp(c, 14))
        if (Auth.isAdmin) {
            val fr = FrameLayout(c); fr.clipChildren = false
            val sb = Ui.btn(c, "👑 Super Admin") { startActivity(Intent(c, AdminActivity::class.java)) }; sb.textSize = 13f; sb.setTextColor(Ui.GOLD)
            fr.addView(sb, Ui.fl(-1, Ui.px(c, 46)))
            val bd = Ui.center(Ui.label(c, "", 11f, Color.WHITE, true)); bd.background = Ui.round(0xFFE5483B.toInt(), Ui.dp(c, 99f), Color.WHITE, Ui.px(c, 2))
            bd.setPadding(Ui.px(c, 5), 0, Ui.px(c, 5), 0); bd.minWidth = Ui.px(c, 22); bd.visibility = View.GONE
            fr.addView(bd, Ui.fl(-2, Ui.px(c, 22), Gravity.TOP or Gravity.END).apply { topMargin = -Ui.px(c, 6); rightMargin = -Ui.px(c, 4) }); adminBadge = bd
            col.addView(fr, Ui.lp(c, 10))
        }
        // device name (shown to the other phones)
        val dn = LinearLayout(c); dn.orientation = LinearLayout.VERTICAL
        dn.background = Ui.round(0xFF15130F.toInt(), Ui.dp(c, 18f), 0xFF2A2722.toInt(), Ui.px(c, 1)); dn.setPadding(Ui.px(c, 14), Ui.px(c, 12), Ui.px(c, 14), Ui.px(c, 14))
        dn.addView(Ui.label(c, t("Device name", "Nama peranti"), 12f, Ui.SUB, true))
        val name: EditText = Ui.input(c, t("e.g. My Kitchen Studio", "cth: Studio Dapur Saya"), sp.getString("devName", "") ?: "")
        name.setOnFocusChangeListener { _, f -> if (!f) sp.edit().putString("devName", name.text.toString().trim()).apply() }
        name.addTextChangedListener(object : android.text.TextWatcher { override fun beforeTextChanged(a: CharSequence?, b: Int, cc: Int, e: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, cc: Int, e: Int) {}; override fun afterTextChanged(e: android.text.Editable?) { sp.edit().putString("devName", e.toString().trim()).apply() } })
        dn.addView(name, Ui.lp(c, 6))
        col.addView(dn, Ui.lp(c, 12))

        // tools (the same as before, plus community, support and language)
        val g = GridLayout(c); g.columnCount = 3
        val tools = listOf(
            Triple(R.drawable.ic_crown, t("Plans", "Pelan")) { Nav.open(this, "pro") },
            Triple(R.drawable.ic_user, t("Account", "Akaun")) { openAccount() },
            Triple(R.drawable.ic_chat, t("Community", "Komuniti")) { Nav.open(this, "lounge") },
            Triple(R.drawable.ic_pulse, t("Device check", "Semak peranti")) { Nav.open(this, "test") },
            Triple(R.drawable.ic_apk, "App Update") { Nav.open(this, "apk") },
            Triple(R.drawable.ic_book, t("Support", "Sokongan")) { Nav.open(this, "support") },
            Triple(R.drawable.ic_link, if (Ui.ms) "Bahasa: BM" else "Language: EN") { Ui.setLang(c, if (Ui.ms) "en" else "ms"); recreate() },
            Triple(R.drawable.ic_info, t("About", "Tentang")) { Nav.open(this, "about") },
            Triple(R.drawable.ic_book, "Manual") { Nav.open(this, "manual") })
        tools.forEachIndexed { i, (ic, l, f) ->
            val tl = LinearLayout(c); tl.orientation = LinearLayout.VERTICAL; tl.gravity = Gravity.CENTER
            tl.background = Ui.round(if (i == 0) 0xFF262117.toInt() else 0xFF15130F.toInt(), Ui.dp(c, 16f), if (i == 0) Ui.GOLD else 0xFF2A2722.toInt(), Ui.px(c, 1))
            tl.setPadding(Ui.px(c, 4), Ui.px(c, 8), Ui.px(c, 4), Ui.px(c, 10))
            val iv = ImageView(c); iv.setImageResource(ic); iv.imageTintList = ColorStateList.valueOf(if (i == 0) Ui.GOLD else 0xFFA89E8E.toInt())
            tl.addView(iv, LinearLayout.LayoutParams(Ui.px(c, 24), Ui.px(c, 24)))
            tl.addView(Ui.center(Ui.label(c, l, 12f, if (i == 0) Ui.GOLD else Ui.TEXT, true)), Ui.lp(c, 6))
            tl.setOnClickListener { f() }
            val cell = FrameLayout(c); cell.addView(tl, Ui.fl(-1, -1))
            if (ic == R.drawable.ic_apk || ic == R.drawable.ic_book) { val bd = Ui.center(Ui.label(c, "", 11f, Color.WHITE, true)); bd.background = Ui.round(0xFFE5483B.toInt(), Ui.dp(c, 99f), Color.WHITE, Ui.px(c, 2))
                bd.setPadding(Ui.px(c, 5), 0, Ui.px(c, 5), 0); bd.minWidth = Ui.px(c, 22); bd.visibility = View.GONE
                cell.addView(bd, Ui.fl(-2, Ui.px(c, 22), Gravity.TOP or Gravity.END).apply { topMargin = Ui.px(c, 4); rightMargin = Ui.px(c, 6) })
                if (ic == R.drawable.ic_apk) apkBadge = bd else supBadge = bd }
            val p = GridLayout.LayoutParams(GridLayout.spec(i / 3), GridLayout.spec(i % 3, 1f)); p.width = 0; p.height = Ui.px(c, 86); p.setMargins(Ui.px(c, 4), Ui.px(c, 4), Ui.px(c, 4), Ui.px(c, 4))
            g.addView(cell, p)
        }
        col.addView(g, Ui.lp(c, 10))
        root.addView(Tabs.bar(this, Tabs.ACCOUNT), Ui.fl(-1, Ui.px(c, 66), Gravity.BOTTOM).apply { val m = Ui.px(c, 12); leftMargin = m; rightMargin = m; bottomMargin = Ui.px(c, 14) })
        setContentView(root)
    }
    private var whoTx: TextView? = null; private var planTx: TextView? = null

    private fun role(dir: Boolean, go: () -> Unit): View {
        val c = this
        val card = LinearLayout(c); card.orientation = LinearLayout.VERTICAL; card.gravity = Gravity.CENTER
        card.background = Ui.round(if (dir) 0x8C1A160C.toInt() else 0x7312100D, Ui.dp(c, 18f), if (dir) Ui.GOLD else 0x55FFFFFF, Ui.px(c, if (dir) 2 else 1))
        val icBox = FrameLayout(c); icBox.background = Ui.round(if (dir) Ui.GOLD else 0xFF1F2733.toInt(), Ui.dp(c, 16f))
        val iv = ImageView(c); iv.setImageResource(if (dir) R.drawable.ic_rec else R.drawable.ic_camera)
        icBox.addView(iv, Ui.fl(Ui.px(c, 34), Ui.px(c, 34), Gravity.CENTER))
        card.addView(icBox, LinearLayout.LayoutParams(Ui.px(c, 68), Ui.px(c, 68)))
        card.addView(Ui.center(Ui.label(c, if (dir) t("DIRECTOR", "PENGARAH") else t("CAMERA", "KAMERA"), 19f, if (dir) Ui.GOLD else 0xFFC9D4E6.toInt(), true)), Ui.lp(c, 14))
        card.addView(Ui.center(Ui.label(c, if (dir) t("Control angles & record.", "Kawal sudut & rakam.") else t("Extra camera.", "Kamera tambahan."), 13f, Ui.TEXT)), Ui.lp(c, 4))
        card.setOnClickListener { go() }
        return card
    }

    /* like the web: the Director needs an account (log in or register) */
    private fun goDirector() {
        if (!Auth.signedIn) { Toast.makeText(this, t("Please log in first", "Sila log masuk dahulu"), Toast.LENGTH_SHORT).show(); openAccount(); return }
        startActivity(Intent(this, DirectorActivity::class.java))
    }

    private fun paintLogin() {
        if (Profiles.changed) { Profiles.changed = false   // another account: start the app again with its own things
            startActivity(Intent(this, MainActivity::class.java).putExtra("tab", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)); return }
        whoTx?.text = if (Auth.signedIn) (Auth.email ?: "") else t("Not logged in", "Belum log masuk"); planTx?.text = if (!Auth.signedIn) t("Log in to use the Director", "Log masuk untuk guna Pengarah") else if (Auth.isAdmin) "Admin" else if (Auth.isPro) "Pro · ${Auth.daysLeft} " + t("day(s) left", "hari lagi") else t("Basic (free)", "Asas (percuma)")
        loginBtn.text = if (Auth.signedIn) t("My account", "Akaun saya") else t("Log in", "Log Masuk") }

    private fun openAccount() {
        if (Auth.signedIn) {
            val s = Ui.sheet(this, t("My account", "Akaun saya"))
            s.body.addView(Ui.label(this, Auth.email ?: "", 16f, Ui.TEXT, true))
            val plan = when { Auth.isAdmin -> t("Admin — everything is on", "Admin — semua dibuka"); Auth.status == "suspended" -> t("Suspended", "Digantung")
                Auth.isPro && Auth.plan == "trial" -> t("Free Pro: ${Auth.daysLeft} day(s) left", "Pro percuma: ${Auth.daysLeft} hari lagi")
                Auth.isPro -> t("Pro: ${Auth.daysLeft} day(s) left", "Pro: ${Auth.daysLeft} hari lagi"); else -> t("Basic (free)", "Asas (percuma)") }
            s.body.addView(Ui.label(this, plan, 14f, Ui.GOLD), Ui.lp(this, 4))
            // public user name (shown on shared templates instead of the email)
            val un = Ui.label(this, "@" + (Profile.name(this) ?: "—"), 15f, Ui.TEXT, true); s.body.addView(un, Ui.lp(this, 12))
            Thread { val n = Profile.load(this); runOnUiThread { un.text = "@" + (n ?: "—") } }.start()
            s.body.addView(Ui.btn(this, "✏️ " + t("Set user name", "Tetapkan nama pengguna")) { NameBox.show(AppCompatActivityLike(this)) { un.text = "@" + (Profile.name(this) ?: "—"); toast(t("Saved", "Disimpan")) } }, Ui.lp(this, 6))
            if (!Auth.isAdmin) s.body.addView(Ui.btn(this, if (Auth.isPro && Auth.plan != "trial") t("Renew", "Sambung langganan") else t("Upgrade to Pro", "Naik taraf ke Pro"), true) { s.dialog.dismiss(); Nav.open(this, "pro") }, Ui.lp(this, 14))
            s.body.addView(Ui.btn(this, t("Log out", "Log keluar")) { Auth.logout(); s.dialog.dismiss(); paintLogin() }, Ui.lp(this, 10))
            s.dialog.show(); return
        }
        var reg = false
        val s = Ui.sheet(this, t("Log in", "Log Masuk"))
        val tabs = LinearLayout(this); tabs.orientation = LinearLayout.HORIZONTAL
        val email = Ui.input(this, t("Email", "Emel"), Auth.email ?: "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val pass = Ui.input(this, t("Password (6+ characters)", "Kata laluan (6+ aksara)"), "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        lateinit var go: android.widget.Button
        val tl = Ui.pill(this, t("Log in", "Log Masuk"), true) {}; val tr = Ui.pill(this, t("Register", "Daftar"), false) {}
        fun mode(r: Boolean) { reg = r; Ui.setPill(this, tl, !r); Ui.setPill(this, tr, r); go.text = if (r) t("Create account", "Cipta akaun") else t("Log in", "Log Masuk") }
        tl.setOnClickListener { mode(false) }; tr.setOnClickListener { mode(true) }
        tabs.addView(tl, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = Ui.px(this@MainActivity, 4) }); tabs.addView(tr, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = Ui.px(this@MainActivity, 4) })
        s.body.addView(tabs)
        s.body.addView(Ui.label(this, t("Email", "Emel"), 13f, Ui.SUB, true), Ui.lp(this, 14)); s.body.addView(email, Ui.lp(this, 4))
        s.body.addView(Ui.label(this, t("Password", "Kata laluan"), 13f, Ui.SUB, true), Ui.lp(this, 10)); s.body.addView(pass, Ui.lp(this, 4))
        go = Ui.btn(this, t("Log in", "Log Masuk"), true) {
            val em = email.text.toString().trim(); val pw = pass.text.toString()
            if (em.isEmpty() || pw.length < 6) { toast(t("Fill in email and a 6+ character password", "Isi emel dan kata laluan 6+ aksara")); return@btn }
            go.isEnabled = false
            val done: (String?) -> Unit = { err -> go.isEnabled = true; if (err == null) { s.dialog.dismiss(); toast(t("Welcome!", "Selamat datang!")); paintLogin(); cloud() } else toast(Auth.errText(err)) }
            if (reg) Auth.register(em, pw, done) else Auth.login(em, pw, done)
        }
        s.body.addView(go, Ui.lp(this, 16))
        s.body.addView(Ui.center(Ui.label(this, t("— or —", "— atau —"), 13f, Ui.SUB)).apply { layoutParams = Ui.lp(this@MainActivity, 12) })
        val gb = Ui.btn(this, "G   " + t("Log in with Google", "Log masuk dengan Google")) {}
        gb.setOnClickListener { gb.isEnabled = false; Auth.google(this) { err -> gb.isEnabled = true; if (err == null) { s.dialog.dismiss(); toast(t("Welcome!", "Selamat datang!")); paintLogin(); cloud() } else { val m = Auth.errText(err); if (m.isNotEmpty()) toast(m) } } }
        s.body.addView(gb, Ui.lp(this, 10))
        val forgot = Ui.label(this, t("Forgot password?", "Lupa kata laluan?"), 14f, Ui.GOLD, true); forgot.gravity = Gravity.CENTER; forgot.setPadding(0, Ui.px(this, 14), 0, Ui.px(this, 8))
        forgot.setOnClickListener { val em = email.text.toString().trim(); if (em.isEmpty()) toast(t("Type your email first", "Taip emel dahulu")) else Auth.reset(em) { e -> toast(if (e == null) t("Reset link sent to your email", "Pautan set semula dihantar ke emel") else Auth.errText(e)) } }
        s.body.addView(forgot)
        s.dialog.show()
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    @Suppress("unused") private fun noop(v: View) = Color.TRANSPARENT
}
