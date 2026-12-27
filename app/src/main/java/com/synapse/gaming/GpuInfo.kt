package com.synapse.gaming

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20

/** Reads the real graphics chip from the phone's own driver, so every brand and chip is recognised. */
object GpuInfo {
    enum class Kind { ADRENO, MALI, IMMORTALIS, XCLIPSE, POWERVR, OTHER }

    class Info(val renderer: String, val vendor: String, val kind: Kind) {
        /** 6, 7 or 8 for Adreno 6xx, 7xx and 8xx. Null for everything else. */
        val adrenoFamily: Int?
            get() = if (kind != Kind.ADRENO) null
            else Regex("(\\d{3})").find(renderer)?.value?.first()?.digitToIntOrNull()
    }

    fun detect(): Info {
        var renderer = ""
        var vendor = ""
        try {
            val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            EGL14.eglInitialize(display, version, 0, version, 1)
            val attrs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            EGL14.eglChooseConfig(display, attrs, 0, configs, 0, 1, count, 0)
            val context = EGL14.eglCreateContext(
                display, configs[0], EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0
            )
            val surface = EGL14.eglCreatePbufferSurface(
                display, configs[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0
            )
            EGL14.eglMakeCurrent(display, surface, surface, context)
            renderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: ""
            vendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: ""
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(display, surface)
            EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
        } catch (e: Exception) {
            // fall through to the chip name below
        }
        if (renderer.isBlank()) renderer = SocInfo.model
        val t = "$renderer $vendor".lowercase()
        val kind = when {
            "adreno" in t -> Kind.ADRENO
            "immortalis" in t -> Kind.IMMORTALIS
            "mali" in t -> Kind.MALI
            "xclipse" in t -> Kind.XCLIPSE
            "powervr" in t || "img" in t -> Kind.POWERVR
            SocInfo.isSnapdragon -> Kind.ADRENO
            else -> Kind.OTHER
        }
        return Info(renderer.ifBlank { "Unknown" }, vendor, kind)
    }
}
