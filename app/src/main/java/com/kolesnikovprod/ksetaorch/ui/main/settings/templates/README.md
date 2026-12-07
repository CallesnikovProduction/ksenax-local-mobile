# Model Selection UI

@since 0.4

## A. Реализация

`SupportedModelsScreen` и `TranscribingSettingsScreen` подключают один
`ModelSelectionScreenTemplate`. Оба адаптера используют реальные enum-каталоги,
названия и полные описания моделей. Vosk сохраняет experimental label.
Выбор подтверждается внешним состоянием и отображается только для установленной
модели. Ни сетевые операции, ни сохранение настроек не перенесены в UI.

## B. Структура

```text
templates/
  ModelSelectionScreenTemplate.kt
  ModelSelectionItem.kt
  GlassModelCard.kt
  ModelSelectionPreviews.kt
  # Общий материал: ui/shared/glass/GlassVisualTokens.kt
  graphics/ModelSelectionBackground.kt
  AGENTS.md
  README.md
```

Typed item ID не зависит от отображаемого названия. Список получает внешнее
состояние и отдаёт события; отдельного ViewModel или состояния выбора нет.

## C. Графика

Карточки состоят из тёмной поверхности, внутреннего градиентного света,
углового блика и тонкой неоднородной границы. Выбранный элемент получает
дополнительное внешнее свечение без изменения layout-размера. Vector-кнопки
имеют touch target 48dp. Контент использует Manrope, добавленных TTF нет.

Portrait не показывает кружок выбора. Landscape показывает круг и галочку,
но сохраняет одну вертикальную колонку моделей, ширину около 76% и ограничение
780dp. Выбор режима основан на ширине/высоте контейнера. LazyColumn позволяет
любой размер каталога, длинные тексты и font scale; нижняя область зарезервирована
под процедурную ленту. Настоящий backdrop blur не используется.

Лента — одна непрерывная замкнутая поверхность без внутреннего стыка.
Общая фаза с периодом 14 секунд согласованно меняет контрольные точки Bézier,
положение серебристо-белой складки и интенсивность ореола. Синусоидальные
смещения обеспечивают непрерывные положение и скорость на границе цикла.
Поперечный свет, слабое отражение и затемнение нижнего края создают объём;
эллиптический блик ограничен поверхностью, ореол плавно уходит в прозрачность.
Path-контейнеры и неподвижные кисти кэшируются; подвижные градиенты обновляются
в draw-фазе. Фаза не читается в composition/layout, список не обновляется
на каждом кадре. При удалении экрана из AnimatedVisibility анимация прекращается.
Постоянных blur/offscreen bitmap нет. Это не измерение GPU-производительности.

## D. Тема

Активная `KsenaxThemeVisuals` передаётся существующим маршрутом. Surreal Fantasy
получает локальные графитовые поверхности, серебристо-белый свет и приглушённую
лаванду. Другие темы получают свой accent/muted color. Глобальные токены и
`ThemeSwitcherScreen` не изменены. От Download UI шаблон не зависит.

## E. Очистка Архитектуры

Применены scoped принципы `jvm-deslop-please`: проверены callers, источник
каталогов и обработчики ViewModel; общий шаблон выделен только для двух pickers.
Удалены повторные top bars, option composables, ExperimentalPink, пиксельная
рамка выбора и отдельная старая download-кнопка. Новых compatibility wrappers
нет: адаптеры исполняют полезную функцию преобразования разных typed-каталогов.

## F. Интеграция

Сигнатуры обоих экранов сохранены, вызовы в `KsenaxAppSettingsRoute` не меняются.
`onSettingsResponseModelClick`/`onSettingsTranscribingModelClick` по-прежнему
обновляют draft установленной модели или открывают существующий Download offer.
Нажатие вложенной download-кнопки не должно вызывать parent select одновременно.
Backend, установочные контракты и post-install workflow не изменены.

## G. Zero Legacy

Старое содержимое двух screen-файлов полностью заменено, параллельной
реализации нет. `PixelTransparentButtonFrame`, `PixelDownloadButton`, обе старые
top bars и option-компоненты больше не нужны.

После успешной компиляции удалены физические `settings_ic_download.png` (197 Б)
и `settings_ic_chaptered.png` (317 Б). Во всех source sets, ресурсах и строковых
обращениях оставшихся потребителей не найдено. Новых растровых ресурсов нет;
сокращение исходных ресурсов — 514 Б, уменьшение APK не измерялось.

Сохраняются в `SettingsPixelPrimitives.kt` ровно два общих компонента:
- `PixelBackButton`: потребитель `ThemeSwitcherScreen`.
- `GradientText`: потребитель `ThemeSwitcherScreen`. Основное меню настроек
  после следующего refinement использует Manrope и больше не зависит от него.

Их удаление затронуло бы другие экраны, запрещённые scope. Поведение сохранено,
зависимость этих экранов от файла транскрипции устранена. `tb_basic_mode` также
сохраняется: его использует `ChatMode.Basic`. Проверка строковых обращений
`getIdentifier` в production не обнаружила динамических потребителей.

