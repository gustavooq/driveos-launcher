<div align="center">

<img src="docs/assets/hero-banner.jpg" alt="DriveOS Launcher — Cockpit Automotivo Android" width="100%" />

<br />

# 🚗 DriveOS Launcher

**Cockpit automotivo completo para multimídias Android — Launcher + Player Nativo + OBD-II + GPS Nativo com Mapas Offline em ~10,5 MB.**

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-1.9%20%7C%20Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![APK Size](https://img.shields.io/badge/Release%20APK-~10.5%20MB-0EA5E9?style=for-the-badge)](#arquitetura-e-performance)
[![Tests](https://img.shields.io/badge/Unit%20Tests-163%20Passing-10B981?style=for-the-badge)](#como-compilar)
[![License](https://img.shields.io/badge/Edi%C3%A7%C3%B5es-Gr%C3%A1tis%20%26%20PRO-2563EB?style=for-the-badge)](#edi%C3%A7%C3%B5es-gr%C3%A1tis-vs-pro)

*Ligue o carro e deixe o DriveOS cuidar do resto: música retomando automaticamente, telemetria OBD-II em tempo real, navegação estilo Waze com alertas de radar offline e temas inspirados nas principais montadoras.*

</div>

---

## ✨ O que é o DriveOS Launcher?

O **DriveOS Launcher** foi projetado especificamente para **centrais multimídias Android (landscape `800×480` até `1280×720`)** com foco em uso diário sem distrações, inicialização rápida, baixo consumo de RAM/GPU e visual de fábrica (*OEM*).

Ele unifica em um único aplicativo modular **quatro pilares essenciais do carro**:
1. **Launcher Automotivo & Temas de Montadoras**
2. **Player de Música Nativo (USB / armazenamento local + integração com apps externos e rádio nativo)**
3. **Painel OBD-II Completo (ELM327 Bluetooth SPP + Computador de Bordo + Mapa de Velocidade)**
4. **GPS Nativo estilo Waze (MapLibre vetorial offline + rotas passo a passo + radares locais)**

---

## 🎨 Temas Inspirados em Montadoras

<div align="center">
  <img src="docs/assets/themes-showcase.jpg" alt="Temas DriveOS: OEM Clean, Volkswagen VW Play e BMW iDrive" width="100%" />
</div>

Todos os temas são construídos em **Jetpack Compose + Vetores puros** (menos de ~25 KB por tema no APK e **0 byte de RAM** para temas não selecionados):

| Tema | Edição | Destaques |
| :--- | :---: | :--- |
| **OEM Clean** | `Grátis` | Visual minimalista de alto contraste inspirado em Polestar/Tesla, cards configuráveis, relógio ajustável e foto personalizada do veículo. |
| **Volkswagen (VW Play)** | `PRO` | Fundo azul VW Play, barra vertical fixa à esquerda (GPS, Volume +/−, Mudo, Apps), abas *Desde ligado / Longo prazo / Música*, autonomia ao lado do carro e 4 métricas no rodapé. |
| **BMW iDrive** | `PRO` | Cockpit de 3 colunas (*Navegação*, *Relógio + Clima/OBD & Meu Veículo*, *Tocando agora*) + dock inferior flutuante de favoritos. Totalmente configurável (Azul BMW / Âmbar / M Sport, Clima via Open-Meteo e 3 indicadores OBD-II à escolha). |

---

## 🚀 Módulos Integrados

<div align="center">
  <img src="docs/assets/features-showcase.jpg" alt="GPS estilo Waze, OBD-II com Mapa de Velocidade e Player de Música Nativo" width="100%" />
</div>

### 🧭 GPS Nativo estilo Waze + Modo Clean
- **Visual Dia & Noite** com nomes de ruas/avenidas, linha de rota roxa, câmera 3D adaptativa à velocidade, alternância `2D/3D` e controles de zoom.
- **Modo Clean na Tela Inicial (0% GPU):** exibe apenas seta de manobra, distância, nome da rua, ETA e aviso de radar sem instanciar o motor de mapa na Home.
- **Cache Offline Inteligente (MapLibre):** baixe regiões de **10 km, 20 km, 30 km ou 50 km**, acumule várias cidades e conte com **download automático apenas do corredor da rota** ao viajar para fora das áreas salvas.
- **Base Híbrida de Radares 100% Offline:** OpenStreetMap Brasil embarcado + atualização online + importação de `.txt` (MapaRadar / iGO) com alertas configuráveis (`300 m / 500 m / 800 m` e som).
- **Atalhos Casa / Trabalho + 5 Destinos Recentes** integrados direto na busca e na Home.

### ⚡ OBD-II, Computador de Bordo & Mapa de Velocidade
- **Navegação vertical fluida (`VerticalPager`)** com 4 telas e topo minimalista:
  - **↑ Acima:** **Mapa da Viagem & Mapa de Velocidade** (rota gravada 100% offline colorida por faixa de velocidade `0–30 / 30–70 / 70–100 / 100+ km/h`, pins de Início/Fim/Pico e seletor para todas as viagens salvas).
  - **Painel (Padrão):** 3 layouts (*Cluster*, *Grade Técnica* e *Estrada*) com slots personalizáveis — incluindo **Combustível no Tanque (`L`)** e **Autonomia Estimada (`km`)**.
  - **↓ Viagem:** consumo instantâneo e médio (Flex: Gasolina E27, Etanol E100, Diesel), tanque, autonomia, botão dedicado **"Zerar vel. média"** e **histórico de até 30 viagens**.
  - **↓↓ Diagnóstico:** leitura e limpeza de códigos de falha (**DTCs**) com tradução offline em português e relatório copiável/compartilhável.
- **Alertas Inteligentes em Segundo Plano:** banner flutuante sobre outros apps para superaquecimento, bateria/alternador, RPM com motor frio e luz MIL — com controle liga/desliga individual por alerta.
- **Modo Simulador Embutido:** teste todo o painel, consumo, alertas e DTCs sem precisar estar conectado ao carro.

### 🎵 Player de Música Nativo & Áudio Unificado
- Reprodução nativa de arquivos locais e pendrives USB com navegação por **Pastas** (botões `Pasta −` / `Pasta +`), Álbuns, Artistas e Favoritas.
- **Retomada automática ao ligar/acordar a multimídia** com *fade-in* suave.
- Integração automática com players externos (Spotify, YouTube Music) e **leitura da rádio nativa da multimídia** via notificações do sistema.
- **Cor dinâmica** extraída da capa do álbum (opcional).

### 💾 Backup & Restauração (`.driveos`)
- Exporte e restaure em um único arquivo `.driveos`: favoritos, cards, aparência, temas, Casa/Trabalho, perfil do veículo (com foto e logo), calibração OBD-II e configurações do GPS.

---

## 💎 Edições: Grátis vs PRO

| Recurso | Grátis (Sem Anúncios) | PRO |
| :--- | :---: | :---: |
| Tema **OEM Clean** (Claro / Escuro / Auto + Cor Dinâmica) | ✅ | ✅ |
| Player de Música Nativo com Pastas + Retomada Automática | ✅ | ✅ |
| Favoritos, Gaveta de Apps, Foto/Logo do Veículo e Boas-Vindas | ✅ | ✅ |
| Painel **OBD-II Completo** (Layouts, Alertas, DTCs, Histórico 30, Mapa de Velocidade) | — | ✅ |
| **GPS Nativo estilo Waze** (Mapas Offline, Modo Clean, Rotas e Radares) | — | ✅ |
| Pacote de **Temas de Montadoras** (**Volkswagen VW Play**, **BMW iDrive** e futuros) | — | ✅ |
| **Backup & Restauração** completo (`.driveos`) | — | ✅ |

---

## 🏗️ Arquitetura e Performance

O projeto segue uma **arquitetura Gradle rigorosamente acíclica em 6 módulos**, garantindo isolamento de dependências, carregamento *lazy* do MapLibre (zero inicialização no `Application.onCreate()`) e APK final compacto (**~10,5 MB** com R8 + `shrinkResources`):

```mermaid
flowchart TD
    APP[":app (Launcher, Temas OEM/VW/BMW, Licença, Backup)"]
    MUSIC[":feature-music (Player Nativo, Pastas, Media3)"]
    OBD[":feature-obd (ELM327 SPP, Trip Engine, Alertas, DTCs)"]
    GPS[":feature-gps (MapLibre Offline, Rotas OSRM, Radares, Mapa de Velocidade)"]
    UI[":core-ui (Design System, Tokens, Componentes OEM)"]
    TEL[":core-telemetry (Contratos de Telemetria, Perfil do Veículo, Trilhas)"]

    APP --> MUSIC
    APP --> OBD
    APP --> GPS
    APP --> UI
    APP --> TEL

    MUSIC --> UI
    MUSIC --> TEL
    OBD --> UI
    OBD --> TEL
    GPS --> UI
    GPS --> TEL
```

- **Linguagem & UI:** Kotlin 1.9 + Jetpack Compose (BOM `2024.10.01`) + Material 3
- **Persistência:** AndroidX DataStore Preferences + armazenamento local leve de trilhas (`.csv`) e base de radares
- **Mapas & Rotas:** MapLibre Android SDK `11.8.0` + OpenFreeMap + OSRM + Photon/Nominatim + Open-Meteo
- **Qualidade:** `163` testes unitários passando em todos os módulos + zero compiler warnings + `lintVitalRelease` limpo

---

## 🛠️ Como Compilar

**Requisitos:** Android Studio / JDK 17 / Android SDK 35 (`minSdk 26`).

```bash
# Rodar toda a suíte de testes unitários (debug e release)
./gradlew testDebugUnitTest testReleaseUnitTest

# Gerar APK Debug
./gradlew assembleDebug

# Gerar APK Release otimizado (R8 + Resource Shrinking)
./gradlew assembleRelease
```

No Windows PowerShell:
```powershell
.\gradlew.bat testDebugUnitTest assembleDebug testReleaseUnitTest assembleRelease
```

---

## 📬 Contato, Suporte & Versão PRO

- **Suporte / Feedback / Bugs:** `suporteprontobot@gmail.com`
- **Adquirir Licença PRO:** disponível diretamente dentro do app em **Configurações → Informações → Licença** (com QR Code para WhatsApp).

---

<div align="center">
  <sub>Desenvolvido com foco em desempenho real para multimídias automotivas Android.</sub>
</div>
