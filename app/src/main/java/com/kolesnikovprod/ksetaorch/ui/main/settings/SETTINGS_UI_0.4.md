# Adaptive Settings UI

@since 0.4

## A. Settings UI

`AppSettingsScreen` остаётся прежней точкой входа. Он получает существующий
`KsenaxSettingsUiState` и callbacks; сетевых, файловых и модельных операций
в графике или layout нет. Manrope переиспользуется без новых font resources.

Один прокручиваемый контейнер учитывает safe drawing insets. При ширине от
700dp, достаточном aspect ratio и эффективной ширине с учётом font scale группы
становятся рядом. Иначе они стоят вертикально. Каждая секция реализована один
раз. Внутри узкой строки управляющая капсула переносится под подпись.

Статус основан на `hasUnsavedChanges`, сохранение доступно только для изменённого
draft. Переключение layout не сохраняет настройки. Сохранены Back/save,
оформление, permission overlay и предупреждение при выходе. Модельное меню
сохраняет два шага: раскрытие, затем «Выбрать» и прежний маршрут выбора модели.
Контекст выбирается по `KsenaxContextWindow`, а не по строковому label.

## B. Архитектура

```text
settings/
  AppSettingsScreen.kt          layout, status, typed section bindings
  AppSettingsControls.kt        section, responsive row, picker bindings
  AppSettingsTopBar.kt          existing Back/save commands
  AppSettingsDialog.kt          scrollable save/discard/stay decision
  AppSettingsPreviews.kt        isolated size/font/theme fixtures
  components/
    SettingsAppearanceCard.kt   procedural sphere, corner-bound lighting
    SettingsAtmosphericBackground.kt  two surfaces, three light zones
  templates/components/
    GlassSurface.kt             shared local material and interaction state
    GlassDropdown.kt            typed anchored popup, selected/disabled options
    GlassActionPill.kt          action capsule and circular icon control
```

Поверхности используют существующий `modelSelectionTokens(theme)`, а не новую
HEX-палитру. Это переиспользование токенов, не зависимость от конкретного
ModelSelectionScreenTemplate. Download rendering и глобальные темы не менялись.
Декоративные model-picker компоненты не рефакторились. Пустые старые wrappers
SettingsThemeSwitcherCard и SettingsActionButton удалены: вызываются реальные
SettingsAppearanceCard и GlassActionPill.

## C. Графика

Стекло имеет тёмную середину, отражения и градиентный край. Кнопки используют
48dp touch target, pressed/focused/disabled states. Popup сохраняет системные
anchor positioning, Back/outside dismissal и прокрутку; selected item получает
галочку, подсветку и semantics. Expanded Boolean сохраняется через rememberSaveable.

Сфера оформления рисуется из освещённого круга и смещённого тёмного диска.
Верхний левый и нижний правый углы карточки освещаются вдоль rounded rectangle,
не диагональной линией через контент. Внешняя вытянутая дымка не ограничена
clip карточки; внутренние отражения и кант согласованы с её геометрией.
Интенсивность изменяется в 12-секундном периодическом draw-only цикле.

Две холмистые поверхности имеют три световые области: левый гребень, центральное
пересечение и правый гребень. Свет привязан к текущим Bézier-поверхностям;
отражения, тень пересечения и эллиптическая дымка создают объём. Цикл 14 секунд
читается только при рисовании, Path/основные кисти переиспользуются. Нет новых
bitmap, blur buffers или графических зависимостей. Снижение allocations не
означает измеренной GPU-производительности. Hills приостанавливают transition
вне RESUMED; при перекрытии picker-маршрутом остаются в composition.

## D. Удаление Startup Animation

Удалён весь `ui/main/launch`: KsenaxLaunchAnimation, AnimationBootModels,
AnimationConstants, KsenaxBootContent, KsenaxBootLineFactory, KsenaxBootLog,
KsenaxBootLogText, KsenaxBootOverlays, KsenaxBootStatus, KsenaxDrawUtils,
glitch/KsenaxGlitchMath. С ними удалены исключительно декоративные таймеры,
coroutine delays, последовательности bootstrap-текста и glitch-слои.

