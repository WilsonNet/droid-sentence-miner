package io.github.wilsonnet.droidsentenceminer.video.player

import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.core.content.getSystemService
import dev.jdtech.mpv.MPVLib
import java.io.File

/**
 * mpv's start-up options, tuned like mpv-android: GPU output on Android's GL context, zero-copy
 * MediaCodec decoding (software FFmpeg fallback per codec), AudioTrack output, a large demuxer
 * cache, exact seeks for subtitle navigation and no OSD, config files or default key bindings.
 */
internal object MpvOptions {
    /** The video output used while a surface is attached. */
    const val VIDEO_OUTPUT = "gpu"

    private const val CACHE_MIB = 64
    private const val SMALL_CACHE_MIB = 32
    private const val BACK_CACHE_MIB = 32
    private const val BYTES_PER_MIB = 1024 * 1024

    /** Applies every option to [mpv] before `init()`. */
    fun apply(mpv: MPVLib, context: Context) {
        val configDir = File(context.filesDir, "mpv").apply { mkdirs() }
        writeFontsConf(configDir, File(context.cacheDir, "fontconfig"))
        val cacheMib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) CACHE_MIB else SMALL_CACHE_MIB
        val options =
            linkedMapOf(
                // libmpv defaults to config=no, which also hides fonts.conf: enable our own (otherwise empty) config dir.
                "config" to "yes",
                "config-dir" to configDir.path,
                "profile" to "fast",
                // No output until a surface is attached (MpvPlayer.attachSurface switches to gpu).
                "vo" to "null",
                "gpu-context" to "android",
                "opengl-es" to "yes",
                // Zero-copy: MediaCodec decodes into a SurfaceTexture that mpv samples directly.
                "hwdec" to "mediacodec,mediacodec-copy",
                "hwdec-codecs" to "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1",
                "ao" to "audiotrack,opensles",
                "audio-set-media-role" to "yes",
                "demuxer-max-bytes" to (cacheMib * BYTES_PER_MIB).toString(),
                "demuxer-max-back-bytes" to (BACK_CACHE_MIB * BYTES_PER_MIB).toString(),
                "cache" to "yes",
                // Sentence mining jumps to subtitle starts: decode up to the exact frame.
                "hr-seek" to "yes",
                "hr-seek-framedrop" to "yes",
                "keep-open" to "always",
                "idle" to "yes",
                "input-default-bindings" to "no",
                "input-vo-keyboard" to "no",
                "osd-level" to "0",
                "osc" to "no",
                "load-scripts" to "no",
                "ytdl" to "no",
                "sub-auto" to "no",
                "audio-file-auto" to "no",
                "msg-level" to "all=warn",
                "tls-verify" to "no",
            )
        displayHz(context)?.let { options["display-fps-override"] = it }
        options.forEach { (key, value) -> mpv.setOptionString(key, value) }
    }

    // libass finds fonts through fontconfig; without a config it scanned /system/fonts on every
    // start (1.1 s before the first frame). This one keeps a cache, so only the first start scans.
    private fun writeFontsConf(configDir: File, cacheDir: File) {
        val conf = File(configDir, "fonts.conf")
        val text =
            listOf(
                """<?xml version="1.0"?>""",
                """<!DOCTYPE fontconfig SYSTEM "fonts.dtd">""",
                "<fontconfig>",
                "  <dir>/system/fonts</dir>",
                "  <dir>/product/fonts</dir>",
                "  <cachedir>${cacheDir.path}</cachedir>",
                "</fontconfig>",
            ).joinToString("\n")
        if (!conf.exists() || conf.readText() != text) conf.writeText(text)
    }

    // The panel's refresh rate, so mpv's frame timing matches it (mpv-android does the same).
    @Suppress("DEPRECATION") // Display.refreshRate via WindowManager.defaultDisplay works on every API level we support.
    private fun displayHz(context: Context): String? {
        val hz = context.getSystemService<WindowManager>()?.defaultDisplay?.refreshRate ?: return null
        return if (hz > 0f) hz.toString() else null
    }
}
