# Design do Projeto — DriveOS Launcher

**Data:** 2026-12-21  
**Projeto:** `DriveOS Launcher`  
**Diretório:** `c:\Users\gusta\Documents\Antigravity\driveos-launcher`  
**Application ID / Pacote raiz:** `com.driveos.launcher`  
**Plataforma:** Android nativo (Kotlin + Jetpack Compose + Material 3) — exclusivo paisagem (`sensorLandscape`) para centrais multimídia e tablets automotivos  

---

## 1. Intenção e o Porquê

O usuário já possui três aplicativos Android automotivos construídos sob a mesma base técnica e o mesmo DNA visual *OEM Clean* (inspirado em Polestar / Volvo):

1. **`car-launcher-minimal`** — Launcher automotivo principal (painel de navegação Maps/Waze, foto do veículo, velocímetro GPS, card de mídia 3 camadas, favoritos `4×2`, gaveta de apps, tela de boas-vindas, configurações estilo montadora).
2. **`obd-clean`** — Painel digital OBD-II com motor ELM327 resiliente a clones v1.5/v2.1, 3 layouts curados com slots trocáveis, computador de bordo Flex, alertas inteligentes (em tela e banner flutuante sobre Waze/Maps), diagnóstico DTC 100% offline em PT-BR e simulador embutido.
3. **`320-music`** — Player local/offline (Media3 ExoPlayer + `MediaSessionService`) com biblioteca por Músicas, Pastas (Direto/Árvore), Álbuns, Favoritos e Artistas, ocultação de pastas, filtro de áudios curtos (`< 45s`) e retomada de sessão.

**Por que unificá-los:** hoje o motorista precisa manter e alternar entre três apps separados. O objetivo do **DriveOS Launcher** é consolidar os três em uma experiência coesa de sistema operacional automotivo, **preservando os três projetos originais intactos como backup e independentes**:

- O **320 Music** deixa de ser um app separado e passa a rodar **nativamente** dentro do launcher, oculto da Gaveta de Apps e ocupando obrigatoriamente 1 espaço nos Favoritos com o nome **"Música"**.
- O **OBD-II** ganha uma **página dedicada** no pager principal (além de alimentar opcionalmente o velocímetro da Tela Inicial e exibir alertas globais), mantendo a Tela Inicial *OEM Clean* limpa agora, mas estruturando a fundação para **temas futuros** exibirem dados de OBD-II diretamente na Tela Inicial.

---

## 2. Objetivos, Não-Objetivos e Anti-Objetivos

### Objetivos (v1)
- Entregar um único APK (`com.driveos.launcher`) com 1 única `Activity` Compose, sem trocas de janela ao navegar entre *OBD-II*, *Início*, *Favoritos*, *Música*, *Gaveta* e *Configurações*.
- Manter 100% de fidelidade visual ao DNA **OEM Clean** (paletas Escuro/Claro/Automático, fontes embarcadas, bordas sutis, cartões `24.dp`, escala de leitura configurável) nos três módulos.
- Preservar integralmente os recursos já consolidados dos três projetos (parsers Maps/Waze, rádio FM, remoção de fundo do carro, motor ELM327 anti-clone, simulador de 6 cenários, computador de bordo Flex, DTC offline PT-BR, overlay sobre Waze/Maps, biblioteca local Media3 ExoPlayer com retomada de fila).
- Garantir **retomada instantânea de áudio (< 10 s, alvo 1–3 s)** ao ligar ou acordar a multimídia: a última faixa fica em cache local para tocar imediatamente (mesmo enquanto o pendrive USB ainda está montando), enquanto as demais faixas do USB/memória interna são carregadas em paralelo e encaixadas na fila sem cortar o áudio.
- Garantir **reconexão inteligente do OBD-II** após standby da multimídia (ACC sleep) ou retorno de apps externos, respeitando parada manual e protegendo bateria.
- Manter o app **leve em centrais multimídia (2–4 GB RAM)**: zero escaneamento bloqueante no boot, carregamento em segundo plano da biblioteca de músicas, pausa de animações/recomposições pesadas na página OBD quando fora de foco, e release compilado com R8 (`isMinifyEnabled = true`, `isShrinkResources = true`).
- Estruturar o código em **5 módulos Gradle** com fronteiras garantidas pelo compilador, facilitando crescimento futuro (novos temas, novos módulos ou reaproveitamento).

### Não-Objetivos (v1)
- **Não criar novos temas com widgets/gauges OBD na Tela Inicial nesta entrega** — apenas preparar o contrato de dados (`HomeThemeData`) para que temas futuros consumam telemetria OBD sem refatorar a arquitetura.
- **Não suportar modo retrato (celular em pé)** — o foco exclusivo é paisagem (`sensorLandscape`) para centrais multimídia e tablets automotivos.
- **Não adicionar streaming online próprio ao player "Música"** — ele continua focado em áudio local/USB/SD, convivendo com Spotify/YT Music/Rádio FM no Card de Mídia da Tela Inicial.
- **Não gerar APKs independentes para OBD ou Música nesta entrega** (embora a separação em módulos deixe essa opção aberta no futuro).

### Anti-Objetivos (o que caracteriza falha mesmo se o app compilar)
- O player nativo **"Música"** aparecer na Gaveta de Apps ou poder ser removido/substituído na grade de Favoritos.
- Flash de barras de status/navegação do Android ou sensação de "abrir outro app" ao entrar ou sair de *Música*.
- O Card de Mídia da Tela Inicial duplicar estado, gerar eco de controles ou parar de controlar *Música* caso o usuário não tenha concedido Acesso a Notificações.
- Alertas críticos do OBD-II (superaquecimento, falha de alternador, bateria baixa, MIL) ficarem ocultos quando o motorista estiver no *Início*, *Favoritos* ou *Música*, ou deixarem de aparecer por cima do Waze/Maps.
- Boot travado esperando pendrive USB montar para iniciar a música, ou corte/reinício de áudio quando o restante das faixas terminar de carregar em paralelo.
- Polling Bluetooth/ELM327 rodando sem adaptador configurado, desrespeitando parada manual do usuário ou drenando bateria em tablets longe do carro.