Из KsenaxMainScreen удалены overlay и его saveable visibility flag. Из snapshot
удалён launchAnimationEnabled, из ViewModel — callback, preference keys,
чтение/запись и обращение к исключительно анимационному legacy preferences store.
Старый сохранённый ключ безопасно игнорируется; остальные данные не очищаются.
Отдельного startup navigation route не было. Исключительно анимационных шрифтов,
звуков и библиотек не найдено. Системный Android splash, Application initialization,
ViewModel initialization, проверка моделей и dependency composition сохранены.

## E. Orientation И Lifecycle

Из основного AndroidManifest.xml удалён screenOrientation=portrait и связанное
подавление LockedOrientationActivity. Программных portrait locks и переопределений
в manifest вариантов не найдено. Не добавлялись configChanges или forced landscape.

MainActivity уже не освобождает Application-owned runtime при configuration
change (`!isChangingConfigurations`). Долгоживущие операции остаются у прежних
ViewModel/Application/системного downloader. В KsenaxAppSettingsRoute исправлен
повторный вызов onSettingsOpened при восстановлении локального saved state,
который мог сбросить draft. Навигация и permission visibility остаются saveable.
Несохранённый draft после смерти процесса специально не персистируется.

## F. Zero Legacy

Удалены старые pixel dropdown, section/value-row frame implementation,
PixelSelectorSurface, FilledGradientPixelSurface, PixelDottedLine,
PixelDownArrow, layoutAwareOffsetX и SettingsTopScrollShadow. Старый UI
не хранится ни в backup-файлах, ни в закомментированных копиях.

Удалены PNG: settings_theme_chooser, settings_group_models,
settings_group_models_voice, settings_group_models_text, settings_group_behaviour,
settings_group_behaviour_contextwindow, settings_group_behaviour_animation.
Проверены обращения во всех source sets и XML; getIdentifier не обнаружен.

Сохранены settings_group_behaviour_permissions.png: реальный потребитель
`CenterContentButtons.kt` вне scope; sidepanel_settings: `SidePanel.kt`.
SettingsPixelPrimitives (PixelBackButton/GradientText) нужны ThemeSwitcherScreen.
Permission overlay и ThemeSwitcherScreen не подвергались визуальной миграции.

## G. Проверки

Финальная проверка: BUILD SUCCESSFUL, 4m 8s. Граф задач предварительно
проверен через dry-run: упаковка APK не выполняется.

- Production Kotlin compilation: PASS.
- JVM tests: PASS, 465 tests, 0 failures/errors, 10 skipped. Четыре новых
  AppSettingsLayoutTest прошли (container layouts, font scale, draft comparison).
- lintDebug: PASS, 0 errors, 73 warnings проекта. Новые settings components
  не имеют замечаний; остаются прежние UseKtx у SharedPreferences.edit и
  RedundantLabel у Manifest. Эти несвязанные предупреждения не подавлялись.
- Android test compilation: PASS. Три новых AppSettingsContractTest и
  SettingsRouteRestorationTest скомпилированы, но не запущены. Последний
  проверяет saved-state restoration composition с retained ViewModel, не
  реальный Activity rotation и не process-death recovery.
- Merged debug Manifest: MainActivity без screenOrientation и configChanges.
- git diff --check: PASS; только уведомления Git о нормализации LF/CRLF.
- Семь AppSettings Preview подготовлены; реальный Preview rendering NOT RUN.
- Device/E2E/TalkBack/GPU checks: NOT RUN, согласно запрету текущей задачи.

```powershell
.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin --offline --console=plain --max-workers=1 --no-parallel
```

