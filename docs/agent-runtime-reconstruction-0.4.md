# OpenKsenax 0.4: реконструкция агентного контура

@author Stephan Kolesnikov
@since 0.4

Проверка: 17 ноября 2026. Статус: код и JVM-контракты проверены;
приёмка моделей, UI и Android-действий на устройстве не выполнена.

## 1. Фактический путь

`KsenaxAgenticChatScreen → KsenaxAgenticChatViewModel → KsenaxAgenticWorkController
→ KsenaxAgenticWorkRuntime → KsenaxModelSession → LiteRtModelSessionEngine
→ native function call / JSON plan → schema + source validation → policy
→ kit.executor → KsenaxToolResult → turn result → presenter → Room/UI`.

`KsenaxAndroidApplication` владеет общими sessions. Controller собирает
workspace и четыре kit-а: фонарик, будильники, календарь, заметки. Запись
пользовательского сообщения в Room не передаёт историю Agentic-чата модели.
Каждый модельный шаг Agentic использует свежую Conversation.

Basic получает историю через repository и отдельный coordinator. Temporaric
хранит сообщения в RAM и не передаёт предыдущие turn-ы. Addon Model Provider
авторизует Binder-caller отдельно и вызывает общую session; его предметная
логика не переносилась в host runtime. STT/voice-контур не переписывался.

## 2. Причины исправлений

| Дефект | Причина | Исправление |
| --- | --- | --- |
| Неограниченное время turn-а | Нет общего и пооперационных сроков | Общий deadline, сроки модели и executor-а |
| Действие после Stop в callback стадии | Нет проверки отмены непосредственно перед executor | `ensureActive` на границе исполнения |
| Потеря частичного результата | Отмена/ошибка заменяет журнал общим сообщением | Частичный результат и явный неизвестный исход |
| Повтор заметки | Preflight сравнивал множества вместо количества/порядка | Точное сравнение последовательности операций |
| Противоречивый JSON | Parser принимал повторные ключи и лишние поля | Общий bounded reader и строгий envelope |
| Toggle зависит от прошлых вызовов приложения | Static boolean не равен состоянию камеры | Свежий TorchCallback и общий mutex |
| Рост истории модели | В prompt попадала вся история Room | Последние целые пары в ограниченном snapshot |
| Скрытый рост KV после trimming | Одинаковый system повторно использовал старую Conversation | Атомарный `replacePersistentContext` |
| Гонка runtime config | Размер проверялся до захвата inference mutex | Повторная проверка на актуальной конфигурации |
| Повтор Send / работа после ухода | Busy выставлялся после persistence, gate не отменялся | Синхронный допуск, cleanup и explicit leave |
| Ошибка выглядела успешной | Общая галочка terminal и безусловное «Успешно» | Нейтральный маркер и фактический текст результата |

Новые регрессии воспроизвели исходные отказы до исправлений: JSON 3,
заметки 2, runtime 4, Basic/payload 5, Agentic lifecycle 4 и исключение gate 1.
Новые тесты с управляемыми зависимостями не являются оценкой точности LLM.

## 3. Целевая архитектура и контракты

Решение зафиксировано в [ADR-0001](ADR-0001-bounded-agent-runtime.md).
Сохраняется небольшой bounded-plan runtime вместо нового framework.
Две текущие модельные роли оставлены ради совместимости, не как доказанный
оптимум памяти или скорости. Замена модели требует адаптера session/protocol,
но не переписывания policy, Android-executors или UI.

`KsenaxAgentExecutionLimits`: UP 16 KiB, до 32 шагов и инструментов,
до 36 модельных запросов, turn 240 с, модель 180 с, tool 30 с,
одно наблюдение до 16 KiB. Значения проверяются при создании; native blocking
вызов может отреагировать на cooperative cancellation только после возврата.

`TurnExecution` хранит calls, подтверждённые результаты, отказы и pending
текущего запроса. Повтор call id не исполняется. Результат другого call id/name
и чрезмерное наблюдение становятся Failure. Отмена после начала операции
передаёт `KsenaxAgentTurnCancellation`; отсутствие результата означает
`EXECUTION_OUTCOME_UNKNOWN`, а не успех или разрешение повторить действие.
`ToolExecution.terminationReason` сохраняет причину остановки.