---

## 3. Abordagens Consideradas e Decisão Escolhida

Foram avaliadas três arquiteturas reais para unificar os três projetos:

| Abordagem | Como funciona | Trade-offs |
|---|---|---|
| **Opção 1 — Monólito Modular (`:app` único + 1 `Activity`)** | 1 módulo Gradle dividido em 4 pacotes (`core`, `launcher`, `music`, `obd`). | Mesma leveza pós-R8 e menor boilerplate Gradle; porém o isolamento entre áreas não é imposto pelo compilador e dificulta reaproveitar módulos em outros APKs no futuro. |
| **Opção 2 — Gradle Multi-Módulo (5 módulos + 1 `Activity`) *(Escolhida)*** | 5 módulos Gradle (`:app`, `:core-ui`, `:core-telemetry`, `:feature-music`, `:feature-obd`) compilados num único APK com 1 `MainActivity` Compose. | Mesma leveza no runtime após R8 que a Opção 1, porém com **isolamento rígido garantido pelo compilador** (impossível `:feature-music` vazar código de `:feature-obd`), testes isoláveis por módulo e base pronta para crescer ou reaproveitar módulos no futuro. Paga um custo inicial maior de configuração Gradle e interfaces de contrato. |
| **Opção 3 — Híbrido Multi-Activity (`MainActivity` + `MusicActivity`)** | Launcher/OBD na `MainActivity` e `320-music` como segunda `Activity` interna via `MediaSession`. | Menor adaptação inicial na navegação do `320-music`, mas mais pesada em RAM (2 janelas/árvores Compose), provoca transição de janela/flicker de barras na multimídia e fragmenta alertas OBD e configurações. |

**Decisão do usuário:** **Opção 2 (Gradle Multi-Módulo em 5 módulos)** — entrega a mesma leveza e fluidez de janela única na multimídia com fronteiras de compilação rígidas para escalar e reaproveitar com segurança.

---

## 4. Arquitetura dos 5 Módulos Gradle

### 4.1 Grafo de Dependências (estritamente acíclico)

```text
          :core-ui                      :core-telemetry
      (Tema OEM Clean,                 (Contratos puros:
       fontes, tokens,                  TelemetrySource, VehicleProfile,
       componentes OEM)                 ObdHomeTelemetry, NativeMusicController,
            ▲   ▲                        HomeThemeData, AppDeepLinkFactory)
            │   │                            ▲   ▲
     ┌──────┘   └──────────┐          ┌──────┘   └──────────┐
     │                     │          │                     │
:feature-music             │          │                :feature-obd
(Media3 ExoPlayer,         │          │                (ELM327, Bluetooth SPP,
 biblioteca local,         │          │                 Simulador, Trip Flex,
 Player/Library UI,        │          │                 Alertas, DTC PT-BR,
 MusicSettingsSection)     │          │                 ObdPageScreen,
     ▲                     │          │                 ObdSettingsSection)
     │                     │          │                     ▲
     └─────────────────────┴────┬─────┴─────────────────────┘
                                │
                              :app
               (DriveOsApplication, MainActivity,
                HomePagerScreen 3 páginas, DashboardPage,
                FavoritesPage, AppDrawerScreen,
                SettingsScreen unificada, OnboardingScreen,
                WelcomeSplashOverlay, CarNotificationListener,
                CompositeTelemetrySource, UnifiedMediaRepository)
```

- `:core-ui` não depende de nenhum outro módulo do projeto.
- `:core-telemetry` não depende de nenhum outro módulo do projeto.
- `:feature-music` depende **apenas** de `:core-ui` e `:core-telemetry`.
- `:feature-obd` depende **apenas** de `:core-ui` e `:core-telemetry`.
- `:app` depende dos 4 módulos e faz a composição final (*wiring* via `DriveOsApplication`).

### 4.2 Responsabilidades e Contratos de Cada Módulo

#### 1. `:core-ui` (`com.driveos.core.ui`)
Única fonte visual do aplicativo (substitui os temas separados de `car-launcher-minimal`, `obd-clean` e `320-music`):
- **Paletas OEM Clean (`DriveOsPalette`):**
  - *Escuro:* `background = #0E1014`, `surface = #171A21`, `surfaceElevated = #1E222B`, `border = #2A2F3A`, `textPrimary = #F4F6F9`, `textSecondary = #9AA3B2`, `textTertiary = #667085`, `ok = #10B981`, `warning = #F59E0B`, `critical = #EF4444`.
  - *Claro:* `background = #EEF1F5`, `surface = #FFFFFF`, `surfaceElevated = #F3F6FA`, `border = #D6DCE6`, `textPrimary = #11141A`, `textSecondary = #556070`, `textTertiary = #838E9E`, `ok = #059669`, `warning = #D97706`, `critical = #DC2626`.
  - Raios padrão: `cardCornerRadius = 24.dp`, `buttonCornerRadius = 18.dp`, `cardBorderWidth = 1.dp`.
  - 6 cores de destaque padrão: Azul OEM (`#3B82F6`), Ciano (`#06B6D4`), Âmbar (`#F59E0B`), Esmeralda (`#10B981`), Rubi (`#EF4444`), Titânio (`#94A3B8`).
