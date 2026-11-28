package io.github.wilsonnet.droidsentenceminer.video.subs

// TEMPORARY STUB (lead): replaced by the sync agent's implementation on merge.

/** Stub. */
object SubtitleFiles {
    /** Stub: UTF-8 without BOM. */
    fun decode(bytes: ByteArray): String = String(bytes, Charsets.UTF_8).removePrefix("﻿")
}