Policy использует доверенные kit/protocol metadata; HIGH risk требует
подтверждения даже при false в отдельном boolean. Поздний известный запрет
или pending останавливает весь план до первого эффекта и FG-компиляции.
Callback диагностики не может заменить business result; метрики отражают
нормализованный результат. Логи не содержат UP или содержимого заметок.

## 4. Промпты и контекст

G4 получает правила и отфильтрованный каталог в system, исходный UP в user.
Каталог содержит только разрешённые исходным запросом семейства и policy
функции. Parser проверяет известные имена, runtime отдельно отклоняет шаги
вне опубликованного набора. FG продолжает получать native declarations;
ручные control tokens не подаются поверх SDK chat template.

UP длиннее routing allowance 256 UTF-8 байт идёт сразу в planner целиком.
Убрана FG-генерация единственной заранее выбранной функции маршрута.
Текст заметки остаётся в типизированном payload executor-а, не дублируется в FG.

`BoundedJsonObjectReader`: размер, глубина до 32, повторные ключи, включая
Unicode-escaped и вложенные. G4 ограничен 65 536 символами, допустимыми
полями и однозначными aliases. Чинить malformed JSON после модели не стали.

`KsenaxModelContextBudget` разделяет консервативный allowance истории и
ограничения памяти input/output. При 1024 окно истории и текущего UP вместе
с system ограничено 640 UTF-8 байтами; при 4096 это 3456 байт. Это намеренно
консервативный fallback, не точный token count. Текущий UP не обрезается.
История Room сохраняется целиком; orphan/incomplete turn-ы не попадают в snapshot.

Native FG получает отдельный memory ceiling input 20 KiB при context 1024,
а не заведомо непригодный общий предел «1024 байта». ResponseSizeGuard
ограничивает накопленный текст/arguments и отдельные небуферизуемые channels.
Native KV cap остаётся в `EngineConfig.maxNumTokens`.

Kotlin API LiteRT-LM 0.13.1 не имеет публичного preflight tokenizer и отдельного
decode-token limit. Резерв budget policy не является native output limit.
Serialized overhead, реальное число токенов и peak memory на устройстве не
измерены. Production не вызывает diagnostic render на живой Conversation:
его C++ реализация меняет `is_appending_message_`.

## 5. Модели и подтверждённые источники

- FG: `mobile-actions_q8_ekv1024.litertlm`, revision
  `82d0f654a6270c518d16c600edce3136221b3347`, 284 426 240 байт;
  SHA-256 `92109695f911d1872fa8ae07c1e3ff0ed70f2c3d1690d410ec6db8587c2ab409`.
- G4: `gemma-4-E2B-it.litertlm`, revision `361a401`, 2 588 147 712 байт;
  SHA-256 `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c`.
- Это закреплённые manifests download gateways, не новая проверка файлов телефона.
  В production не обнаружена отдельная Gemma 3n. Qwen остаётся диагностическим
  кандидатом, рабочую модель им не заменяли.
- FG application default: context 1024; настройки response session могут менять
  runtime cap. Export/tokenizer/model-advertised maximum из имени файла не выводится.

