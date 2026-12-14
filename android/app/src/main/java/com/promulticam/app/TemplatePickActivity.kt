package com.promulticam.app

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

/* Record with a template: pick a template (filled in phase 3) */
class TemplatePickActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, EditorActivity::class.java).putExtra("tpl", true)); finish()
    }
}
