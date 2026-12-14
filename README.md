# Mapeador de Teclas v3 (Shizuku)

Converte teclado, mouse e controle em toques na tela, em qualquer app, sem root.

## Requisitos
- Android 7.0 ou superior.
- App **Shizuku** instalado e ativo (Play Store ou github.com/RikkaApps/Shizuku).
  Ative pela Depuração sem fio (Android 11+) ou por ADB. Depois de reiniciar o celular, ative de novo.
- Teclado, mouse ou controle conectado (Bluetooth ou OTG).

## Gerar o APK
1. Abra a pasta `MapeadorTeclas-v3` no Android Studio (Ladybug ou mais novo).
2. Se pedir o Gradle wrapper, rode `gradle wrapper --gradle-version 8.7` na pasta,
   ou escolha um Gradle local em Settings > Build Tools > Gradle.
3. Build > Build App Bundle(s) / APK(s) > Build APK(s).
4. APK em `app/build/outputs/apk/debug/app-debug.apk`.

## Uso
1. Toque em "1. Permitir Shizuku" e conceda a permissão.
2. Toque em "2. Permitir sobreposição" e ative a permissão no sistema (só na primeira vez).
3. Toque em "3. Iniciar mapeador". Uma notificação fica fixa enquanto estiver ativo.
4. Perfis: crie um perfil por jogo em "Novo perfil". Cada perfil guarda seus próprios pontos.
5. Adicionar tecla: toque em "Capturar", pressione a tecla ou clique no botão, escolha o tipo e toque em "Adicionar ao perfil".
6. Editor visual: toque em "Abrir editor visual" e abra o jogo. Os pontos aparecem sobre a tela:
   - arraste para posicionar. Joystick: arrastar um ponto move o grupo inteiro;
   - toque para selecionar. O botão "Tipo" muda o tipo do ponto selecionado;
   - "+ Novo" captura a próxima tecla (cancela após 10 s);
   - "Excluir" remove o ponto selecionado; "Fechar" encerra o editor.
7. Joystick: use W, A, S, D ou as setas. Cada tecla define sua direção.
8. Mira: segure o botão configurado como "Mira" e mova o mouse.

## Limitações
- Coordenadas são guardadas em percentual da tela. Se o celular girar com o mapeador ligado,
  reinicie o mapeador.
- A conversão para paisagem foi feita por cálculo, sem teste em aparelho. Se os toques saírem
  girados ou espelhados, avise o modelo para ajustar.
- A mira envia o movimento em lotes de ~16 ms. Em aparelhos lentos a resposta pode ter atraso.
- Jogos com anti-cheat podem bloquear ou punir toques injetados. Confira os termos do jogo.