- **Tipografia e escala:** `ThemeColorMode` (`DARK`, `LIGHT`, `AUTO`), `FontPreset` (`OEM_CLEAN`, `GEOMETRIC`, `CONDENSED`, `TECH`, `CUSTOM` com `.ttf`/`.otf` importada), `ReadingScale` (`NORMAL 1.0x`, `LARGE 1.15x`, `HUGE 1.30x`) e fontes embarcadas centralizadas neste módulo (`Inter`, `Barlow Condensed`, `Space Grotesk`, `Outfit`).
- **`LocalDriveOsTheme` (`CompositionLocal`):** fornece paleta, `isDark`, `accent`, `uiFont`, `numericFont`, `displayFont` e `scaleFactor` para todos os módulos. Também envolve o `MaterialTheme` com o `ColorScheme` correspondente para componentes Material 3.
- **Componentes OEM compartilhados:** `OemCard`, `OemSegmentedControl`, `OemSettingRow`, `OemBottomSheetPanel`, `OemStatusBadge`, `OemToastBanner`, `OemArcGauge`, `OemProgressBar`, `OemNumericValue`, `GlobalAlertBannerStrip`.

#### 2. `:core-telemetry` (`com.driveos.core.telemetry`)
Contratos leves que permitem integração entre `:app`, `:feature-obd` e `:feature-music` sem acoplamento circular:
- **Velocidade e Telemetria da Home:**
  - `SpeedSource` (`OBD`, `GPS`, `NONE`) e `SpeedSourcePreference` (`AUTO_OBD_FIRST`, `GPS_ONLY`).
  - `TelemetrySnapshot(speedKmh: Int, source: SpeedSource, hasSignal: Boolean, showVehicleImage: Boolean, isSignalLostWhileMoving: Boolean)`.
  - `TelemetrySource` (`val telemetry: StateFlow<TelemetrySnapshot>`, `start()`, `stop()`).
  - `ObdSpeedReading(speedKmh: Int, timestampMs: Long)` — fluxo leve exposto pelo `:feature-obd` para o `CompositeTelemetrySource` em `:app`.
- **Telemetria OBD para Temas Futuros e Alertas Globais:**
  - `GlobalObdAlert(id: String, title: String, message: String, metricBadge: String, isCritical: Boolean, opensDiagnostics: Boolean)`.
  - `ObdHomeTelemetry(isConnected: Boolean, isStreaming: Boolean, isSimulator: Boolean, speedKmh: Int?, rpm: Int?, coolantTempC: Int?, batteryVoltage: Double?, instantFuelKmL: Double?, averageFuelKmL: Double?, activeAlerts: List<GlobalObdAlert>)`.
  - `HomeThemeData` — contrato imutável preparado para futuros temas da Tela Inicial (carrega `obdTelemetry: ObdHomeTelemetry`, `vehicleProfile: UnifiedVehicleProfile`, além de metadados de estado do painel).
- **Perfil Unificado do Veículo (`UnifiedVehicleProfile` + `VehicleProfileRepository`):**
  - Única fonte de verdade persistida em DataStore próprio (`driveos_vehicle_prefs`), compartilhada por `:app` (Boas-vindas, Tela Inicial, Aba Veículo) e `:feature-obd` (cabeçalho OBD, computador de bordo Flex, limites de alerta).
  - Campos visuais/identidade: `name` (padrão `"Meu Carro"`), `vehicleImagePath`, `brandLogoPath`, `hideDefaultVehicleImage`, `welcomeEnabled`.
  - Campos mecânicos/Flex: `displacementLiters` (1.6), `fuelType` (`GASOLINE_E27`, `ETHANOL_E100`, `DIESEL`), `fuelCalibrationPercent` (100), `volumetricEfficiency` (0.82), `coolantWarningC` (105), `coolantCriticalC` (112), `coldEngineRpmLimit` (3500), `redlineRpm` (6500).
- **Ponte In-Process do Player Nativo ("Música"):**
  - `NativeMusicSnapshot(isPrepared: Boolean, isFromCache: Boolean, isQueueHydrating: Boolean, isPlaying: Boolean, hasTracks: Boolean, hasAudioPermission: Boolean, trackId: Long?, title: String, artist: String, album: String, artworkUri: String?, cachedArtworkPath: String?, contentUri: String?, accentColor: Int?, secondaryAccentColor: Int?)`.
  - `NativeMusicController`: `val state: StateFlow<NativeMusicSnapshot>`, `togglePlayPause()`, `skipNext()`, `skipPrevious()`, `suspend fun resumeLastOrStart(): Boolean` (fluxo assíncrono que toca imediatamente pelo cache local se disponível ou conecta/escaneia sob demanda; retorna `false` se faltar permissão e não houver cache nem faixas, sinalizando ao `:app` para abrir a tela *Música*), e `fun onDeviceBootOrWake(externalMediaCurrentlyPlaying: Boolean)`.
- **Deep-Links e Host de Serviços:**
  - `enum class DriveOsDeepLink { HOME, OBD_DASHBOARD, OBD_DIAGNOSTICS, MUSIC_PLAYER, MUSIC_LIBRARY }`.
  - `interface AppDeepLinkFactory { fun createIntent(target: DriveOsDeepLink): Intent }`.
  - `interface AppDeepLinkHost { val deepLinkFactory: AppDeepLinkFactory }` — implementado por `DriveOsApplication` em `:app` para que `ObdForegroundService`, `AlertOverlayController` e `MusicPlaybackService` abram a `MainActivity` na tela correta sem conhecer a classe `MainActivity`.

