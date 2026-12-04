package com.xenoorigin.xenion

import android.app.Activity
import android.os.Bundle
import android.widget.TextView
import com.xenoorigin.xenion.core.XenionCore

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply {
            text = "Xenion Launcher\ncore ${XenionCore.coreVersion()}"
            textSize = 24f
            setPadding(48, 96, 48, 48)
        })
    }
}
