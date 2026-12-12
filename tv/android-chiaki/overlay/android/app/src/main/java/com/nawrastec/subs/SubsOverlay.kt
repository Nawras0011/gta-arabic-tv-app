// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL
// جزء من "ترجمة اللعبة بالعربي"، مبني على chiaki-ng ومرخص بنفس ترخيصه (AGPL-3.0).

package com.nawrastec.subs

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.widget.FrameLayout

/**
 * طبقة الترجمة فوق بث اللعبة (داخل شاشة البث حق chiaki-ng):
 *  - WebView شفاف فوق الصورة يعرض الترجمة العربية (tv.html#overlay).
 *  - كل نص ثانية: لقطة من البث → قراءة النص الإنجليزي (ML Kit على التلفزيون نفسه) → الصفحة تترجمه وتعرضه.
 * ما تأخذ أي زر ولا لمس، كل الأزرار تروح لجهاز اللعب مثل قبل.
 */
class SubsOverlay private constructor(
	private val activity: Activity,
	parent: ViewGroup,
	private val video: SurfaceView)
{
	companion object
	{
		const val EXTRA_ENABLED = "com.nawrastec.subs.ENABLED"
		private const val INTERVAL_MS = 500L
		private const val OCR_WIDTH = 1280

		/** نركّب الطبقة فقط إذا شاشة البث انفتحت من تطبيقنا (مو من قائمة chiaki المتقدمة) */
		fun attachIfRequested(activity: Activity, intent: Intent, parent: ViewGroup, video: SurfaceView): SubsOverlay? =
			if(intent.getBooleanExtra(EXTRA_ENABLED, false)) SubsOverlay(activity, parent, video) else null
	}

	private val ui = Handler(Looper.getMainLooper())
	private val ocr = ScreenOcr()
	private val web = PassThroughWebView(activity)
	@Volatile private var region = "bottom" // bottom = نقرأ الجزء السفلي فقط (أسرع) ، full = الشاشة كاملة
	@Volatile private var reading = true    // الصفحة توقفها إذا الاشتراك مو فعال
	private var ready = false
	private var running = false
	private var busy = false

	init
	{
		SubsWeb.setup(web) { ready = true }
		web.addJavascriptInterface(Bridge(), "Native")
		val full = ViewGroup.LayoutParams.MATCH_PARENT
		// فوق صورة البث مباشرة، وتحت أزرار chiaki وأدوات اللمس
		parent.addView(web, 1, FrameLayout.LayoutParams(full, full))
		web.loadUrl(SubsWeb.OVERLAY_PAGE)
	}

	inner class Bridge
	{
		@JavascriptInterface fun deviceId(): String = SubsWeb.deviceId(activity)
		@JavascriptInterface fun overlay(): Boolean = true
		@JavascriptInterface fun setRegion(r: String) { region = if(r == "full") "full" else "bottom" }
		@JavascriptInterface fun setReading(on: Boolean) { reading = on }
	}

	fun resume()
	{
		if(running) return
		running = true
		ui.postDelayed(loop, 1500)
	}

	fun pause()
	{
		running = false
		ui.removeCallbacks(loop)
	}

	fun destroy()
	{
		pause()
		ocr.close()
		(web.parent as? ViewGroup)?.removeView(web)
		web.destroy()
	}

	private val loop = object : Runnable
	{
		override fun run()
		{
			if(!running) return
			if(ready && reading && !busy && video.width > 0 && video.height > 0 && video.holder.surface.isValid)
				capture()
			ui.postDelayed(this, INTERVAL_MS)
		}
	}

	private fun capture()
	{
		busy = true
		val w = minOf(OCR_WIDTH, video.width)
		val h = maxOf(1, (video.height * (w.toFloat() / video.width)).toInt())
		val bmp = try { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) } catch(e: OutOfMemoryError) { busy = false; return }
		try
		{
			PixelCopy.request(video, bmp, { res ->
				if(res != PixelCopy.SUCCESS || !running)
				{
					bmp.recycle()
					busy = false
					return@request
				}
				// وضع "ترجمة الحوار": نقرأ آخر 45% من الشاشة فقط (مكان الترجمة الإنجليزية) عشان تكون أسرع
				val top = if(region == "full") 0 else (h * 0.55f).toInt()
				val img = if(top > 0) Bitmap.createBitmap(bmp, 0, top, w, h - top).also { bmp.recycle() } else bmp
				ocr.read(img, top, h) { json ->
					ui.post {
						busy = false
						if(running) web.evaluateJavascript("window.TVApp&&TVApp.onScreenText($json)", null)
					}
				}
			}, ui)
		}
		catch(e: IllegalArgumentException) // السطح مو جاهز بعد
		{
			bmp.recycle()
			busy = false
		}
	}
}
