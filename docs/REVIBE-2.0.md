# ReVibe Music 2.0

Produto: **ReVibe Music 2.0**
Desenvolvedora: **HYO**
Plataforma: Android (`app.revibe.music`, minSdk 24, target/compileSdk 36)
Idioma: pt-BR (primeira abertura oferece pt-BR/en/es)
Licença: **GPL-3.0-only** (ver `LICENSE`, `NOTICE.md`, `THIRD_PARTY_NOTICES.md`).

Base preservada: fork InterTune/OuterTune em módulos
(`app`, `innertube`, `sabr`, `kugou`, `lrclib`, `lastfm`, `fingerprint`,
`material-color-utilities`, `ffMetadataEx`, `taglib`). Nada foi recriado do zero;
a 2.0 evolui a árvore existente na branch `revibe/2.0`.

## O que a 2.0 entregou

| área | Entrega |
|---|---|
| Versão | `2.0.0` / versionCode `200` (supera os 0.12.x, mesma chave de assinatura — atualiza por cima) |
| Identidade | HYO creditada no About e nos textos legais; vermelho (`#FF2E2E`) como acento padrão (`RevibeAccent.RED.ramp()`, `DefaultThemeColor`); temas escuro/claro do design system existente |
| Primeira abertura | Vídeo oficial de introdução (`assets/intro/revibe_intro.mp4`, H.264, 7 s, pulível) → gate legal (versão 2) → welcome → setup com página nova **Idioma e tema** → login (opcional) → perguntas → tour |
| Vídeo de introdução | O primeiro a acontecer na abertura fria, antes do gate legal e do welcome; uma vez por processo (até ser visto), pulível, não bloqueia se o asset faltar ou falhar; repetição em Sobre |
| Termos/Privacidade | `LEGAL_VERSION = 2`; aceite grava versão + epoch-ms (`LegalAcceptedVersionKey`, `LegalAcceptedAtKey`) e reaparece quando a versão sobe; textos em `res/raw/` e exibidos no gate antes de qualquer recurso |
| Idioma | `RevibeLocale` (pt-BR/en/es): espelho síncrono para `attachBaseContext` + preferência DataStore (`AppLocaleKey`); aplicado no setup e nas aberturas seguintes |
| Navegação | Barra padrão **Início • Pesquisar • Biblioteca** (`DEFAULT_ENABLED_TABS = "HEM"`). O player continua overlay (`BottomSheetPlayer`) acionado pela mini-barra persistente |
| Telas iniciais | Shelves alimentadas e renderizadas: **Novos lançamentos** (`explorePage.newReleaseAlbums`) e **Podcasts** (episódios reais `MUSIC_VIDEO_TYPE_PODCAST_EPISODE` do feed; sem episódio, sem shelf) |
| Player | Slider de volume `STREAM_MUSIC` na tela (antes só chaves físicas/cast). Todo o resto (fila persistente, sleep timer, equalizador, karaoke) já existia e foi preservado |
| Letras | Toggle **Traduzir letras** / **Ver letra original**; linhas traduzidas 1:1 (mesma contagem e timestamps; `words` zerados nos cópias traduzidas); backup da original; cache por faixa/cor de origem/destino/hash; alvo = locale do app |
| Vídeos musicais | Item **Vídeo musical** no menu do player (só para faixas não locais); rota `music_video/{videoId}`; a tela resolve um formato real da fonte e joga com ExoPlayer sobre SurfaceView; estados de carregando e "nenhum formato disponível" |
| Site | `website/` (GitHub Pages via `.github/workflows/pages.yml`): introdução, downloads (com SHA-256), documentação, jurídico (termos/privacidade completos copiados de `res/raw`) e sobre/HYO |
| Release | APK `core` release **assinado** com `revibe-release.jks` (mesma identidade dos builds 0.12.x), verificado com `apksigner`/`aapt` (2.0.0/200) |

## O que a 2.0 removeu

Tudo o que era natal (2.0 é um produto permanente):

- enum `ChristmasMode` / `ChristmasModeKey`, `seasonActive`, `applyChristmasMode`;
- logo/estilo de temporada (`RevibeLogoStyle` mantém apenas os três permanentes);
- strings de Natal, telas/settings de Natal, testes de Natal.

