# Yanes Android

O app procura beacons do Yanes por 10 segundos, escolhe o identificador com maior RSSI médio e consulta a agenda. O RSSI serve para escolher um candidato e pode variar entre salas vizinhas. A API calcula disponibilidade pela agenda.

O firmware chama `BLEDevice::init("YANES-0001")` e habilita `include_name` nos dados anunciados. O app lê o nome local pelo `ScanRecord.getDeviceName()` e aceita o prefixo `YANES-`. A regra fica em `IdentificadorBeacon`.

No Android 7 a 11, a busca usa a permissão de localização. No Android 12 em diante, também usa as permissões de dispositivos próximos para procurar beacons e verificar ou ativar o Bluetooth. Como o app usa o sinal para identificar uma sala física, mantenha a localização do aparelho ligada e conceda localização precisa quando houver essa opção. A busca termina ao sair da tela.

## Compilar e instalar via USB no Windows

Abra a pasta `mobile` no Android Studio ou execute o comando abaixo no PowerShell a partir dessa pasta. Use o SDK configurado pelo Android Studio e um JDK 21 para o Gradle.

```powershell
.\gradlew.bat assembleDebug
```

O APK fica em `app\build\outputs\apk\debug\app-debug.apk`. No celular, ative **Depuração USB**, conecte com um cabo de dados e aceite a autorização de depuração na tela. No PC, abra o PowerShell na pasta `backend`, execute `.\mvnw.cmd spring-boot:run` com o JDK 21 e confira se a rota de salas responde na porta 8081.

Ainda na pasta `mobile`, instale o APK e redirecione a porta do celular para o PC. Se o SDK estiver em outra pasta, ajuste o caminho do `adb`.

```powershell
$adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
& $adb devices
& $adb -d install -r '.\app\build\outputs\apk\debug\app-debug.apk'
& $adb -d reverse tcp:8081 tcp:8081
```

Abra o app e confira **Configurar API**. A URL padrão de desenvolvimento é `http://127.0.0.1:8081`. Informe só a URL base, sem `/api/beacons`. Com `adb reverse`, a porta 8081 do celular encaminha as chamadas para a mesma porta no PC. Repita o `adb reverse` se o vínculo USB for reiniciado. A versão de produção aceita URL HTTPS e oculta o botão de simulação.

## Fluxo com ESP32

1. Ligue o ESP32 com o firmware `YANES-0001` e fique perto dele.
2. No Yanes, toque em **Buscar sala** e conceda as permissões pedidas.
3. Aguarde o fim da busca. O app mostra `YANES-0001`, o RSSI médio e a agenda. Com a carga inicial do Yanes, a sala deve ser **C303**.

## Fluxo com identificador simulado

Na versão de desenvolvimento, toque em **Testar com YANES-0001**. O app usa a mesma rota do fluxo real e identifica na tela que o código foi simulado. É possível validar a API com o ESP32 desligado e sem permissões de Bluetooth.

Se a sala aparecer como desconhecida, confira se o dispositivo `YANES-0001` e a sala associada estão ativos no backend. Se houver erro de rede, confira se o backend está rodando e use `& $adb -d reverse --list` para verificar o redirecionamento.