Официальный API проверен по исходникам версии 0.13.1:
[Config](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.13.1/kotlin/java/com/google/ai/edge/litertlm/Config.kt),
[Conversation](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.13.1/kotlin/java/com/google/ai/edge/litertlm/Conversation.kt),
[C++ conversation](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.13.1/runtime/conversation/conversation.cc).
Torch использует [CameraManager callback](https://developer.android.com/reference/android/hardware/camera2/CameraManager#registerTorchCallback(android.hardware.camera2.CameraManager.TorchCallback,%20android.os.Handler))
с timeout и unregister в finally. Снимок не гарантирует атомарность относительно чужого процесса.

## 6. Изменённые области

- `communication/model`: ModelRequest, ContextBudget, SessionEngine,
  PersistentConversationReusePolicy, ResponseSizeGuard и документация.
- `communication/orchestration/basechat`: BasicChatCoordinator.
- `communication/work`: runtime/limits/journal, cancellation/result,
  G4 prompts/parser, общий JSON reader и переиспользование его Qwen-parser-ом.
- `communication/tools/builtin`: TorchExecutor/FlashlightToolExecutor,
  ObsidianNoteOneShotToolModule. Пользовательский ObsidianWriter не менялся этой задачей.
- `ui`: WorkController, AgenticChatViewModel/Presenter, AgenticChatScreen,
  общий terminal marker, семантика BottomBar. Room schema не менялась этой задачей.
- Unit-регрессии соответствующих областей; новый
  `app/src/androidTest/.../ui/main/bottombar/BottomBarAccessibilityTest.kt`.

До задачи рабочая копия уже содержала storage/download-изменения и переименования
Room-типов. Они сохранены; тестирование всей рабочей копии не означает авторство
этих изменений в рамках реконструкции.

## 7. Проверка и сравнение

Финальный запуск:
`./gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --max-workers=1`.
Unit/APK tasks: PASS, 404 unit cases, 0 failures/errors, 10 skipped; обе APK собраны.
Общий Gradle exit code 1 относится к lint ниже, не к тестам или сборке APK.
SHA-256 APK: `4579D710D8D62DD8139093BB715263A55B97C795AB457E12EA920B2DBC8F9CCB`;
тестовая APK: `684ECF908317D37DB3BCC9B7EB735FE46563B9A2163D36DB95C0CAF6D8BBC2D4`.
Пропуски: filesystem/symlink cases в download/storage, не model quality checks.
Независимый review обнаружил и помог исправить KV reuse и гонку budget/config.

Lint: FAIL, 1 error/93 warnings. Ошибка `local.properties:8 PropertyEscape`
относится к локальному пути Android SDK; файл, baseline и suppressions не менялись.

Структурное сравнение: длинный запрос больше не тратит один FG routing call;
G4 для заметки видит 2 action specs вместо полного каталога 11; история модели
и наблюдения ограничены. Это не измерение token savings или latency.
Новых on-device accuracy/TTFT/prefill/decode/load/peak-memory показателей нет.

ADB не обнаружил устройств. Визуальная проверка, TalkBack, реальный CameraManager
и семантическое качество LLM: NOT RUN. Новый Compose-тест скомпилирован, не исполнен.
Для его запуска после установки APK:
`adb shell am instrument -w -e class com.kolesnikovprod.ksetaorch.ui.main.bottombar.BottomBarAccessibilityTest com.kolesnikovprod.ksetaorch.test/androidx.test.runner.AndroidJUnitRunner`.
Для модельных измерений остаются реальные `live/LiveRoutingInstrumentedTest`,
`LiveGateDiagnosticsTest`, `LivePlannerDiagnosticsTest`; synthetic fixture expectations
не следует засчитывать как вывод реальной модели.

## 8. Оставшаяся граница доверия

Это проверенный bounded-plan механизм, не универсальный observation-driven
агент. Результаты tools доступны caller-у и UI, но не поступают в следующий
planning turn. Анализ текста существующей заметки не получает её содержимое:
read-tool/observation ещё отсутствует. Pending confirmation безопасно не
исполняется; exact resume в UI отсутствует и так обозначен пользователю.

RAM-журнал и consumed flag SavedStateHandle не дают durable exactly-once после
произвольного foreground crash. Автоматическое восстановление незавершённых
эффектов не добавлялось. Отмена не откатывает уже переданный Android-intent.
Calendar Success подтверждает открытие системного редактора, Alarm Success
передачу запросов Часам, не фактическое сохранение/число будильников.

Вывод: JVM-контрактам отказа, ограничения и исполнения добавлена проверенная
защита. Доверять произвольной пользовательской задаче на телефоне пока нельзя:
для этого нужны on-device regression, оценка модели и недостающие наблюдения.