## Fases da 2.0 (stage 1 + stage 2)

### Stage 1 (identidade, legal, idioma, navegação, introdução, site)

- Versão 2.0.0/versionCode 200; acento vermelho `#FF2E2E`; HYO nos textos legais.
- `RevibeLocale` (pt-BR/en/es) com espelho de configuração para `attachBaseContext`.
- Gate legal versão 2 com aceite versionada; nova aba Search na barra HEM.
- Vídeo oficial de introdução em `assets/intro/revibe_intro.mp4` (versão recolorida para vermelho, H.264), skippable, uma vez por processo.
- Home com shelves de novos lançamentos e podcasts; volume slider na tela; website com downloads.

### Stage 2 (remoção do Natal, tradução de letras, vídeos musicais, ajustes de build)

- **Remoção do Natal:** enum `ChristmasMode`, `ChristmasModeKey`, `seasonActive`,
  `applyChristmasMode`, logo de temporada, strings e testes de Natal. `RevibeBrand`
  mantém identidade permanente (os testes de marca passam).
- **Vídeo de introdução posicionado:** o overlay do vídeo passa a ser composto
  antes do gate legal dentro do `DynamicRevibeTheme`; a condição de "primeira
  abertura" virou uma vez por processo (`RevibeIntroSeenKey` continua sendo gravado
  quando ele termina); `IntroVideoScreen` trata `onPlayerError` (o asset quebrado
  termina a introdução em vez de segurar o start). Nenhum `BackHandler` foi
  adicionado em telas sob o player (o `ScreenBackHandlerTest` continua verde).
- **Tradução de letras (on-device, ML Kit):**
  - novo `app/src/main/java/com/dd3boh/outertune/lyrics/LyricsTranslation.kt`
    (engine ML Kit Translate + detecção de idioma via ML Kit Language ID ou
    heurística de script; alvo = locale do app via `RevibeLocale`);
  - cache por (faixa, idioma de origem, idioma de destino, hash do texto) em
    arquivos em `filesDir/lyrics-translations/`;
  - toggle **Traduzir letras** / **Ver letra original** no componente de letras
    (`Lyrics.kt`): as linhas cantadas são trocadas 1:1 (mesma ordem, mesmos
    timestamps; `words` zerados nos novos objetos de linha), as linhas que já
    vinham traduzidas do provedor ficam intactas, e voltar ao original restaura
    exatamente as linhas de backup;
  - o download/modelo e a tradução rodam fora da thread principal e não bloqueiam
    a reprodução; sem modelo ou sem rede, o estado de erro mostra o texto
    original e a flag de falha.
- **Vídeos musicais:**
  - menu do player ganha **Vídeo musical** (só para faixas não locais);
  - rota `music_video/{videoId}` e nova `MusicVideoScreen` (`ui/screens`);
  - `YTPlayerUtils.findVideoStreamUrl(videoId)`: prefere um formato muxed
    (audio+video em um arquivo, de `streamingData.formats`) e, sem ele, o maior
    adaptativo de vídeo com altura ≤ 1080p; cada url passa pelo mesmo deciphering
    (`findUrlOrNull`) e pela mesma checagem HEAD (`streamStatus`);
  - a tela mostra "Carregando vídeo." enquanto o fonte é consultado, o estado
    "Nenhum formato de vídeo disponível para esta faixa na fonte" quando não há
    url, e joga o url com ExoPlayer sobre SurfaceView quando há (muxed traz
    áudio; vídeo-only não tem nada a mutar/sincronizar); botões "Voltar ao
    áudio" (pop) e o toggle de tela cheia; o fim do vídeo também volta.
- **Build (aboutLibraries):** com os novos deps ML Kit o `prepareLibraryDefinitions`
  falhava em modo offline (licenças não resolvidas). O bloco
  `aboutLibraries` em `app/build.gradle.kts` agora busca licenças remotas
  (`fetchRemoteLicense = true`) e permite `ML Kit Terms of Service` e `Other`
  na lista de licenças permitidas.
