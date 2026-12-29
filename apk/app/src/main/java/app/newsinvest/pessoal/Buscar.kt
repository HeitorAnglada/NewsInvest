package app.newsinvest.pessoal

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** Procura o resumo do dia em segundo plano, a cada meia hora, até ele chegar. */
class Buscar(c: Context, p: WorkerParameters) : Worker(c, p) {
    override fun doWork(): Result {
        val at = Dados.ultimo(applicationContext)?.getJSONObject("brief")?.getLong("at")
        val hoje = LocalDate.now()
        if (at == null || Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate() != hoje) {
            try {
                if (Dados.buscar(applicationContext)) mudou()
            } catch (e: Exception) {
                android.util.Log.w("NewsInvest", "busca", e)
            }
        }
        Gravar.pedir(applicationContext)
        return Result.success()
    }

    companion object {
        /** Avisa a tela aberta de que há dados ou áudio novos. */
        @Volatile var aoMudar: (() -> Unit)? = null
        fun mudou() { aoMudar?.invoke() }

        fun agendar(c: Context) = WorkManager.getInstance(c).enqueueUniquePeriodicWork(
            "buscar", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<Buscar>(30, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build(),
        )
    }
}

/** Gera os áudios que faltam do último resumo e avisa quando o do dia está pronto. */
class Gravar(c: Context, p: WorkerParameters) : Worker(c, p) {
    override fun doWork(): Result {
        val c = applicationContext
        val r = Dados.ultimo(c) ?: return Result.success()
        val at = r.getJSONObject("brief").getLong("at")
        val textos = r.getJSONObject("fala")
        try {
            for (voz in Dados.VOZES) {
                val falta = Dados.VERSOES.filter { !Dados.audio(c, at, it, voz).exists() }
                if (falta.isNotEmpty()) Voz(c, voz).use { v ->
                    for (versao in falta) {
                        if (!v.gravar(textos.getJSONArray(versao), Dados.audio(c, at, versao, voz)) { isStopped }) return Result.retry()
                        Buscar.mudou()
                    }
                }
                avisar(c, at, r.getJSONObject("brief").optString("manchete"), true)
            }
        } catch (e: Throwable) {
            android.util.Log.e("NewsInvest", "áudio", e)
            avisar(c, at, r.getJSONObject("brief").optString("manchete"), false)
            return if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
        return Result.success()
    }

    private fun avisar(c: Context, at: Long, manchete: String, comAudio: Boolean) {
        val p = c.getSharedPreferences("avisos", Context.MODE_PRIVATE)
        if (p.getLong("ultimo", 0) >= at) return
        p.edit().putLong("ultimo", at).apply()
        if (MainActivity.aberta) return
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val abrir = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        c.getSystemService(NotificationManager::class.java).notify(
            1,
            NotificationCompat.Builder(c, "resumo").setSmallIcon(R.drawable.aviso).setContentIntent(abrir).setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentTitle(if (comAudio) "Seu resumo está pronto para ouvir" else "Seu resumo chegou, ainda sem áudio")
                .setContentText(manchete).setStyle(NotificationCompat.BigTextStyle().bigText(manchete)).build(),
        )
    }

    companion object {
        fun pedir(c: Context) = WorkManager.getInstance(c)
            .enqueueUniqueWork("gravar", ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<Gravar>().build())
    }
}