## H. Проверки

Пять JVM regression cases проверяют реальные каталоги/описания, независимую
доступность, отсутствие выдуманного выбора, badge и container-based layout.
Два Compose contract test проверяют отдельные download/select hit targets
и selected semantics. `ModelSelectionRibbonTest` сравнивает пиксели в начале,
четверти и конце цикла и контролирует отсутствие рекомпозиции вызывающего кода
в portrait и уменьшенном wide-container fixture, помещающемся на телефоне.
Проверка fixture не означает смену ориентации MainActivity.

Preview: оба экрана в portrait/landscape, маленький экран со шрифтом 150%,
длинный каталог, увеличенный шрифт и альтернативная тема. Они не требуют
ViewModel, скачивания или runtime. Фактический Preview rendering пока не
подтверждён; визуальное соответствие по одной компиляции не заявляется.

Итог: `:app:assembleDebug` после удаления PNG прошёл;
`:app:testDebugUnitTest` — 461 тест, 0 failures/errors, 10 skipped. Все пять
новых `ModelSelectionProjectionTest` прошли. Новые и изменённые функции,
классы и поля, включая тестовые, помечены корректным KDoc-тегом `@since 0.4`.

Первичная команда проверки (до разрешённой телефонной проверки):

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin --offline --console=plain --max-workers=1 --no-parallel
```

Результат `BUILD SUCCESSFUL`, 5m 22s. Lint: 0 ошибок, 83 предупреждения общего
проекта, без замечаний в изменённых экранах/шаблоне/общих примитивах. Оба новых
Compose contract test скомпилированы, но не запущены. Дополнительных зависимостей,
ослабления lint или изменений конфигурации сборки не было. На этом этапе APK
на телефон не устанавливался.
Первая `:app:compileDebugKotlin --offline --console=plain --max-workers=1 --no-parallel`
успешна (1m 34s), до физического удаления PNG. Git diff --check без ошибок
whitespace; предупреждения LF/CRLF относятся к настройкам Git.

## I. Файлы Вне Шаблона

- `SupportedModelsScreen.kt`, `TranscribingSettingsScreen.kt`: адаптеры.
- `SettingsPixelPrimitives.kt`: перемещение двух используемых общих функций,
  без переработки их потребителей.
- `res/values/model_selection_strings.xml`: разные заголовки и accessible labels.
- `res/drawable/settings_ic_download.png`, `settings_ic_chaptered.png`: удалены
  как заменённые и подтверждённо неиспользуемые ресурсы.
- Matching unit/androidTest packages: regression/contract cases.

## J. Ограничения

Ориентация MainActivity остаётся portrait, Manifest не менялся. Landscape
полного экрана подготовлен для локальных Preview; телефонные pixel tests
проверяют только уменьшенный wide-container графического слоя.
TalkBack-аудит, полная landscape-интеграция и GPU-профилирование не выполнены.
Старая общая graphify-карта STALE; конкретные зависимости проверены по исходникам.
Исторические связи в ней не считаются runtime evidence.
Попытка штатного rebuild остановлена встроенным `Corpus threshold exceeded`.
Защита не обходилась, глобальный граф не выдается за актуализированный.

## K. Уточнение Light Ribbon И Телефонная Проверка

После отдельного разрешения пользователя выполнены обновление APK поверх
установленного приложения (без очистки данных) и целевые проверки на Honor
ELI-NX9 / API 36. Предварительный дефект подтверждён снимками экрана:
резкое начало белого клина и прямоугольная граница затемнения при открытом offer.

Старый клин заменён единой движущейся поверхностью, описанной в разделе C.
В `download/view/KsenaxDownloadOverlay.kt` исправлено только размещение scrim:
он покрывает окно, safe insets и margins ограничивают лишь содержимое.
Та же корректировка применена к подтверждению отмены. Команды установки,
cancel/minimize, runtime, хранилище и навигация не изменены.

Команда `:app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest
--offline --console=plain --max-workers=1 --no-parallel` завершилась успешно:
461 JVM tests, 0 failures/errors, 10 skipped. На телефоне через AndroidJUnitRunner
прошли 10/10 тестов: `ModelSelectionContractTest` (2),
`ModelSelectionRibbonTest` (2), `DownloadOverlayContractTest` (6).
Pixel tests подтверждают изменение изображения за четверть цикла, возврат
к исходному изображению за 14 секунд в заданном допуске и отсутствие повторной
композиции вызывающего кода. Они не измеряют frame time или энергопотребление.

В реальном voice picker проверены новый свет и отсутствие прямоугольной рамки
при открытом предложении установки. Offer закрыт кнопкой «Позже», реальные
скачивания и смена выбранной модели не выполнялись. Снимки находятся локально
в `app/build/model-selection-review/after-launch.png` и `after-scrim.png`.
Отдельный lint после этого графического уточнения не запускался; результат
раздела H относится к предыдущему срезу. Полная проверка всех тем, размеров,
сохранения draft и доступности этими тестами не подменяется.
