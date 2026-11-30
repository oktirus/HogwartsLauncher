# 2026-11-29 — Кіноваріант вертикального зрізу `HogwartsCinemaLauncher` («Гоґвортс · Кінохроніки»)

## Мета

Створити другий, повністю ізольований варіант лаунчера у стилі кінофільмів про Гаррі Поттера (Warner Bros., 2001–2011) на базі перевірених кінематографічних референсів для прямого порівняння side-by-side із книжковим варіантом (`HogwartsLauncher`).

## Досліджені кінореференси

- **Stuart Craig:** реальні тактильні матеріали (вивітрений шотландський камінь, темний горіх, коване залізо, патинована латунь).
- **Michael Seresin / Bruno Delbonnel / Eduardo Serra:** дихотомія холодного шотландського туману `teal-slate` (`#081018` / `#111E2B`) проти теплого світла свічок Великої зали (`#E6B655`) та синьо-крижаної магії Кубка вогню / Патронуса (`#6BC5FF`).
- **MinaLima та фільмова типографіка:** готично-кінематографічні гострі засічки (`Philosopher` Regular/Bold/Italic + `Montserrat`, перевірена українська кирилиця).

## Виконані дії

1. Створено окрему теку `E:\файли\Робота\Launchers\HogwartsCinemaLauncher` (`applicationId = ua.hogwarts.tv.cinema`, гілка `hogwarts-cinema-v1`). Книжковий `HogwartsLauncher` і `NarutoLauncher` залишено незмінними.
2. Через Gemini Web (`orca` CLI) згенеровано 3 кінематографічні оригінали:
   - `scene-hogwarts_lake_cinema_raw.jpg` — 35mm anamorphic кадр замку Гоґвортс над Чорним озером (безшовний).
   - `hogwarts_cinema_props_v1.jpg` — 1×4 реалістичні кінореквізити (`UAKino`, `Lampa`, `Kodi`, `Archive`) на `#FF00FF`.
   - `cinema_snitch_v1.jpg` — 1×2 металевий 24K Золотий снич на `#00FF00`.
3. `python tools/build_assets.py` вирізав усі 4 кінореквізити (включно з напівпрозорим склом ліхтаря та прорізами шестерень) і 2 пози Снича; 3-фонові діагностики (`diag_icons_slice_v1.png`, `diag_snitch_v1.png`) пройшли візуальний аудит без ореолів.
4. Переведено всю тему (`HogwartsTheme`), віньєтки, панелі, монограми, `HeroTitleView`, `Lumos Maxima` VFX, іконку/банер і тести на кіностиль `Гоґвортс · Кінохроніки`.

## Верифікація

- `python tools/audit_public_tree.py --self-test`: **PASS**.
- `pwsh -NoProfile -File Build.ps1`: **BUILD SUCCESSFUL** з першого прогону.
  - Unit + Robolectric тести: **147 / 147 PASS** (16 с'ютів, 0 провалів, 0 пропусків).
  - `lintDebug`: **0 помилок** (`abortOnError true`).
  - APK: `releases/HogwartsCinema-1.0.0-debug.apk` (`1 554 663` байт, SHA-256 `0251157006C37CC4ED2088E6D4AD41736E763042C748C1C297789C92575D665C`).
- Візуально оглянуто всі ключові Skia-рендери та side-by-side колажі порівняння з книжковим варіантом.
- **Неперевірене:** фізичний Android TV (GPU, аудіо, пульт, HOME, PSS RAM).
