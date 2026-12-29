package app.newsinvest.pessoal

import android.app.Activity
import android.content.ComponentName
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.WebView
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlin.concurrent.thread

/** Só no teste do emulador: busca, gera a voz e toca, sem a página. Com --ez web true, abre só uma página simples. */
class Teste : Activity() {
    private fun diz(s: String) = Log.w("NITESTE", s)
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (intent.getBooleanExtra("web", false)) {
            setContentView(WebView(this).apply { settings.javaScriptEnabled = true; loadData("<h1>oi</h1><script>console.log('NITESTE js '+(1+1))</script>", "text/html", null) })
            return
        }
        val ui = Handler(Looper.getMainLooper())
        thread {
            try {
                if (Dados.ultimo(this) == null) diz("busca " + Dados.buscar(this))
                val r = Dados.ultimo(this)!!
                val at = r.getJSONObject("brief").getLong("at")
                val f = Dados.audio(this, at, "curta", "cadu")
                if (intent.getBooleanExtra("voz", false)) {
                    val g = java.io.File(f.parentFile, "teste.wav")
                    diz("abrindo a voz"); val t = System.currentTimeMillis()
                    Voz(this, "cadu").use { v ->
                        diz("voz aberta em ${System.currentTimeMillis() - t} ms")
                        val l = r.getJSONObject("fala").getJSONArray("curta")
                        v.gravar(org.json.JSONArray().put(l.get(2)), g) { false }
                    }
                    diz("gravou ${g.length()} bytes em ${System.currentTimeMillis() - t} ms; " + java.io.File(g.path + ".json").readText())
                }
                ui.post {
                    val fut: ListenableFuture<MediaController> = MediaController.Builder(this, SessionToken(this, ComponentName(this, Player::class.java))).buildAsync()
                    fut.addListener({
                        val c = fut.get()
                        c.setMediaItem(MediaItem.Builder().setMediaId("audio/r$at-curta-cadu.mp3").build()); c.prepare(); c.play()
                        ui.post(object : Runnable { override fun run() { diz("pos ${c.currentPosition} de ${c.duration} estado ${c.playbackState} toca ${c.isPlaying} erro ${c.playerError}"); ui.postDelayed(this, 4000) } })
                    }, mainExecutor)
                }
            } catch (e: Throwable) { Log.e("NITESTE", "falhou", e) }
        }
    }
}
