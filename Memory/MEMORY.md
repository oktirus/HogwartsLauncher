# Пам'ять проєкту — «Гоґвортс · Кінохроніки» (`HogwartsCinemaLauncher`)

- **Проєкт:** Повноцінний нативний Android TV / Google TV лаунчер у стилі кінофільмів про Гаррі Поттера (Warner Bros., 2001–2011: продакшн-дизайн Stuart Craig, операторська естетика Michael Seresin / Bruno Delbonnel / Eduardo Serra, реквізит MinaLima). Обрано Майстром Іллею за результатами порівняння з книжковим варіантом (`HogwartsLauncher`).
- **Ідентичність:** `applicationId = ua.hogwarts.tv.cinema`, Java namespace `ua.hogwarts.tv.launcher`, репозиторій `oktirus/HogwartsLauncher`, гілка `hogwarts-cinema-v1`.

## Поточний стан (2026-11-30 — Повний реліз v1.0.0)

- **Асети (`tools/build_assets.py` → 38 візуальних + 22 аудіо, `docs/asset-manifest.json`):**
  - **8 кіношпалер (`1920×1080` JPEG + `420×236` WebP thumbs):** `hogwarts_lake`, `great_hall`, `diagon_alley`, `hogwarts_express`, `library_candles`, `burrow_garden` (перегенерований без шва), `quidditch_twilight`, `hogsmeade_winter`.
  - **20 вільних кінореквізитів-іконок (`256×256` RGBA):** 5 палітро-групованих chroma-key аркушів (`#FF00FF` / `#00FF00`) із mask-guided 2D BFS сегментацією, аналітичним un-premultiplication та despill; усі перевірені на 3 фонах (`checkerboard`, `#081018`, `#E2ECF5`).
  - **Золотий снич (`384×384` RGBA `shared_scale`):** `effect-golden_snitch-idle.webp`, `effect-golden_snitch-jump.webp`.
  - **Мінігра «Політ над замком»:** безшовний `hogwarts-skyline.webp` (`1280×540`, косинусна зшивка після обрізки бічних полів 8.5%), Гаррі на мітлі (`5 motion` + `2 slide`), Гедвіґа (`5 motion` + `2 slide`), 3 перешкоди (`cauldron`, `tower`, `bludger`).
  - **Автентичне аудіо (`3.08 MB`, `docs/audio-provenance.json`):** 3 Ogg Vorbis 44.1 kHz стерео-лупи (OST John Williams / Alexandre Desplat із Archive.org) + 19 PCM 16-bit WAV 22.05 kHz моно SFX.
- **Код-рев'ю (`ponytail-review`) і виправлення:**
  - `HogwartsRunnerView`: `togglePause()` тепер відновлює пробіг (`resumeGame()`), не скидаючи дистанцію; додано захист від stale hero bitmaps при швидкій зміні героя; `layoutHud()` винесено з щокадрового `onDraw()`; фон гри `#ff071018` (без просвічування Home).
  - `DockView` та `ScenesPanel`: закрито гонки запису `Bitmap` у кеш після `release()`.
  - `CatalogData` / `SpellRenderer` / `CastleBackgroundView` / `HomeRedirectService` / `publish_release.py`: синхронізовано кіно-токени (`Lumos Maxima` `#6BC5FF`, `COLOR_DEFAULT_BG` `#081018`, `ua.hogwarts.tv.cinema.action.REDIRECTED_HOME`, «Барліг у сутінках»).
- **Верифікація (`Build.ps1`):**
  - **151 / 151** unit + Robolectric тестів (17 сюїт, включно з `CatalogAssetsTest`, 0 failures, 0 errors, 0 skipped).
  - `lintDebug`: **0 помилок** (`abortOnError true`).
  - APK: `releases/HogwartsCinema-1.0.0-debug.apk` (`7 259 806` байт, SHA-256 `EB5EEE2B090C66BCE62F0F1E41915DE2AEED51AA99F9041ACE456D23E3FA0BD2`).
  - `tools/audit_public_tree.py --self-test` та `--cached`: PASS.
  - Обмеження: перевірка виконана на ПК (Robolectric + Skia); фізична перевірка GPU, аудіо, PSS RAM та D-pad пульта на Android TV ще не проводилася.