Промежуточные итерации: исправлена ошибка контекста Density внутри canvas
transform (dp переводятся в px до входа в transform). Первый lint завершился
внутренним исключением IntelliJ AsyncExecutionService во время редактирования
исходников; это не было проигнорировано или подавлено. Проверка повторяется
на окончательном срезе без изменений Kotlin во время анализа. Успешный повтор
зафиксирован выше. В restoration-тесте также исправлен import стабильного
`androidx.compose.ui.test.junit4.StateRestorationTester` под установленный API.

## H. Изменения За Границами Меню

AndroidManifest.xml изменён для разрешённого снятия portrait-lock.
KsenaxMainScreen — только удаление startup-overlay и его gate для начала typing.
KsenaxSettingsUiState, KsenaxMainViewModel — только удаление анимационной настройки
и её сохранения. KsenaxAppSettingsRoute — удаление callback и защита draft при
восстановлении. Новые unit/Compose fixtures находятся в matching test packages.
Глобальные theme/font/Gradle dependencies не менялись. AGENTS и документация
шаблонов обновлены для нового ownership и оставшихся pixel-потребителей.

Созданы: `AppSettingsPreviews.kt`, `components/SettingsAppearanceCard.kt`,
`components/SettingsAtmosphericBackground.kt`, три файла `templates/components/`
из раздела B, `values/app_settings_strings.xml`, `values/settings_controls_strings.xml`,
`settings/AGENTS.md`, эта заметка, `AppSettingsLayoutTest.kt`,
`AppSettingsContractTest.kt`, `SettingsRouteRestorationTest.kt`.

Изменены: четыре существующих `AppSettings*.kt` (Screen/Controls/TopBar/Dialog),
`KsenaxSettingsUiState.kt`, `KsenaxAppSettingsRoute.kt`, `KsenaxMainViewModel.kt`,
`KsenaxMainScreen.kt`, основной Manifest, `templates/AGENTS.md`, `templates/README.md`.
Полный список удалённых Kotlin-файлов и PNG приведён в разделах D и F.

## I. Ограничения

APK не собирался, приложение не устанавливалось и на устройстве не запускалось.
Preview source не является визуальной проверкой. После отдельного разрешения
нужны фактические portrait/landscape screenshots, большой font scale, popup у
края окна, TalkBack, поворот с dirty draft/диалогом/активным download/inference.
Остальные экраны глобально получили возможность поворота, но не объявляются
полностью адаптированными. GPU frame time/энергопотребление не измерялись.
Старая graphify-карта STALE; затронутые связи сверены по актуальным исходникам.

## J. Проверка Пользовательской Сборки На Телефоне

После отдельного разрешения просмотрен установленный пользователем экран на
Honor ELI-NX9 (1200px, density 520, около 369dp). Подтверждён преждевременный
перенос капсул: после внешних и внутренних отступов строке остаётся около
293dp, меньше старого порога 300dp. В текущих исходниках правило заменено на
эффективную ширину с учётом font scale (250dp); inline-control ограничен долей
ширины строки, отступы внутри dropdown уменьшены без уменьшения touch target.
Добавлен regression case для 293dp, обычного и увеличенного шрифта.

Подтверждены заметные отдельные полосы свечения оформления. Четыре обводки
заменены двадцатью низкоинтенсивными слоями с плавным затуханием и отдельным
белым ядром; эллиптическая дымка усилена. Положение углов и анимация сохранены.
Picture-in-picture видео пользователя не закрывалось и не перемещалось.

Эти уточнения пока не проверены визуально в новом установленном APK: новая
сборка/установка не выполнялась. Предыдущий успешный lint относится к срезу
до этого уточнения. Проверка текущих исходников ограничена compile/unit gates.
`:app:compileDebugKotlin :app:testDebugUnitTest --offline --console=plain
--max-workers=1 --no-parallel`: BUILD SUCCESSFUL, 49s; 466 JVM tests,
0 failures/errors, 10 skipped. Новый regression case прошёл.
