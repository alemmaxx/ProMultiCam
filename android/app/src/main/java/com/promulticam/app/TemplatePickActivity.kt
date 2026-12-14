package com.promulticam.app

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.promulticam.app.Ui.t

/* Record with a template: carry on an unfinished one, or pick a template (preview ▶, change the words, then record part by part) */
class TemplatePickActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); Ui.init(this)
        val o = TplRec.load(this); val n = o?.let { TplRec.parts(it) } ?: 0; val done = o?.let { TplRec.files(it).size } ?: 0
        if (o != null && n > 0 && done in 1 until n) {
            AlertDialog.Builder(this).setTitle(t("Unfinished template", "Template belum siap"))
                .setMessage(o.optString("name") + " · $done / $n")
                .setPositiveButton(t("Continue", "Sambung")) { _, _ -> record(); finish() }
                .setNegativeButton(t("New template", "Template baru")) { _, _ -> TplRec.clear(this); pick(); finish() }
                .setOnCancelListener { finish() }.show()
        } else { pick(); finish() }
    }
    private fun record() = startActivity(Intent(this, DirectorActivity::class.java).putExtra("mode", "vid").putExtra("tplRec", true).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
    private fun pick() = startActivity(Intent(this, EditorActivity::class.java).putExtra("pickRec", true))
}