#### 3. `:feature-music` (`com.driveos.feature.music`)
Porta integralmente o motor e as telas de `320-music`, adaptados ao `DriveOsTheme` e à navegação interna do DriveOS:
- **Motor de reprodução e Cache Instantâneo:** `MusicPlaybackService` (Media3 `MediaSessionService` + `MediaBrowserService` + `MediaButtonReceiver` + `onPlaybackResumption`), `PlaybackController`, `AudioLibraryRepository` (`MediaStore` + `ContentObserver` + listener de montagem USB `ACTION_MEDIA_MOUNTED`), `LastTrackCacheManager`, `LibraryLogic`, `ArtworkLoader`, `TrackBitmapLoader`, `MediaItemMapper`, `MusicPreferencesRepository` (`driveos_music_prefs`).
- **Retomada Instantânea (< 10 s, alvo 1–3 s) + Hidratação Progressiva de USB/Memória Interna:**
  - `MusicFeatureCoordinator` (implementa `NativeMusicController`, hospedado via `interface MusicCoordinatorHost` em `DriveOsApplication`).
  - **Cache da última faixa (`LastTrackCacheManager`):** sempre que uma faixa toca no *Música*, copia em `Dispatchers.IO` apenas essa **1 faixa ativa** para `filesDir/last_track_cache/` *(decisão técnica proposta: limite máximo de 30 MB por arquivo, sempre sobrescrevendo o arquivo anterior para nunca acumular espaço)*, junto com a capa em miniatura (`cached_cover.jpg`) e os metadados completos (`title`, `artist`, `album`, `durationMs`, `positionMs`, `accentColor`, `secondaryAccentColor`, `originalTrackId`, `originalContentUri`, `queueTrackIds`, `contextLabel`, `shuffleEnabled`, `repeatMode`) em `driveos_music_prefs`.
  - **Ao ligar ou acordar do standby (`onDeviceBootOrWake`):**
    1. O Card de Mídia já recebe instantaneamente os metadados/capa do cache local (`isFromCache = true`) sem esperar `MediaStore`.
    2. Se `autoPlayOnWake == true` *(padrão: ligado, configurável em Configurações → Música)* e existir arquivo válido no cache local *(decisão técnica proposta: e nenhum player externo como Spotify/Rádio FM estiver tocando ativamente no instante do wake)*: **sempre dá Play automático** direto do arquivo em `filesDir/last_track_cache/` a partir da última `positionMs`, mesmo que a música estivesse pausada antes de desligar/dormir — garantindo áudio em ~1–3 s antes mesmo de o pendrive USB terminar de montar.
    3. Em paralelo (`Dispatchers.IO`), o `AudioLibraryRepository` escaneia o `MediaStore` *(decisão técnica proposta: escutando `ACTION_MEDIA_MOUNTED` e fazendo retries leves aos 2 s, 5 s, 10 s e 18 s caso a lista inicial venha incompleta enquanto o USB monta)*.
    4. **Costura sem corte de áudio:** assim que a biblioteca completa (USB + memória interna) fica disponível, o `PlaybackController` reconstrói a fila salva (`queueTrackIds` ou lista filtrada) **ao redor do item atualmente tocando** usando `player.addMediaItems(0, tracksBefore)` e `player.addMediaItems(tracksAfter)` — sem interromper nem reiniciar a faixa em reprodução, permitindo pular automaticamente ao fim da música ou nos botões Anterior/Próxima.
    5. Se `autoPlayOnWake == false`, não liga o `ExoPlayer` nem escaneia o `MediaStore` no boot; exibe apenas os metadados/capa em cache pausados no Card de Mídia e executa os passos 2–4 assim que o usuário tocar em Play ou abrir *Música*.
  - Extrai `accentColor` e `secondaryAccentColor` da capa via `Palette` (mesma lógica do launcher) para alimentar o Card de Mídia na Tela Inicial com iluminação dinâmica sem atraso.
- **UI (`MusicFeatureScreen`):**
  - Usa 100% `LocalDriveOsTheme` (cores, fontes, escala de leitura, modo Escuro/Claro/Automático). Remove os controles redundantes de tema próprio (`ThemeMode`, `dynamicColor`) do `320-music` original.
  - Mantém o layout automotivo em paisagem:
    - `LibraryScreen`: barra lateral OEM fixa (`OemSideRail`) com **botão no topo `Painel` (voltar ao launcher)**, busca, abas (`Músicas`, `Pastas`, `Álbuns`, `Favoritos`, `Artistas`), mini-player inferior e engrenagem no rodapé chamando `onOpenMusicSettings()`.
    - `PlayerScreen`: capa grande, gradiente opcional da capa, seek bar, controles grandes (`>= 56.dp`), fila em bottom sheet, favorito, shuffle/repeat, botão voltar (para Biblioteca), atalho rápido `Painel` e engrenagem chamando `onOpenMusicSettings()`.
    - `PermissionScreen`: exibida dentro de *Música* caso o usuário ainda não tenha concedido permissão de áudio local (`READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE`), com botão para solicitar permissão e botão *Voltar ao Painel*.
- **Configurações embarcáveis (`MusicSettingsSection`):**
  - Composable renderizado dentro da aba **Música** na tela de Configurações unificadas em `:app`: **tocar automaticamente ao ligar/acordar** (padrão: ligado), visualização de pastas (*Direto* / *Árvore*), gerenciar pastas ocultas (ocultar/restaurar), ignorar áudios curtos (`< 45s`), gradiente da capa no player e manter tela acesa no player.

