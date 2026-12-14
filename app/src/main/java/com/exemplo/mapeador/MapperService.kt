package com.exemplo.mapeador

import android.app.Service
import android.content.Intent
import android.os.IBinder

/** Mantém o mapeador ativo em segundo plano e mostra a bolinha flutuante sobre o jogo. */
class MapperService : Service() {

    private var bolinha: Bolinha? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        primeiroPlano(1, "Mapeador ativo", "Toque na bolinha sobre o jogo para abrir o menu")
        Motor.mapeamentos = Armazenamento.carregar(this).atual().toList()
        Motor.sensibilidade = Armazenamento.lerSensibilidade(this)
        if (!Motor.iniciar(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (bolinha == null) {
            bolinha = Bolinha(this).also { it.mostrar() }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        bolinha?.esconder()
        bolinha = null
        Motor.parar()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
