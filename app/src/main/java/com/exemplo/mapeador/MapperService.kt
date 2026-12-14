package com.exemplo.mapeador

import android.app.Service
import android.content.Intent
import android.os.IBinder

/** Mantém o mapeador ativo em segundo plano, com o perfil ativo carregado. */
class MapperService : Service() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        primeiroPlano(1, "Mapeador ativo", "Teclado e mouse convertidos em toques")
        Motor.mapeamentos = Armazenamento.carregar(this).atual().toList()
        if (!Motor.iniciar(this)) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        Motor.parar()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