#### 4. `:feature-obd` (`com.driveos.feature.obd`)
Porta integralmente o motor resiliente e as telas de `obd-clean`, adaptado para a página dedicada do DriveOS:
- **Motor OBD-II:** `Elm327Parser`, `Elm327Session`, `PriorityPollingScheduler`, `ConnectionPolicy`, `BluetoothSppTransport`, `SimulatedObdTransport` (6 cenários), `TripComputerEngine`, `SmartAlertEngine`, `OfflineDtcRepository` + `SaeJ2012Decoder` + asset `dtc_ptbr.json`, `ObdForegroundService` (`connectedDevice`), `AlertOverlayController` (`SYSTEM_ALERT_WINDOW` + fallback heads-up + áudio com *ducking*), `ObdRuntimeCoordinator` (hospedado via `interface ObdCoordinatorHost` em `DriveOsApplication`), `ObdSettingsRepository` (`driveos_obd_prefs`).
- **Conexão com `:core-telemetry` e Ciclo de Reconexão Inteligente (Launcher Persistente):**
  - Lê `VehicleProfileRepository` para nome, cilindrada, combustível Flex, calibração e limiares de alerta (removendo cópia duplicada de `VehicleProfile` dentro de `ObdSettings`).
  - Publica `obdHomeTelemetry: StateFlow<ObdHomeTelemetry>` e `obdSpeedFlow: StateFlow<ObdSpeedReading?>`.
  - Ao atualizar `fuelType` pelo atalho rápido na aba *Viagem*, grava diretamente no `VehicleProfileRepository` unificado.
  - Em `AlertOverlayController` e `ObdForegroundService`, usa `AppDeepLinkHost` para abrir `DriveOsDeepLink.OBD_DASHBOARD` (ou `OBD_DIAGNOSTICS` em alerta MIL) e atualiza rótulos de notificação/overlay para **"DriveOS Launcher"**.
  - **Reconexão automática ao acordar/retomar (ACC sleep & troca de app):**
    - `ObdRuntimeCoordinator` registra explicitamente `DisconnectReason` (`NONE`, `USER_STOPPED`, `IGNITION_TIMEOUT`, `OUT_OF_RANGE`, `BACKGROUND_OFF`, `ERROR`).
    - Quando `autoReconnectOnStart == true`, há dispositivo pareado salvo e permissão `BLUETOOTH_CONNECT` concedida: reconecta na abertura fria **e também** ao acordar do standby (`ACTION_SCREEN_ON`) ou ao retornar ao primeiro plano (`onStart()` após Waze/Maps com `backgroundMonitoringEnabled = false` ou após timeout de ignição/alcance).
    - **Respeito à parada manual e economia de bateria:** se o motorista tocou manualmente em **Parar** (ou *Desconectar* na notificação), `lastDisconnectReason = USER_STOPPED` impede reconexão automática em wakes/resumos *(decisão técnica proposta: até o usuário tocar em Conectar ou ocorrer novo boot frio do processo)*. Demais tentativas automáticas por wake/resume respeitam **cooldown mínimo de 60 s** *(decisão técnica proposta)* para evitar drenar bateria em tablets longe do carro.
    - **Compatibilidade Android 14/15 (`targetSdk = 35`):** *(decisão técnica proposta)* `ObdForegroundService` (`connectedDevice`) só é iniciado quando o processo está em primeiro plano (`isAppInForeground == true`), evitando `ForegroundServiceStartNotAllowedException`.
- **UI da Página Dedicada (`ObdPageScreen`):**
  - **Sem `NavigationRail` lateral**, aproveitando 100% da largura paisagem 16:9.
  - **Barra superior limpa (estilo OEM Clean):**
    - Esquerda: controle segmentado com as 3 abas internas **`Painel` | `Viagem` | `Diagnóstico`**.
    - Direita: pílula de status da conexão (`Desconectado`, `Simulador • 5,0 Hz`, `ELM327 • 4,8 Hz`, `Aguardando ignição`, etc.), botão **`Conectar` / `Parar`** e botão **`Ajustes OBD`** (abre a tela de Configurações unificadas direto na aba `OBD-II`).
  - **Sub-abas:**
    - `Painel`: seletor dos 3 layouts curados (`Cluster`, `Grade Técnica`, `Estrada`) + botão `Slots` (ou toque longo em qualquer card/mostrador) para trocar PIDs + atalho de ligar Simulador quando desconectado.
    - `Viagem`: computador de bordo Flex (distância, tempo ativo/movimento, vel. média/máx., temp. máx. água, consumo instantâneo/médio, troca rápida E27/E100/Diesel, zerar viagem).
    - `Diagnóstico`: leitura `Mode 03`/`07`/`0101`, lista DTC offline em PT-BR, limpeza `Mode 04` com confirmação em 2 passos, copiar/compartilhar relatório.
  - **Controle de leveza (`isVisible: Boolean`):** quando a página OBD não está visível no `HorizontalPager`, a UI pausa animações/recomposições pesadas dos mostradores (mantendo o `ObdRuntimeCoordinator`, o computador de bordo, o `ObdSpeedFlow` e o motor de alertas rodando normalmente).
- **Configurações embarcáveis (`ObdSettingsSection`):**
  - Composable renderizado dentro da aba **OBD-II** nas Configurações unificadas em `:app`: seleção de adaptador Bluetooth pareado (pedindo `BLUETOOTH_CONNECT` sob demanda), reconexão automática ao iniciar, **fonte do velocímetro da Home (`Automático: OBD → GPS` / `Somente GPS`)**, modo compatibilidade clones v2.1, monitoramento em segundo plano, alertas sonoros, permissão e teste de banner flutuante sobre Waze/Maps, Simulador (liga/desliga + 6 cenários) e Log ELM327 copiável.

