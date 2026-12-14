package com.exemplo.mapeador

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.Build

/** Coloca o serviço em primeiro plano com notificação (exigido para serviços de longa duração). */
@Suppress("DEPRECATION")
fun Service.primeiroPlano(id: Int, titulo: String, texto: String) {
    val canal = "mapeador"
    if (Build.VERSION.SDK_INT >= 26) {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(canal, "Mapeador", NotificationManager.IMPORTANCE_LOW)
        )
    }
    val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, canal) else Notification.Builder(this)
    val n = b.setContentTitle(titulo)
        .setContentText(texto)
        .setSmallIcon(android.R.drawable.ic_media_play)
        .build()
    if (Build.VERSION.SDK_INT >= 34) {
        startForeground(id, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    } else {
        startForeground(id, n)
    }
}
