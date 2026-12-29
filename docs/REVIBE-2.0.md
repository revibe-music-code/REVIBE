# ReVibe Music 2.0 — arquitetura, entrega e pendências

Produto: **ReVibe Music 2.0** · Desenvolvedora: **HYO** · Plataforma: Android
(`app.revibe.music`, minSdk 24, target/compileSdk 36) · Idioma padrão: pt-BR
(primeira abertura oferece pt-BR/en/es) · Licença: **GPL-3.0-only** (ver `LICENSE`,
`NOTICE.md`, `THIRD_PARTY_NOTICES.md`).

Base preservada: fork InterTune/OuterTune em módulos
(`app`, `innertube`, `sabr`, `kugou`, `lrclib`, `lastfm`, `fingerprint`,
`material-color-utilities`, `ffMetadataEx`, `taglib`). Nada foi recriado do zero;
a 2.0 evolui a árvore existente na branch `revibe/2.0`.

## O que a 2.0 entregue contém

| Área | Entrega |
|---|---|
| Versão | `2.0.0` / versionCode `200` (supera os 0.12.x, mesma chave de assinatura → atualiza por cima) |
| Identidade | HYO creditada no About e nos textos legais; vermelho (`#FF2E2E`) como acento padrão (`RevibeAccent.RED.ramp()`, `DefaultThemeColor`), temas escuro/claro do design system existente |
| Primeira abertura | Gate legal → vídeo oficial de introdução (`assets/intro/revibe_intro.mp4`, H.264 720×1280, 7 s, pulável, só na 1ª vez; repetição em Sobre) → welcome → setup com página nova **Idioma e tema** → login (opcional) → perguntas → tour. O arquivo enviado era HEVC laranja; a 2.0 roda a versão **recolorida para vermelho** (hue −28°, H.264) e o original fica preservado em `assets/intro-original/` |
| Termos/Privacidade | `LEGAL_VERSION = 2`; aceite grava **versão + epoch-ms** (`LegalAcceptedVersionKey`, `LegalAcceptedAtKey`) e reaparece quando a versão sobe; textos em `res/raw/` e exibidos no gate antes de qualquer recurso |
| Idioma | `RevibeLocale` (pt-BR/en/es): espelho síncrono para `attachBaseContext` + preferência DataStore (`AppLocaleKey`); aplicado no setup e nas aberturas seguintes |
| Navegação | Barra padrão **Início · Pesquisar · Biblioteca** (`DEFAULT_ENABLED_TABS = "HEM"`, nova aba `Screens.Search` rota `search`). O player continua overlay (`BottomSheetPlayer`) acionado pela mini-barra persistente — não é uma rota |
| Início | Shelves já alimentadas e agora renderizadas: **Novos lançamentos** (`explorePage.newReleaseAlbums`) e **Podcasts** (episódios reais `MUSIC_VIDEO_TYPE_PODCAST_EPISODE` do feed; sem episódio, sem shelf) |
| Player | Slider de volume `STREAM_MUSIC` na tela (antes só teclas físicas/cast). Todo o resto (fila persistente, sleep timer, equalizador, karaokê) já existia e foi preservado |
| Site | `website/` (GitHub Pages via `.github/workflows/pages.yml`): início, downloads (com SHA-256), documentação, jurídico (termos/privacidade completos copiados de `res/raw`) e sobre/HYO |
| Release | APK `core` release **assinado** com `revibe-release.jks` (configuração `ot_release` existente; senhas só em `keystore.properties` local, ignorado), verificado com `apksigner`/`aapt` |

## Decisões técnicas registradas

1. **Vídeo de introdução por asset, não por recurso:** o player procura
   `assets/intro/revibe_intro.mp4` em runtime. Sem o arquivo, a intro termina na hora —
   clones de fonte compilam e a tela de boas-vindas não fica refém do asset.
2. **Idioma sem AppCompat:** `attachBaseContext` + configuração localizada, porque o app
   não usa `AppCompatActivity`. A troca no setup recria a activity sobre a mesma página
   (a página corrente vive em `OobeStatusKey`).
3. **Podcast sem endpoint inventado:** a shelf usa o tipo que a fonte já declara
   (`SongItem.isPodcastEpisode`). Não há catálogo/seguimento de podcasts dedicado nesta
   entrega (ver pendências).
4. **Legal:** distribuição aberta GPL-3.0. Um modelo fechado exigiria substituir os
   componentes GPL de terceiros — fora do escopo e sem base legal para ser feito por
   declaração. Créditos upstream preservados (`NOTICE.md`, tela Atribuição).