#### 5. `:app` (`com.driveos.launcher`)
Casca principal do Launcher, composição dos 4 módulos e integração das regras de negócio unificadas.

---

## 5. Experiência de Uso e Fluxos Principais (Decisões Fechadas)

### 5.1 Estrutura do Pager Principal (3 Páginas)
`HomePagerScreen` usa `HorizontalPager(pageCount = 3, initialPage = 1)`:

```text
[ Página 0: OBD-II ]  ◀━━━  [ Página 1: Início (Padrão) ]  ━━━▶  [ Página 2: Favoritos ]
```

- Ao abrir o app ou pressionar o botão físico **Home** (tratado em `onNewIntent`), o launcher fecha telas secundárias (`Music`, `Drawer`, `Settings`) e retorna suavemente para a **Página 1 (`Início`)**.
- Indicador discreto de 3 pontos na base da tela.
- `BackHandler`: em `Page 0` ou `Page 2`, volta para `Page 1 (Início)`.
- **Conflito de gestos no `HorizontalPager`:** nenhuma sub-tela de `Page 0 (OBD-II)` utiliza scroll horizontal (os 3 layouts usam grades/linhas fixas e seletores segmentados), garantindo deslize limpo entre `OBD-II` e `Início`.

### 5.2 Página 1 — Início (`DashboardPage`)
- Mantém 100% do layout OEM Clean atual do `car-launcher-minimal` (`58% / 42%`, inversão de lados, slots configuráveis, modos tela cheia `Painel Completo`, `Somente Música`, `Somente GPS`, `Somente Hora`, `Somente Velocidade`).
- **Não adiciona gauges OBD extras no tema OEM Clean atual**, mas recebe `HomeThemeData` já populado para que temas futuros possam renderizar dados OBD na Home.
- **Velocímetro (`CompositeTelemetrySource`):**
  - Usa `SpeedStateMachine` (histerese: entra em movimento `> 8 km/h`, volta para parado `< 3 km/h` por `~5 s`).
  - Se `speedSourcePreference == AUTO_OBD_FIRST` e o OBD-II estiver transmitindo velocidade válida nos últimos `3 s`, usa a velocidade da ECU (`source = SpeedSource.OBD`); caso contrário faz fallback automático e transparente para o GPS (`SpeedometerTracker`).
  - Se `speedSourcePreference == GPS_ONLY`, usa exclusivamente GPS.
- **Card de Mídia (`UnifiedMediaRepository` — Híbrido Inteligente):**
  - 4 camadas de fonte:
    1. **Nativo (`Música`):** estado direto do `NativeMusicController` em memória (zero latência, funciona mesmo sem Acesso a Notificações).
    2. **`MediaSession` externa:** Spotify, YouTube Music, etc. — filtrando obrigatoriamente `controller.packageName != context.packageName` para eliminar eco/duplicação com o próprio `MusicPlaybackService`.
    3. **Notificação fallback:** players nativos de centrais Android sem `MediaSession` padrão.
    4. **Rádio FM:** broadcasts nativos da central (`HeadUnitRadioReceiver`).
  - **Prioridade dinâmica:**
    - Qualquer fonte que esteja tocando (`isPlaying == true`) assume imediatamente o Card de Mídia.
    - Quando nada está tocando (pausado/ocioso): mantém a última fonte ativa da sessão; se ainda não houve reprodução externa na sessão e existir faixa salva no cache do player nativo (`NativeMusicSnapshot.isFromCache || isPrepared`), exibe imediatamente a capa/título/artista dessa faixa pronta para 1 toque em Play (ou já tocando quando `autoPlayOnWake` estiver ligado). Caso não haja faixa em cache nem sessão ativa, exibe o estado ocioso apontando para o **player padrão** configurado (`defaultMusicSource`, cujo valor inicial de fábrica é `"internal://driveos/music"` — **"Música"**).
  - **Ações no Card:**
    - `Play/Pause`, `Anterior`, `Próxima` são roteados para a fonte ativa (ou, se ocioso em `"Música"`, chamam `nativeMusicController.resumeLastOrStart()`; se faltar permissão ou não houver faixas, abre `ScreenRoute.Music`).
    - Tocar na capa/título do Card: se a fonte atual/ociosa for `"Música"`, abre `ScreenRoute.Music(initial = PLAYER)` dentro da própria `MainActivity`; se for app externo (Spotify, YT Music, etc.), abre o app externo.

### 5.3 Página 2 — Favoritos (`FavoritesPage`) e Gaveta de Apps (`AppDrawerScreen`)
- Grade `4×2` (8 tiles):
  - **Slot 7 (fixo, canto inferior direito):** `"Gaveta de Apps"`.
  - **Slots 0..6 (7 espaços de favoritos):**
    - O player nativo é representado pelo token reservado `NATIVE_MUSIC_TOKEN = "internal://driveos/music"`, exibido com ícone dedicado (no estilo OEM Clean — colorido suave no modo padrão e traço fino monocromático quando `useOemIcons = true`) e rótulo exatamente **"Música"**.
    - **Invariante obrigatória:** `NATIVE_MUSIC_TOKEN` começa no **Slot 0** (topo esquerdo) e **sempre ocupa exatamente 1 slot entre `0..6`**. Ao carregar ou gravar preferências, o repositório garante essa invariante (se ausente, restaura no primeiro slot livre ou no Slot 0; se duplicado, remove duplicatas).
    - **Toque curto em "Música":** abre `ScreenRoute.Music` (vai direto ao `PlayerScreen` se já existir faixa tocando/preparada ou restaurável, ou ao `LibraryScreen` se biblioteca vazia/sem faixa ativa).
    - **Toque longo em "Música":** abre o bottom sheet OEM **sem** opção *"Remover"* e **sem** opção *"Trocar app"*, oferecendo apenas **"Mover posição"** (abre um seletor visual rápido dos slots `0..6` — ou modo troca na própria grade — que troca o slot de `"Música"` com o slot destino, seja ele ocupado por outro app ou vazio).
    - **Toque longo em qualquer outro favorito (`0..6`):** oferece **"Trocar app"**, **"Mover posição"** (inclusive podendo trocar de lugar com `"Música"`) e **"Remover"**.
