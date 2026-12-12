// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL
// جزء من "ترجمة اللعبة بالعربي"، مبني على chiaki-ng ومرخص بنفس ترخيصه (AGPL-3.0).

package com.nawrastec.subs

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.provider.Settings
import android.util.AttributeSet
import android.view.MotionEvent
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader

/**
 * إعداد مشترك لصفحة الواجهة (assets/tv.html).
 * نفتحها من عنوان https داخلي، فالتخزين (localStorage) مشترك بين شاشة القائمة وطبقة الترجمة فوق البث.
 */
object SubsWeb
{
	const val PAGE = "https://appassets.androidplatform.net/assets/tv.html"
	const val OVERLAY_PAGE = "$PAGE#overlay"

	@SuppressLint("SetJavaScriptEnabled")
	fun setup(web: WebView, onReady: (() -> Unit)? = null)
	{
		val loader = WebViewAssetLoader.Builder()
			.addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(web.context))
			.build()
		web.settings.javaScriptEnabled = true
		web.settings.domStorageEnabled = true
		web.webViewClient = object : WebViewClient()
		{
			override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
				loader.shouldInterceptRequest(request.url)

			// الصفحة ما تفتح روابط خارجية داخل التطبيق
			override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
				request.url.host != "appassets.androidplatform.net"

			override fun onPageFinished(view: WebView, url: String)
			{
				onReady?.invoke()
			}
		}
	}

	fun deviceId(context: Context): String =
		Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"

	/** نص آمن داخل كود JavaScript */
	fun jsString(s: String): String = org.json.JSONObject.quote(s)
}

/** WebView شفاف ما يأخذ اللمس ولا التركيز، عشان أزرار اليد واللمس تروح لجهاز اللعب. */
class PassThroughWebView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : WebView(context, attrs)
{
	init
	{
		setBackgroundColor(Color.TRANSPARENT)
		isFocusable = false
		isFocusableInTouchMode = false
		isClickable = false
		isLongClickable = false
		isHorizontalScrollBarEnabled = false
		isVerticalScrollBarEnabled = false
		importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
	}

	@SuppressLint("ClickableViewAccessibility")
	override fun onTouchEvent(event: MotionEvent): Boolean = false
	override fun dispatchTouchEvent(event: MotionEvent): Boolean = false
	override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean = false
}
