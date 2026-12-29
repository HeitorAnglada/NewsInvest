package app.newsinvest.pessoal

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player as P
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.webkit.WebViewAssetLoader
import com.google.common.util.concurrent.ListenableFuture
import org.json.JSONObject
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    private lateinit var web: WebView
    private var futuro: ListenableFuture<MediaController>? = null
    private var ctl: MediaController? = null
    private val ui = Handler(Looper.getMainLooper())
    @Volatile private var estado = "{}"

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val casa = "appassets.androidplatform.net"
        val local = WebViewAssetLoader.Builder().addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            setBackgroundColor(getColor(R.color.fundo))
            isVerticalScrollBarEnabled = false
            webViewClient = object : WebViewClient() {
                // Se o Android derrubar o processo da página (falta de memória), reabre a tela em vez de fechar o app.
                override fun onRenderProcessGone(v: WebView, d: android.webkit.RenderProcessGoneDetail): Boolean {
                    val agora = android.os.SystemClock.elapsedRealtime()
                    if (agora - caiu > 20000) recreate() else finish()
                    caiu = agora
                    return true
                }
                override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest) = local.shouldInterceptRequest(r.url)
                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                    if (r.url.host == casa) return false
                    if (r.url.scheme == "https") runCatching { startActivity(Intent(Intent.ACTION_VIEW, r.url)) }
                    return true
                }
            }
            addJavascriptInterface(Ponte(), "NI")
        }
        window.decorView.setBackgroundColor(android.graphics.Color.BLACK)
        setContentView(web)
        ViewCompat.setOnApplyWindowInsetsListener(web) { v, i ->
            val s = i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            (v.layoutParams as android.view.ViewGroup.MarginLayoutParams).setMargins(s.left, s.top, s.right, s.bottom)
            v.requestLayout()
            WindowInsetsCompat.CONSUMED
        }
        onBackPressedDispatcher.addCallback(this) { if (web.canGoBack()) web.goBack() else moveTaskToBack(true) }
        web.loadUrl("https://$casa/assets/app.html")
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onStart() {
        super.onStart()
        aberta = true
        Buscar.aoMudar = { js("window.NIdados&&NIdados()") }
        js("window.NIdados&&NIdados()")
        futuro = MediaController.Builder(this, SessionToken(this, ComponentName(this, Player::class.java))).buildAsync().also { f ->
            f.addListener({
                ctl = runCatching { f.get() }.getOrNull()
                ctl?.addListener(object : P.Listener { override fun onEvents(p: P, e: P.Events) = contar() })
                contar()
            }, mainExecutor)
        }
        buscar(false)
        ui.post(relogio)
    }

    override fun onStop() {
        aberta = false
        Buscar.aoMudar = null
        ui.removeCallbacks(relogio)
        futuro?.let { MediaController.releaseFuture(it) }
        ctl = null
        super.onStop()
    }

    override fun onDestroy() { (web.parent as? android.view.ViewGroup)?.removeView(web); web.destroy(); super.onDestroy() }

    private val relogio = object : Runnable {
        override fun run() { if (ctl?.isPlaying == true) contar(); ui.postDelayed(this, 500) }
    }

    private fun contar() {
        val c = ctl ?: return
        estado = JSONObject().put("src", c.currentMediaItem?.mediaId ?: "").put("t", c.currentPosition / 1000.0)
            .put("d", if (c.duration > 0) c.duration / 1000.0 else 0.0).put("toca", c.playWhenReady && c.playbackState != P.STATE_ENDED && c.playbackState != P.STATE_IDLE)
            .put("fim", c.playbackState == P.STATE_ENDED).toString()
        js("window.NIestado&&NIestado($estado)")
    }

    private fun js(s: String) = ui.post { if (!isDestroyed) web.evaluateJavascript(s, null) }

    private fun buscar(pedido: Boolean) = thread {
        val r = try { if (Dados.buscar(this)) "novo" else if (Dados.ultimo(this) == null) "nada" else "igual" } catch (e: Exception) {
            android.util.Log.w("NewsInvest", "busca", e); "erro"
        }
        Gravar.pedir(applicationContext)
        js("window.NIbusca&&NIbusca('$r',$pedido)")
    }

    inner class Ponte {
        @JavascriptInterface fun dados() = Dados.paraPagina(this@MainActivity)
        @JavascriptInterface fun estado() = this@MainActivity.estado
        @JavascriptInterface fun buscar() { this@MainActivity.buscar(true) }
        @JavascriptInterface fun pausar() { ui.post { ctl?.pause() } }
        @JavascriptInterface fun ritmo(r: Float) { ui.post { ctl?.setPlaybackSpeed(r.coerceIn(.5f, 2f)) } }
        @JavascriptInterface fun ir(s: Double) { ui.post { ctl?.seekTo((s * 1000).toLong().coerceAtLeast(0)) } }
        @JavascriptInterface fun tocar(src: String, titulo: String, ritmo: Float, de: Double) {
            ui.post {
                val c = ctl ?: return@post
                if (c.currentMediaItem?.mediaId != src || c.playbackState == P.STATE_IDLE) {
                    c.setMediaItem(MediaItem.Builder().setMediaId(src)
                        .setMediaMetadata(MediaMetadata.Builder().setTitle("Resumo NewsInvest").setArtist(titulo).build()).build())
                    c.prepare()
                } else if (c.playbackState == P.STATE_ENDED) c.seekTo(0)
                if (de >= 0) c.seekTo((de * 1000).toLong())
                c.setPlaybackSpeed(ritmo.coerceIn(.5f, 2f))
                c.play()
            }
        }
    }

    companion object {
        private var caiu = -60000L
        @Volatile var aberta = false
    }
}