- **Gaveta de Apps (`AppDrawerScreen`):**
  - `InstalledAppsRepository` filtra `packageName != context.packageName`, garantindo que nem o DriveOS Launcher nem o player nativo **"Música"** jamais apareçam na Gaveta de Apps ou no seletor de apps da gaveta.
  - Mantém grade `5×3` paginada horizontalmente, esconder apps, reordenar e tamanho de ícone.

### 5.4 Faixa Global de Alertas OBD-II (`GlobalAlertBannerStrip`)
- Posicionada no topo da `MainActivity`, visível acima de **qualquer tela interna** (`OBD-II`, `Início`, `Favoritos`, `Música`, `Gaveta`, `Configurações`) sempre que o `ObdRuntimeCoordinator` emitir um alerta ativo não silenciado.
- Tocar no botão **Silenciar** silencia o alerta na viagem atual; tocar no corpo do banner navega imediatamente para a **Página 0 (`OBD-II`)** (ou direto na sub-aba **Diagnóstico** quando for alerta de MIL / luz de injeção).
- Quando o DriveOS Launcher estiver em segundo plano (motorista usando Waze/Google Maps), o `ObdRuntimeCoordinator` delega ao `AlertOverlayController` (banner flutuante `SYSTEM_ALERT_WINDOW` com fallback para notificação heads-up e áudio com *ducking*).

### 5.5 Tela de Configurações Unificadas (`SettingsScreen`)
Estilo Polestar/Tesla com menu lateral esquerdo e painel direito limpo, suportando abertura direta em qualquer aba (`initialTab`):

| Aba | Conteúdo unificado |
|---|---|
| **Painel** | Inverter lados da Home, slot principal, slot secundário superior/inferior, relógio (24h/12h, alinhamento, tamanho), tela cheia imersiva. |
| **Música** | Player padrão no Card de Mídia (*Música (nativo)* como padrão + apps de mídia instalados), capa de fallback personalizada + `MusicSettingsSection` (**tocar automaticamente ao ligar/acordar**, pastas Direto/Árvore, pastas ocultas, ignorar `< 45s`, gradiente no player, manter tela acesa no player). |
| **OBD-II** | `ObdSettingsSection` (adaptador Bluetooth pareado, reconexão automática, **fonte do velocímetro: Automático OBD→GPS / Só GPS**, compatibilidade clones, monitoramento em 2º plano, áudio crítico, permissão/teste de banner flutuante, simulador + 6 cenários, log ELM327). |
| **Aparência** | Cor dinâmica da capa, cor fixa (6 opções), ícones OEM monocromáticos, preset de fonte + importar `.ttf`/`.otf`, escala de leitura. |
| **Veículo** | Identidade visual (nome do carro, foto PNG com remoção de fundo, logo da marca, tela de boas-vindas), Navegação (app padrão Maps/Waze, Casa/Trabalho com GPS atual, modo direção bloquear pop-ups) e **Motor & Consumo OBD** (cilindrada, combustível Flex E27/E100/Diesel, calibração %, eficiência volumétrica, limites de alerta água/RPM) — todos salvos no `VehicleProfileRepository` único. |
| **Temas** | Tema **OEM Clean** (Escuro / Claro / Automático + modos tela cheia da Home) e espaço preparado para temas futuros com telemetria OBD na Tela Inicial. |
| **Informações** | Guia rápido unificado (Launcher + Música + OBD-II), bloco *Apoie o projeto*, diagnóstico de notificações e rádio FM, link para *Permissões*, versão do app. |
| **Permissões** | Exibida no menu com indicador vermelho quando faltar permissão essencial do Launcher, e acessível também pela aba *Informações* para gerenciar todas as permissões (Launcher, Música e OBD-II). |

### 5.6 Onboarding Enxuto e Permissões
- Exibido na primeira abertura (`!onboardingCompleted`), com visual OEM Clean:
  1. **Acesso a Notificações** (navegação Maps/Waze e apps externos de mídia) — *essencial*.
  2. **Localização (GPS)** (velocímetro de fallback e localização atual Casa/Trabalho) — *essencial*.
  3. **Definir como Launcher Padrão** — *essencial*.
  4. **Acesso às Músicas Locais (`READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE`)** — *opcional* (pode pular e conceder ao abrir "Música").
- **Permissões sob demanda (OBD-II):** `BLUETOOTH_CONNECT` (Android 12+), `POST_NOTIFICATIONS` (Android 13+) e `SYSTEM_ALERT_WINDOW` (banner flutuante sobre Waze/Maps) **não** aparecem no onboarding inicial — são solicitadas de forma contextual apenas quando o usuário conecta um adaptador Bluetooth ou ativa o monitoramento/banner em segundo plano na aba `OBD-II`.

---

## 6. Persistência, Manifesto e Requisitos de Leveza

