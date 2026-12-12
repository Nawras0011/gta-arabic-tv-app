// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL
// جزء من "ترجمة اللعبة بالعربي"، مبني على chiaki-ng ومرخص بنفس ترخيصه (AGPL-3.0).

package com.nawrastec.subs

import android.content.Intent
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import com.metallic.chiaki.common.DiscoveredDisplayHost
import com.metallic.chiaki.common.DisplayHost
import com.metallic.chiaki.common.ManualDisplayHost
import com.metallic.chiaki.common.Preferences
import com.metallic.chiaki.common.getDatabase
import com.metallic.chiaki.discovery.DiscoveryManager
import com.metallic.chiaki.discovery.serverMac
import com.metallic.chiaki.lib.ConnectInfo
import com.metallic.chiaki.lib.DiscoveryHost
import com.metallic.chiaki.main.MainActivity
import com.metallic.chiaki.stream.StreamActivity
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * الشاشة الأولى في التطبيق: نفس واجهة tv.html (الربط بالجوال، الاشتراك، أجهزة اللعب).
 * - "اربط جهاز اللعب" يفتح شاشة أجهزة chiaki-ng (البحث عن الجهاز وإدخال رمز الربط).
 * - "ابدأ اللعب" يفتح شاشة البث حق chiaki-ng ومعها طبقة الترجمة (SubsOverlay).
 */
class SubsHomeActivity : AppCompatActivity()
{
	private lateinit var web: WebView
	private val discovery = DiscoveryManager()
	@Volatile private var hosts: List<DisplayHost> = emptyList()

	override fun onCreate(savedInstanceState: Bundle?)
	{
		// التطبيق كله بالعربي (حتى شاشات ربط الجهاز حق chiaki-ng) مهما كانت لغة التلفزيون
		if(AppCompatDelegate.getApplicationLocales().toLanguageTags() != "ar")
			AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
		super.onCreate(savedInstanceState)
		web = WebView(this)
		SubsWeb.setup(web)
		web.addJavascriptInterface(Bridge(), "Native")
		setContentView(web)
		web.loadUrl(SubsWeb.PAGE)

		discovery.active = true
		val db = getDatabase(this)
		lifecycleScope.launch {
			// نفس طريقة قائمة chiaki-ng: الأجهزة اللي لقيناها على الشبكة + المضافة يدويًا، مع بيانات ربطها
			combine(
				db.manualHostDao().getAll(),
				db.registeredHostDao().getAll(),
				discovery.discoveredHosts
			) { manual, registered, discovered ->
				val byMac = registered.associateBy { it.serverMac }
				val byId = registered.associateBy { it.id }
				discovered.map { DiscoveredDisplayHost(it.serverMac?.let { mac -> byMac[mac] }, it) } +
					manual.map { ManualDisplayHost(it.registeredHost?.let { id -> byId[id] }, it) }
			}.collect {
				hosts = it
				js("TVApp.onConsoleRegistered()")
			}
		}

		// زر الرجوع في الريموت: الواجهة تقرر أول (مثلاً من العرض التجريبي للقائمة)، وإلا نطلع
		onBackPressedDispatcher.addCallback(this) {
			web.evaluateJavascript("window.TVApp?TVApp.back():false") { handled ->
				if(handled != "true")
				{
					isEnabled = false
					onBackPressedDispatcher.onBackPressed()
				}
			}
		}
	}

	override fun onStart()
	{
		super.onStart()
		discovery.resume()
	}

	override fun onResume()
	{
		super.onResume()
		js("TVApp.onStreamEnded()") // رجعنا من شاشة البث
	}

	override fun onStop()
	{
		super.onStop()
		discovery.pause()
	}

	override fun onDestroy()
	{
		discovery.dispose()
		web.destroy()
		super.onDestroy()
	}

	private fun js(code: String) = runOnUiThread {
		if(!isDestroyed) web.evaluateJavascript("window.TVApp&&$code", null)
	}

	private fun registered() = hosts.filter { it.isRegistered }
		.sortedBy { if(it is DiscoveredDisplayHost && it.discoveredHost.state == DiscoveryHost.State.READY) 0 else 1 }

	inner class Bridge
	{
		@JavascriptInterface fun deviceId(): String = SubsWeb.deviceId(this@SubsHomeActivity)
		@JavascriptInterface fun overlay(): Boolean = false

		/** الأجهزة المربوطة: [{"id","name","ps5","state"}] ، state = ready | standby | unknown */
		@JavascriptInterface
		fun consoles(): String = JSONArray(registered().map {
			JSONObject()
				.put("id", it.id ?: it.host)
				.put("name", it.name ?: it.host)
				.put("ps5", it.isPS5)
				.put("state", when((it as? DiscoveredDisplayHost)?.discoveredHost?.state) {
					DiscoveryHost.State.READY -> "ready"
					DiscoveryHost.State.STANDBY -> "standby"
					else -> "unknown"
				})
		}).toString()

		/** يفتح شاشة أجهزة chiaki-ng: تلقى الجهاز على الواي فاي وتربطه برمز من إعدادات البلايستيشن */
		@JavascriptInterface
		fun registerConsole() = runOnUiThread {
			startActivity(Intent(this@SubsHomeActivity, MainActivity::class.java))
		}

		/** يشغّل البث من أول جهاز مربوط. يرجّع: started | standby | none */
		@JavascriptInterface
		fun startStream(): String
		{
			val host = registered().firstOrNull() ?: return "none"
			val reg = host.registeredHost ?: return "none"
			if(host is DiscoveredDisplayHost && host.discoveredHost.state == DiscoveryHost.State.STANDBY)
			{
				// الجهاز في وضع الراحة: نصحّيه، والواجهة تطلب من اللاعب يضغط مرة ثانية بعد ثواني
				discovery.sendWakeup(host.host, reg.rpRegistKey, reg.target.isPS5)
				return "standby"
			}
			val info = ConnectInfo(host.isPS5, host.host, reg.rpRegistKey, reg.rpKey, Preferences(this@SubsHomeActivity).videoProfile)
			runOnUiThread {
				startActivity(Intent(this@SubsHomeActivity, StreamActivity::class.java)
					.putExtra(StreamActivity.EXTRA_CONNECT_INFO, info)
					.putExtra(SubsOverlay.EXTRA_ENABLED, true))
			}
			return "started"
		}

		@JavascriptInterface fun stopStream() {} // البث في شاشة مستقلة، زر الرجوع فيها يقفله
	}
}