- **Design system:** tokens de cantos/paddings maiores e o acento vermelho
  (`#FF2E2E`) como base da reformulação (ver pendências).

## Decisões técnicas registradas

1. **Vídeo de introdução por asset, não por recurso:** o player procura
   `assets/intro/revibe_intro.mp4` em runtime. Sem o arquivo, a introdução
   termina na hora — clones de fonte compilam e a tela de boas-vindas não fica
   refém do asset.
2. **Idioma sem AppCompat:** `attachBaseContext` + configuração localizada.
3. **Tradução:** nenhuma engine estava no projeto (Bergamot não tem artefato
   Android mantido). ML Kit Translate (on-device, modelo baixado por par de
   idiomas) foi a escolha; os provedores de letras continuam intactos.
4. **Vídeos musicais:** só formatos reais do fonte (`streamingData.formats`
   muxed ou adaptativo de vídeo); nada é inventado para faixas sem vídeo.
5. **Distribuição aberta GPL-3.0.** Um modelo fechado exigiria substituir os
   componentes GPL de terceiros — fora do escopo e sem base legal para ser
   declarado. Créditos upstream preservados (`NOTICE.md`, tela Atribuição).

## Pendências honestas

- **Reformulação visual completa das telas** (Home, Library, Search, Player,
  Queue, Lyrics, Album/Artista/Playlist, Settings, diálogos): os tokens e as
  dimensões do design system já foram ajustados; a reescrita de cada tela
  ainda não foi concluída.
- **Tradução offline:** o modelo por par precisa ser baixado na primeira vez
  (requer rede na primeira tradução de cada par).
- **Vídeos musicais:** só funcionam para vídeos cujo fonte expõe formato de
  vídeo (muxed ou adaptativo ≤1080p); o vídeo não participa do player de
  áudio (é uma tela própria).
- **Live:** nenhum endpoint de transmissão ao vivo é consumido; nada é
  apresentado como "AO VIVO".
- **Testes instrumentados:** o app tem suíte JVM ampla e nenhum
  `androidTest` próprio; validação em aparelho (permissões, SAF local, vídeo,
  Auto) segue manual.

## Evidência de testes

Máquina Windows. Comparação com a baseline pré-2.0 (commit `fb4f729`, worktree
separada).

- Baseline: `:app:testCoreReleaseUnitTest` — **5.677 testes, 195 falhas, 39 ignorados**.
- 2.0: **5.682 testes, 133 falhas, 39 ignorados**.
- As falhas são pré-existentes: a maior parte compara caminhos com `/` enquanto
  o Windows devolve `\`. Apenas a classe que piorou da baseline
  (`ScreenBackHandlerTest`, o `BackHandler` da intro) foi corrigida e passou
  isolada.
- Testes focados da entrega (`Revibe20Test`, `RevibeBrandTest`,
  `ScreenBackHandlerTest`, `FreshLaunchTest`): todos verdes.
- `:app:assembleCoreRelease` (R8 + shrink + lintVital): **BUILD SUCCESSFUL**.

## Release

APK: `app/build/outputs/apk/core/release/REVIBE-2.0.0-core-release-200.apk`
(também copiado em `ReVibe-Release/APK/`).
- SHA-256: `38D6B0CAAE7B7682CD6C1965B79224251745AA0D1AB4838ACDE72DC4FD6EF056`
- Tamanho: 83.739.558 bytes (83,65 MB)
- Assinatura: mesma keystore `revibe-release.jks` (mesma identidade dos builds
  0.12.x; atualiza por cima).
- `website/downloads.html` atualizado com o SHA-256 e o tamanho.

## Publicação (processo da 2.0)

1. `./gradlew :app:testCoreReleaseUnitTest :app:assembleCoreRelease`
   (a variante release é a que tem o `applicationId` do `google-services.json`
   local; o debug falha na task `google-services`).
2. `apksigner verify --print-certs` + `aapt dump badging` no APK.
3. SHA-256 no APK; já preenchido em `website/downloads.html`.
4. Publicar via GitHub Releases (fluxo manual existente
   `build_ot_release.yml` gera rascunho; nada publica sozinho).
5. Push na `main` com `website/**` dispara o deploy do site (`pages.yml`).
