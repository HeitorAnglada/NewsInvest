package app.newsinvest.pessoal

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("resumo", "Resumo da manhã", NotificationManager.IMPORTANCE_DEFAULT))
        Buscar.agendar(this)
    }
}
