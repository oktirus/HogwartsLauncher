# Проєктний бриф — «Гоґвортс · Кінохроніки» (`HogwartsCinemaLauncher`)

- **Проєкт:** Нативний Android TV / Google TV лаунчер у стилі кінофільмів про Гаррі Поттера (*Prisoner of Azkaban* — *Deathly Hallows*).
- **Application ID:** `ua.hogwarts.tv.cinema`
- **Java namespace:** `ua.hogwarts.tv.launcher`
- **GitHub repository & branch:** `oktirus/HogwartsLauncher`, гілка `hogwarts-cinema-v1`.
- **Еталонна архітектура:** нативний `NarutoLauncher` (коміт `05c220a`, v1.1.6) + перевірені інженерні патерни `StudioGhibliLauncher` v1.1.1 (Android Views + hardware-accelerated Custom Canvas, без WebView/Chromium).
- **Мова інтерфейсу:** українська.

## Архітектурні рішення та межі

1. **Екран Home:** нефокусний гравірований кіно-хедер «Гоґвортс · КІНОХРОНІКИ», годинник і системні дії («Політ над замком», «Налаштування»), спокійна ліва 45% зона з кінотитром, цитатою та перемикачем сцен, нижній док із 6 улюбленими застосунками + 7-ма картка «Бібліотека».
2. **8 кіносцен (шпалер):** `hogwarts_lake`, `great_hall`, `diagon_alley`, `hogwarts_express`, `library_candles`, `burrow_garden`, `quidditch_twilight`, `hogsmeade_winter`.
3. **20 вільних кінореквізитів-іконок:** 19 популярних TV-застосунків + архівна скриня «Бібліотека» (5 палітро-групованих chroma-key аркушів `#FF00FF` / `#00FF00`).
4. **6 заклять фокусу:** `golden_snitch` (за замовчуванням), `patronus`, `lumos`, `phoenix_flame`, `time_turner`, `owl_post`.
5. **Мінігра «Політ над замком»:** безшовний 35mm силует замку (`hogwarts-skyline.webp`), 3 герої (`harry`, `hedwig`, `snitch`), 3 кінореквізити-перешкоди (`cauldron`, `tower`, `bludger`), D-pad + touch + Accessibility actions.
6. **Аудіо:** 3 Ogg Vorbis 44.1 kHz OST-лупи + 19 PCM 16-bit WAV 22.05 kHz SFX (`docs/audio-provenance.json`).
7. **Оновлення:** GitHub Releases `oktirus/HogwartsLauncher`, маніфест `update.json` + перевірка SHA-256 і підпису сертифіката.
