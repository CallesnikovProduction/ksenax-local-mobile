# Download UI: изолированная миграция

@since 0.4

Компактный `KsenaxCompactDownloadBottomBar` теперь также находится в этом пакете.
Он переиспользует кольцо/робота/шкалу, получает готовое presentation-состояние и
делегирует раскрытие владельцу. См. [основной UI](../../ui/main/MAIN_EXPERIENCE_0.4.md)
для theme-specific материала, приоритетов и ограничений проверки.

## A. Что Изменилось

Предложение установки, активная загрузка и подтверждение отмены перенесены из
пиксельных composables в `download.view`. Роботы, кольцо и лента нарисованы
Compose Path/Canvas; иконки являются векторными Material Outlined из уже
подключённой библиотеки. Растровые референсы не входят в ресурсы приложения.

Manrope 400/500/600/700 подключён через `KsenaxFontFamily.MANROPE` только внутри
`DownloadTypography`. Остальные экраны сохраняют прежние шрифты и оформление.

В портрете окно вертикальное. В landscape используются две колонки и компактные
отступы, кольцо и подписи. Режим определяется доступными размерами и font scale,
а не ориентацией устройства. Командный footer всегда расположен вне прокрутки;
информация при увеличенном шрифте может прокручиваться. Лента занимает отдельную
неинтерактивную область и не перекрывает кнопки.

## B. Структура

```text
download/view/
  KsenaxDownloadOverlay.kt          внешний вход и модальное поведение
  ModelDownloadGreetingOverlay.kt   предложение и сетевые переключатели
  ModelDownloadOverlay.kt           общие данные, portrait/landscape layout
  DownloadCancellationDialog.kt     подтверждение отмены
  DownloadOfferMetadata.kt          чтение размеров закреплённых артефактов
  DownloadLayout.kt                 выбор layout и нормализация прогресса
  DownloadPreviews.kt               10 профилей Preview, только sample data
  components/
    DownloadGlassSurface.kt         поверхность, контур, мягкое освещение
    DownloadControls.kt             заголовок, кнопки, chips, переключатели
    DownloadProgress.kt             кольцо, bar, метрики, этапы
    DownloadScrollLayout.kt         прокрутка информации и закреплённые действия
  graphics/
    DownloadRobots.kt               объёмный greeting и компактное лицо
    DownloadRibbon.kt               статические переплетающиеся Path
    DownloadIcon.kt                 локальные имена векторных иконок
  theme/
    DownloadVisualTokens.kt         локальное отображение активной темы
    DownloadTypography.kt           локальный Manrope
  AGENTS.md
  README.md
```

Активная тема: `LocalKsenaxThemeVisuals`, идентификация по `KsenaxThemeId`.
Cozy Code имеет локальную мягкую палитру; другие темы получают собственные
accent/marker colors. Глобальная тема не меняется.

Источники состояния: прежние `KsenaxMainUiState`, install snapshot и
`KsenaxDownloadPresentation`. Отдельного downloader, ViewModel, polling или
хранилища сетевой политики здесь нет.

## C. Интеграция

Существующие экраны по-прежнему вызывают
`ui.main.overlays.KsenaxDownloadOverlayHost`. Этот тонкий host передаёт данные
новому UI и сохраняет отдельный post-install runtime-validation overlay.
Главный экран, чаты, настройки и навигационные точки вызова не переработаны.

Сохранены callbacks установки, отложенного предложения, metered/roaming,
сворачивания, запроса отмены, подтверждения и продолжения загрузки. Композиция
ничего не устанавливает самостоятельно. Смена layout не создаёт операцию.

Устаревшее подтверждение перед отменой сверяет актуальные target, download ID,
этап и `isDownloading` непосредственно в host. После перехода к verification
affirmative-действие не отменяет новую стадию или другую задачу. Закрытие через
Back/outside не подтверждает отмену. Во время проверки transfer-кнопки отключены.

Новый Dialog локально перехватывает Back как dismiss/minimize/reject; раньше
overlay сам Back не обрабатывал и событие могло попадать в родительский экран.
Это намеренная защита модального сценария, без изменения маршрутов приложения.

Название и описание берутся из существующего target. Размер читается из
имеющихся pinned constants без создания gateway. Метрики используют прежние
formatters. Неопределённый total имеет indeterminate semantics; кольцо не
озвучивается второй раз. NaN/Infinity в presentation progress нормализуются.
Скачанный файл не означает завершённую проверку: этапы остаются раздельными.

