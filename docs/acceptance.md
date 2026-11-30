# Критерії прийняття — «Гоґвортс · Кінохроніки» (`HogwartsCinemaLauncher` v1.0.0)

## Обов'язкові критерії v1.0.0

- [x] Окремий нативний Android-проєкт у `HogwartsCinemaLauncher/` (`applicationId = ua.hogwarts.tv.cinema`, namespace `ua.hogwarts.tv.launcher`) без WebView/Chromium і без витоків Naruto/Ghibli/Books.
- [x] Повна кіно-стилістика (`Philosopher` + `Montserrat`, `teal-obsidian` палітра, 35mm композиція, `Lumos Maxima` анаморфотний спалах).
- [x] Автентичні 3 Ogg Vorbis 44.1 kHz OST-лупи + 19 PCM 16-bit WAV 22.05 kHz SFX із `docs/audio-provenance.json`.
- [x] Усі 8 кіношпалер (1920×1080 + WebP мініатюри) візуально перевірені без швів і рамок.
- [x] Усі 20 вільних кінореквізитів-іконок (19 застосунків + Бібліотека) + 1×2 Золотий снич перевірені на 3 фонах (`checkerboard`, `#081018`, `#162433`).
- [x] Повний комплект спрайтів мінігри «Політ над замком» (безшовний `hogwarts-skyline.webp`, Гаррі 5+2, Гедвіґа 5+2, Снич 1+1, 3 перешкоди) інтегрований у `HogwartsRunnerView` і перевірений у діагностиці та тестах.
- [x] Проведений `ponytail-review` і закриті всі знайдені дефекти (`togglePause` resume, stale hero bitmap leak, `DockView`/`ScenesPanel` dispose races, `lumos` metadata).
- [x] Усі unit + Robolectric тести (`CatalogAssetsTest`, `NativeLifecycleTest`, `NativeUiRenderTest`, `RunnerPhysicsTest`, аудіо та оновлення) проходять без помилок (151/151).
- [x] `lintDebug` проходить із 0 помилок (`abortOnError true`).
- [x] `Build.ps1` збирає `releases/HogwartsCinema-1.0.0-debug.apk` та рендери `verification/native-ui/` — усі екрани візуально перевірені.
- [ ] `python tools/audit_public_tree.py --cached` проходить чисто; репозиторій `oktirus/HogwartsLauncher` (`hogwarts-cinema-v1`) запушений, GitHub Actions CI зелений.

> **Чесне обмеження перевірки на ПК:** Robolectric + Skia рендери доводять коректність верстки, D-pad маршрутизації, завантаження асетів, життєвого циклу та відсутність крашів, але **НЕ** замінюють фізичну перевірку hardware GPU, аудіо-мікшера, PSS RAM та реального TV-пульта на пристрої.
