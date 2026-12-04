package com.xenoorigin.xenion

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply {
            text = "Xenion Launcher"
            textSize = 24f
            setPadding(48, 96, 48, 48)
        })
    }
}