### 6.1 Persistência (4 DataStores isolados)
- `driveos_launcher_prefs` (`:app`) — layout, tema, fontes, favoritos (com invariante do `NATIVE_MUSIC_TOKEN`), apps ocultos, ordem da gaveta, endereços Casa/Trabalho, onboarding, `defaultMusicSource`, `lastMediaSource`, `speedSourcePreference`.
- `driveos_vehicle_prefs` (`:core-telemetry`) — `UnifiedVehicleProfile`.
- `driveos_music_prefs` (`:feature-music`) — configurações da biblioteca/player, faixas favoritas, ordenação, sessão salva (`SavedPlaybackSession`).
- `driveos_obd_prefs` (`:feature-obd`) — adaptador Bluetooth salvo, flags de conexão/simulador/clones/alertas, layouts e slots de PIDs, snapshot da viagem atual (`TripSnapshot`).

### 6.2 Manifesto e Serviços (merge dos 5 módulos)
- `:app`: `MainActivity` (`sensorLandscape`, `singleTask`, `clearTaskOnLaunch`, `stateNotNeeded`, 2 intent-filters separados: `MAIN/LAUNCHER` e `MAIN/HOME/DEFAULT`), `CarNotificationListener` (`BIND_NOTIFICATION_LISTENER_SERVICE`), `<queries>` para apps launcher, `MediaBrowserService`, Maps, Waze, Spotify, YT Music (sem `QUERY_ALL_PACKAGES`), permissões de localização, rede e DND.
- `:feature-music`: `MusicPlaybackService` (`foregroundServiceType="mediaPlayback"`, `MediaSessionService` + `MediaBrowserService`), `MediaButtonReceiver`, permissões `READ_MEDIA_AUDIO`, `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`), `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`.
- `:feature-obd`: `ObdForegroundService` (`foregroundServiceType="connectedDevice"`), permissões `BLUETOOTH`/`BLUETOOTH_ADMIN` (`maxSdkVersion="30"`), `BLUETOOTH_CONNECT`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`, `POST_NOTIFICATIONS`, `SYSTEM_ALERT_WINDOW`.

### 6.3 Stack e Build Release
- Kotlin `2.0.21` • AGP `8.7.3` • Java 17 • `minSdk = 26` • `compileSdk = 35` • `targetSdk = 35`.
- Compose BOM `2024.10.01`, Media3 `1.5.1`, DataStore `1.1.1`, Coil `2.7.0`, Palette KTX `1.0.0`, Coroutines `1.8.1`.
- Build `release` em `:app` com `isMinifyEnabled = true`, `isShrinkResources = true` e `consumer-rules.pro` em `:feature-music` e `:feature-obd` garantindo preservação de classes de serviço, Media3 e deserialização de `dtc_ptbr.json`.

---

## 7. Estratégia de Testes e Verificação

1. **Migração integral das suítes unitárias existentes para seus respectivos módulos:**
   - `:app`: `DrawerOrderTest`, `NavigationParsersTest`, `OemFeaturesTest`, `SpeedStateMachineTest`, `VehicleImageProcessorTest`.
   - `:feature-obd`: `Elm327ParserTest`, `Elm327SessionTest`, `PriorityPollingSchedulerTest`, `ConnectionPolicyTest`, `TripComputerEngineTest`, `SmartAlertEngineTest`, `OfflineDtcRepositoryTest`.
   - `:feature-music`: `LibraryLogicTest`, `RepeatModeTest`, `TimeFormatterTest`.
2. **Novos testes unitários obrigatórios para os contratos de unificação:**
   - `FavoritesInvariantTest` (`:app`): verifica padrão no Slot 0, movimentação/troca entre slots `0..6`, impossibilidade de remoção e autocorreção se ausente ou duplicado.
   - `CompositeTelemetrySourceTest` (`:app`): verifica prioridade `OBD → GPS`, timeout de fallback após perda de pacote OBD e modo `GPS_ONLY`.
   - `UnifiedMediaRepositoryTest` (`:app`): verifica prioridade híbrida inteligente (nativo tocando vs externo tocando vs rádio FM vs faixa em cache pausada vs ocioso com padrão `"Música"`), filtro do próprio pacote para evitar eco da `MediaSession` e roteamento de ações.
   - `LastTrackCacheAndQueueHydrationTest` (`:feature-music`): verifica cache de 1 faixa (limite 30 MB, sobrescrita), disparo do auto-play no wake/boot e costura sem corte da fila USB/memória interna ao redor da faixa em reprodução.
   - `ObdWakeReconnectPolicyTest` (`:feature-obd`): verifica `DisconnectReason` (`USER_STOPPED` bloqueia auto-reconnect; `IGNITION_TIMEOUT`/`OUT_OF_RANGE`/`BACKGROUND_OFF` permitem), cooldown de 60 s e guarda de primeiro plano Android 14/15.
   - `VehicleProfileSyncTest` (`:core-telemetry` / `:feature-obd`): verifica consistência de atualização de combustível e perfil único entre aba Veículo e aba Viagem.
3. **Validação de build completo:** `.\gradlew.bat testDebugUnitTest assembleDebug testReleaseUnitTest assembleRelease` gerando APK release otimizado com R8 sem erros nem avisos quebrados.

---

## 8. O que fica a critério do implementador (Builder)

- Desenho vetorial exato do ícone do app **DriveOS Launcher** e do ícone nativo do tile **"Música"** (respeitando o estilo OEM Clean e a variante monocromática fina quando `useOemIcons = true`).
- Micro-animações Compose, durações de transição entre rotas e ajustes finos de padding/tipografia para diferentes proporções de telas automotivas landscape (`1024×600`, `1280×720`, `1920×720`, `2000×1200`).
- Organização interna de helpers privados e arquivos `consumer-rules.pro` por módulo.
- Fluxo visual exato do seletor de posição ao clicar em *"Mover posição"* no toque longo dos Favoritos (seletor em grade no bottom sheet ou modo de toque-para-trocar direto na grade `4×2`).