Признака «рекомендуется» в текущих метаданных нет, поэтому такой chip не выдуман.
Сетевая настройка помечена стрелками передачи данных: лимитность не тождественна
мобильному транспорту; см. [Android NetworkCapabilities](https://developer.android.com/reference/android/net/NetworkCapabilities#NET_CAPABILITY_NOT_METERED).

## D. Очистка

Удалены download-only `KsenaxDownloadOverlayVisuals.kt`, функции
`OverlayTextButton`/`CancelConfirmationCard` и `drawable/olay_download_brand.png`.
До удаления проверены потребители; интегрированная новая реализация скомпилирована.

В `KsenaxDownloadOverlayChrome.kt` сохранены `PixelOverlayCard`,
`PixelSteppedCornerFrame`, `DownloadGradientText`: ими пользуются permissions,
about и runtime-validation. Их поведение не переписано. Общие темы, иконки,
растровые фоны и пиксельные ресурсы других экранов сохранены.

## E. Проверки

Локальные команды выполнялись с существующим Gradle-кешем, без обновления версий:

```powershell
.\gradlew.bat :app:compileDebugKotlin --offline --console=plain
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin --offline --console=plain
.\gradlew.bat :app:assembleDebugAndroidTest --offline --console=plain
```

Итоговый прогон после всех layout-правок прошёл. JVM suite: 456 тестов,
0 failures/errors, 10 skipped, в том числе 5 новых проверок layout/progress.
Lint: 0 ошибок, 85 предупреждений общего проекта, без замечаний в `download.view`.
После закрепления footer и уплотнения landscape также прошли обе сборки APK,
JVM suite и lint. Точная итоговая команда:

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug --offline --console=plain --max-workers=1 --no-parallel
```

Результат: `BUILD SUCCESSFUL`, 4m 2s. Один предыдущий прогон остановлен после
зависания lint; диагностический thread dump показывал обход PSI в
`BidirectionalTextDetector`. Последовательный повтор без отключения правил
завершился успешно. Исправлены обнаруженные во время реализации ошибки
импортов теста и обращения к DpRect; в итоговых APK их нет.

После первоначального запрета на устройство пользователь отдельно подключил
телефон и разрешил проверку. Debug APK обновлён через `adb install -r -t`,
без uninstall/очистки данных; установлен отдельный тестовый APK. Проверяется
Honor ELI-NX9, Android API 36. Используются только два Download UI test-класса:

```text
am instrument -w -r -e class
  com.kolesnikovprod.ksetaorch.download.view.DownloadOverlayContractTest,
  com.kolesnikovprod.ksetaorch.download.view.DownloadOverlayVisualTest
  com.kolesnikovprod.ksetaorch.test/androidx.test.runner.AndroidJUnitRunner
```

Первый проход: 16/16, включая 6 интерактивных контрактных тестов и 10 render
fixtures. Проверены отказ от отмены, подтверждение, сворачивание, controlled
switch, indeterminate progress, запрет отмены после перехода к проверке.
Фактический greeting в обычном приложении также открыт пользователем и осмотрен.

Визуальная проверка первого прохода выявила частичное обрезание действий в
landscape, несмотря на проходивший тест их доступности после прокрутки.
Исправлен layout, а тест усилен: обе кнопки должны быть видимы сразу, их
unclipped bounds должны совпадать с видимыми bounds. При обычном landscape
также проверяется видимость информационной части без прокрутки. Добавлены
landscape fixtures со шрифтом 150%.

Итоговый повтор на телефоне: **18/18 PASS**, 54,978 s, без skipped. В него входят
6 интерактивных проверок и 12 render fixtures. Подтверждено отсутствие clipping
обеих кнопок по их реальным границам; normal-landscape показывает этапы/настройки
без прокрутки. Новые portrait/landscape снимки действительно просмотрены после
исправления, а не только сохранены. В обычном landscape кольцо занимает левую
треть композиции, справа данные, снизу этапы и центрированные действия.
Системные настройки не изменены; после тестов открыт обычный MainActivity.

Снимки: `app/build/download-ui-review/` локально и
`cache/download-ui-review/` на устройстве. Это фактически отрисованный Compose,
а не подложенные референсы. Sample-процент 42% живёт только в Preview/тестах.
Render fixtures не доказывают реальное скачивание или runtime validation E2E.

## F. Производительность И Размер

Статические Path/Brush роботов и ленты кэшируются. Нет bitmap на кадр, blur,
backdrop screenshot, 3D-движка, новых графических зависимостей и speed polling.
Прогресс интерполируется за 200 ms; один бесконечный цикл существует только при
реально неопределённом прогрессе и уходит вместе с окном. Статические персонаж
и лента не анимируются.

Добавлено 392 200 байт четырёх TTF и 4 481 байт OFL-лицензии; удалён PNG размером
287 байт. Чистая прибавка исходных ресурсов 396 394 байта. Это не измерение
разницы APK: надёжной сопоставимой сборки до миграции в текущем dirty worktree
нет. Уменьшение размера APK не заявляется.

## G. Изменённые Файлы

Все файлы приведённого выше дерева созданы этой миграцией. Дополнительно:

- `ui/main/overlays/KsenaxDownloadOverlay.kt`: тонкий host и проверка stale cancel.
- `ui/main/overlays/KsenaxDownloadOverlayChrome.kt`: удалены только два неиспользуемых download-компонента и их импорты.
- `ui/main/overlays/KsenaxDownloadOverlayVisuals.kt`: удалён.
- `ui/main/download/KsenaxDownloadPresentation.kt`: formatter размера доступен локальному UI; безопасный progress. Предшествующие пользовательские изменения сохранены.
- `ui/theme/design/KsenaxFontFamily.kt`: добавлено opt-in семейство MANROPE.
- `res/font/manrope_regular.ttf`, `manrope_medium.ttf`, `manrope_semibold.ttf`, `manrope_bold.ttf`: локально предоставленные шрифты.
- `res/raw/manrope_ofl.txt`: лицензия шрифта.
- `res/values/download_strings.xml`: только строки нового Download UI.
- `res/drawable/olay_download_brand.png`: удалён.
- `src/test/.../download/view/DownloadLayoutTest.kt`, `DownloadPresentationSafetyTest.kt`: новые JVM проверки.
- `src/androidTest/.../download/view/DownloadOverlayContractTest.kt`, `DownloadOverlayVisualTest.kt`: новые UI/render проверки.

Download backend/use cases/repository, URLs, hashes, storage layout, runtime,
AndroidManifest.xml, Gradle и версии библиотек этой задачей не изменены.
Коммитов, push и ручных Entire checkpoints не выполнялось.

## H. Границы Доказательств

Glass воспроизведён прозрачностью и локальными градиентами: настоящий backdrop
blur не заявляется. Иконки используют существующее векторное семейство, а не
добавленную библиотеку. Визуальное совпадение пиксель-в-пиксель не заявляется.

Системный font scale/размер экрана/настройки поворота устройства не менялись:
масштабы 130–150% задаются локально в тестовой композиции, orientation меняет
только тестовая ComponentActivity. Production MainActivity остаётся portrait
по неизменённому manifest. Landscape проверяется изолированно, не как разблокировка
ориентации всего приложения.

Не выполнялись новая реальная загрузка, отмена пользовательской задачи,
удаление модели, полный install-to-runtime E2E, performance profiling и
TalkBack-аудит. Во время UI-проверки модели не скачиваются.

Карта graphify была устаревшей ещё до начала задачи. `build_map.py --check`
подтвердил STALE, ограниченный query использован только как указатель. Попытка
обычного rebuild остановлена встроенным `Corpus threshold exceeded`; кроме
того, присутствуют ранее изменённые/удалённые semantic documents других контуров.
Защита не обходилась через force или правку скрипта. Общая карта не выдается
за обновлённую; её отдельная полная актуализация остаётся открытой.

Android Studio запускалась с разрешения пользователя, но фактические снимки
получены на телефоне. Успешный Preview rendering в IDE не заявляется. Страницы
Checklist Design не вернули читаемое содержимое, поэтому проверка UX опиралась
на спецификацию, исходники и измеренные UI bounds, без ссылки на непроверенные
пункты стороннего checklist.

## Итог

Миграция реализована, интегрирована и прошла локальные проверки. Установленная
debug-сборка включает окончательный landscape и стрелки передачи данных.
Телефонная проверка UI уже выполнена по отдельному разрешению пользователя;
ожидание первоначально отсутствовавшего телефона больше не требуется.
Полный download-to-runtime E2E и актуализация общей graphify-карты остаются
отдельными задачами, не выдаются за выполненные этой UI-миграцией.