## Pendências honestas (fases seguintes da 2.0)

- **Tradução de letras (Bergamot):** nenhuma engine está no projeto hoje. O caminho
  realista em Android é montar o `bergamot-translator` via NDK com modelos Marian
  (build nativo pesado, modelos por par de idiomas) **ou** usar um tradutor on-device
  empacotável (ex.: ML Kit Translate, que depende dos serviços do Google e baixa modelo
  por par). A exibição já suporta linhas traduzidas vindas do provedor
  (`isTranslated`); falta plugar o motor, com cache e download de modelo por par.
  Não foi simulado nenhum botão de tradução.
- **Vídeos musicais:** o app só toca áudio (filtro `isAudio` em `YTPlayerUtils`) e não
  tem `PlayerView`. Exibir o vídeo exige escolher o formato com faixa de vídeo no
  `PlayerResponse`, ligar uma superfície no player e manter a posição ao alternar
  áudio↔vídeo — integração nova sobre o SABR atual (que hoje só serve áudio).
  `SongItem.isVideoSong` já existe como metadado para identificar a disponibilidade.
- **Live:** nenhum endpoint de transmissão ao vivo é consumido hoje; nada é apresentado
  como “AO VIVO”. Só entra quando a fonte expuser status/capa reais.
- **Podcasts dedicado:** catálogo, capas, seguir programa, continuar episódio e
  velocidade por episódio dependem de superfícies da fonte ainda não mapeadas no
  `innertube`; a shelf da Home é o primeiro passo funcional.
- **i18n:** `strings-revibe.xml` ainda é majoritariamente pt/en conforme o arquivo;
  textos legais só existem em EN/pt. Cobertura por locale é dívida anterior mantida.
- **Testes instrumentados:** o app tem suíte JVM ampla (650+ testes) e nenhum
  `androidTest` próprio; validação em aparelho (permissões, SAF local, vídeo, Auto)
  segue manual.
- **Domínio upstream:** share/wiki/report ainda apontam para `intertune.app`
  (ver `NOTICE.md`/auditoria). Antes de um lançamento público amplo, migrar para
  domínio próprio ou desligar essas superfícies, conforme `FORKS.md`.

## Evidência de testes (29/12/2026, máquina Windows)

- Baseline pré-2.0 (commit `fb4f729`, worktree separada):
  `:app:testCoreReleaseUnitTest` → **5.677 testes, 195 falhas, 39 ignorados**.
- 2.0 final: **5.684 testes** (+7 do `Revibe20Test`), suíte completa →
  **134 falhas**; dessas, 1 (`ScreenBackHandlerTest`, o `BackHandler` da intro)
  era desta entrega, foi removida e o teste passou isolado em seguida
  (esperado pós-correção: 133). As demais são pré-existentes, majoritariamente
  testes de varredura de fonte que comparam caminhos com `/` enquanto o Windows
  devolve `\` — a mesma classe de falha domina a baseline.
- Comparação por classe (atributos oficiais das suítes): apenas
  `ScreenBackHandlerTest` piorou da baseline para a 2.0 (0→1, já corrigido);
  48 classes melhoraram ou zeraram em relação à baseline neste ambiente.
- Testes focados da entrega (`Revibe20Test`, `LibraryShortcutTest`,
  `LocalMediaFoldersTest`, `RevibeBrandTest`, `SettingsIndexTest`,
  `ShortSetupNavTest`, `WhatsNewForThisVersionTest`, `ScreenBackHandlerTest`):
  **todos verdes**.
- `:app:assembleCoreRelease` (R8 + shrink + lintVital): **BUILD SUCCESSFUL**;
  APK verificado com `apksigner` (v2, chave oficial) e `aapt` (2.0.0/200).
- Logs locais (não versionados): `ReVibe-Release/Documentacao/build-*.log`.

## Publicação (processo da 2.0)

1. `./gradlew :app:testCoreReleaseUnitTest :app:assembleCoreRelease`
   (release é a variante cujo `applicationId` casa o `google-services.json` local;
   debug compilava em CI, onde o arquivo de serviços não existe).
2. `apksigner verify --print-certs` + `aapt dump badging` no APK.
3. SHA-256 no APK; preencher `website/downloads.html`.
4. Publicar via GitHub Releases (fluxo manual existente
   `build_ot_release.yml` gera **rascunho**; nada publica sozinho).
5. Push na `main` com `website/**` dispara o deploy do site (`pages.yml`).
