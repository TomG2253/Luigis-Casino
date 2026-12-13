package com.example.luigiscasino

import android.content.Intent
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.ComponentActivity

class TitleActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_title)

        findViewById<FrameLayout>(R.id.titleRoot).setOnClickListener {
            startActivity(Intent(this, LobbyActivity::class.java))
            finish()
        }
    }
}