<p align="center">
  <img src="src/wasmJsMain/resources/logo.png" alt="POE2Themis" width="180" />
</p>

<h1 align="center">POE2Themis</h1>

Веб-приложение для мониторинга валютного рынка **Path of Exile 2** и поиска арбитражных связок. Работает полностью в браузере (Kotlin/Wasm + Compose Multiplatform) и публикуется на **GitHub Pages**.

**Живой сайт:** https://helandy.github.io/POE2Themis/

---

## Возможности

- **Поиск арбитражных связок (Рынок):**
  - прямой перебор 2- и 3-шаговых циклов и алгоритм Беллмана — Форда для цепочек от 4 шагов;
  - режимы расчёта курса: *Консервативный*, *Средний* (геометрическое среднее), *Агрессивный* (с отсечением 10% экстремума);
  - фильтры по лиге, периоду (**1 час / 24 часа** с P10/P90-сглаживанием), категории, минимальному объёму, максимальной комиссии в золоте, минимальному профиту и исключённым валютам;
  - режим **Покупка / продажа** с нормализованными котировками и инспектор истории по шагам цепочки;
  - ленивая пагинация списка связок по 100 карточек без потери монотонности фильтра объёма (`≥ 500 ⊆ ≥ 100 ⊆ Любой`).
- **Лиг механики:** агрегированная оценка категорий предметов (сущности, делириум, разлом, бездна, руны, ядра душ, идолы, фрагменты и др.) с пересчётом цен в Divine / Chaos и объёмов.
- **Аномалии и спред:** пары с повышенным спредом и отклонениями текущего курса от медианы за последние 48 часов.
- **История:** графики и таблица котировок по выбранной паре за последние 72 часа.
- **Локализация RU/EN:** встроенный каталог предметов (`item_catalog.json`) с русскими и английскими названиями, комиссиями в золоте и локальными иконками.

---

## Как это работает (без CORS и бэкенда)

Браузерные запросы напрямую к `web.poecdn.com` и `poe.ninja` блокируются политикой CORS. Вместо отдельного сервера используется связка **GitHub Actions + GitHub Pages**:

1. Workflow [`.github/workflows/deploy-pages.yml`](.github/workflows/deploy-pages.yml) запускается при пуше в `main` и по расписанию **раз в час** (`7 * * * *`).
2. Скрипт [`scripts/update_market_data.py`](scripts/update_market_data.py) скачивает только недостающие завершённые UTC-часы с GGG Currency Exchange API и каталог `poe.ninja`, сжимает их в компактный JSON (~530 КБ на час для ~4 500 пар) и поддерживает скользящее окно **72 часа** в кэше.
3. Собранный Wasm-бандл, шрифты, иконки и папка `data/` (`manifest.json`, `hours/<ts>.json`, `poe_ninja_catalog.json`) публикуются на GitHub Pages.
4. Клиент сначала загружает последний час, а затем в фоне подтягивает оставшуюся историю (до 72 часов) в память браузера. Настройки пользователя сохраняются в `localStorage`.

---

## Архитектура

```text
src/
├── commonMain/kotlin/com/poe2themis/
│   ├── data/
│   │   ├── local/        # MarketStore (in-memory хранилище часовых срезов)
│   │   ├── mapper/       # Преобразование DTO ↔ domain
│   │   ├── remote/       # DTO, клиенты статических снимков и каталога poe.ninja
│   │   └── settings/     # AppSettings и SettingsRepository (localStorage)
│   ├── domain/
│   │   ├── algorithm/    # BellmanFordArbitrageFinder
│   │   ├── analytics/    # MarketAggregator, MarketAnalyzer, LeagueMechanicsAnalyzer
│   │   ├── catalog/      # ItemNameMatcher
│   │   ├── filter/       # MarketVolumeFilter
│   │   └── model/        # Доменные модели и словари категорий
│   ├── platform/         # expect-функции (время, storage, clipboard, URL ассетов, HTTP)
│   ├── presentation/
│   │   ├── theme/        # Палитра ThemisColors и шрифтовая тема
│   │   ├── util/         # Форматтеры и декодер изображений
│   │   ├── viewmodel/    # ThemisUiState, ThemisScreen, ThemisViewModel
│   │   └── App.kt        # Compose UI всех разделов
│   └── scheduler/        # AppController (синхронизация, кэш расчётов и планировщик)
├── wasmJsMain/
│   ├── kotlin/           # Main.kt и actual-реализации для браузера
│   └── resources/        # index.html, item_catalog.json, icons/
└── commonTest/kotlin/    # Юнит- и интеграционные тесты (запускаются в headless-браузере)
scripts/
├── download_fonts.py     # Загрузка OFL-шрифтов (Noto Sans, JetBrains Mono, Symbols, Runic, Math)
└── update_market_data.py # Почасовой сбор и сжатие данных GGG и poe.ninja
```

---

## Локальный запуск

### Требования
- JDK 25 (см. `gradle/gradle-daemon-jvm.properties`)
- Python 3.10+ (только стандартная библиотека, для шрифтов, данных и локального HTTP-сервера)

### Команды

```bash
# 1. Скачать кириллические и символьные шрифты (если ещё не скачаны)
python3 scripts/download_fonts.py

# 2. Подтянуть свежие данные рынка (например, 24 последних часа)
python3 scripts/update_market_data.py --hours 24

# 3. Запустить тесты в браузере и собрать production Wasm-бандл
./gradlew wasmJsBrowserTest wasmJsBrowserDistribution

# 4. Запустить локальный статический сервер
python3 -m http.server -d build/dist/wasmJs/productionExecutable 8080
```

После этого откройте `http://localhost:8080`.

---

## Деплой на GitHub Pages

1. В репозитории откройте **Settings → Pages → Build and deployment → Source** и выберите **GitHub Actions**.
2. Сделайте пуш в ветку `main` или запустите workflow **Build & Deploy to GitHub Pages** вручную во вкладке **Actions**.
3. При последующих почасовых запусках Wasm-бандл берётся из кэша, докачивается только новый час GGG, и сайт обновляется автоматически.

---

## Ограничения

- Данные GGG обновляются раз в завершённый UTC-час (текущий незавершённый час API не отдаёт).
- Интерфейс рендерится на `<canvas>` через Compose Web (Wasm/Skia): первая загрузка тяжелее обычного HTML/JS-сайта (~11.5 МБ до сжатия), системный `Ctrl+F` по тексту страницы недоступен, требуются актуальные версии браузеров (Chrome, Edge, Firefox, Safari 18.2+).
