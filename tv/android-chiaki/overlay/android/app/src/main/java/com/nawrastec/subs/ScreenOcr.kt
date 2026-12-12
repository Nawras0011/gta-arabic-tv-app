// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL
// جزء من "ترجمة اللعبة بالعربي"، مبني على chiaki-ng ومرخص بنفس ترخيصه (AGPL-3.0).

package com.nawrastec.subs

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.json.JSONArray
import org.json.JSONObject

/**
 * يقرأ النص الإنجليزي من لقطة الشاشة على التلفزيون نفسه (ML Kit، مجاني وبدون إنترنت).
 * يرجع JSON بالشكل اللي تتوقعه الواجهة:  [{"text":"...","x":0.1,"y":0.8,"w":0.8,"h":0.05}]
 * الإحداثيات نسبة من حجم الشاشة (0 إلى 1).
 */
class ScreenOcr {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /**
     * [top] و [fullHeight]: إذا الصورة مقصوصة من أسفل الشاشة، نرجّع الإحداثيات نسبة للشاشة كاملة.
     */
    fun read(bmp: Bitmap, top: Int = 0, fullHeight: Int = bmp.height, done: (String) -> Unit) {
        val w = bmp.width.toFloat()
        val h = fullHeight.toFloat()
        recognizer.process(InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener { result ->
                val out = JSONArray()
                for (block in result.textBlocks) {
                    val r = block.boundingBox ?: continue
                    val text = block.lines.joinToString(" ") { it.text }.trim()
                    if (text.length < 2) continue
                    out.put(JSONObject()
                        .put("text", text)
                        .put("x", r.left / w).put("y", (r.top + top) / h)
                        .put("w", r.width() / w).put("h", r.height() / h))
                }
                done(out.toString())
                bmp.recycle()
            }
            .addOnFailureListener { done("[]"); bmp.recycle() }
    }

    fun close() = recognizer.close()
}
