package com.xenoorigin.xenion.core

/** ประตูเข้า Rust core (JNI) */
object XenionCore {
    init { System.loadLibrary("xenion_core") }

    external fun coreVersion(): String
}
