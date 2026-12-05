package com.maya.assistant.service

import android.content.Context
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

/** Unpacks the Vosk model that the build put into the APK (assets/vosk-model.zip). Runs once. */
object ModelManager {
    fun prepare(context: Context): File {
        val root = File(context.filesDir, "vosk-model")
        val ready = File(root, ".ready")
        if (!ready.exists()) {
            root.deleteRecursively()
            root.mkdirs()
            context.assets.open("vosk-model.zip").use { input ->
                ZipInputStream(input.buffered()).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        val out = File(root, entry.name)
                        if (!out.canonicalPath.startsWith(root.canonicalPath + File.separator))
                            throw IOException("Bad entry in model zip")
                        if (entry.isDirectory) out.mkdirs()
                        else {
                            out.parentFile?.mkdirs()
                            out.outputStream().use { zip.copyTo(it) }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            }
            ready.writeText("ok")
        }
        return root.listFiles { f -> f.isDirectory }?.firstOrNull() ?: throw IOException("Model folder nahi mila")
    }
}
