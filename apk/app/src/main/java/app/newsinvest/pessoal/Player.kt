package app.newsinvest.pessoal

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player as P
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/** Toca o resumo como app de música: tela apagada, fone, carro e controles na tela de bloqueio. */
@androidx.annotation.OptIn(UnstableApi::class)
class Player : MediaSessionService() {
    private var sessao: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val p = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(15000).setSeekForwardIncrementMs(15000)
            .build()
        val abrir = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        fun botao(i: Int, cmd: Int, nome: String) = CommandButton.Builder(i).setPlayerCommand(cmd).setDisplayName(nome).build()
        sessao = MediaSession.Builder(this, p).setSessionActivity(abrir)
            .setMediaButtonPreferences(listOf(
                botao(CommandButton.ICON_SKIP_BACK_15, P.COMMAND_SEEK_BACK, "Voltar 15 segundos"),
                botao(CommandButton.ICON_SKIP_FORWARD_15, P.COMMAND_SEEK_FORWARD, "Avançar 15 segundos"),
            ))
            .setCallback(object : MediaSession.Callback {
                // Só abre áudios do próprio app, pelo nome.
                override fun onAddMediaItems(s: MediaSession, quem: MediaSession.ControllerInfo, itens: MutableList<MediaItem>): ListenableFuture<MutableList<MediaItem>> =
                    Futures.immediateFuture(itens.mapNotNull { i ->
                        Dados.arquivo(this@Player, i.mediaId)?.let { i.buildUpon().setUri(android.net.Uri.fromFile(it)).build() }
                    }.toMutableList())
            }).build()
    }

    // Só o próprio app e os controles do sistema.
    override fun onGetSession(quem: MediaSession.ControllerInfo) =
        sessao.takeIf { quem.packageName == packageName || quem.isTrusted }

    override fun onDestroy() {
        sessao?.run { player.release(); release() }
        sessao = null
        super.onDestroy()
    }
}
