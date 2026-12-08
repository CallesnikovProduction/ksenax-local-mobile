# OpenKsenax — рабочая карта для агента

@since 0.4 · Снимок рабочей копии, 8 декабря 2026. Это карта исходников,
а не свидетельство успешного исполнения на Android.

Начинай с [обзорного графа](overview.html): 23 ключевых класса и интерфейса.
Каждое его ребро взято из подробного графа, без дорисованных runtime-вызовов.
Для остальных символов есть [полный граф](graph.html), `graphify query` и
[отчёт](GRAPH_REPORT.md). Не читай весь JSON в контекст.

## За 30 секунд

В корневом Gradle build **два модуля**: `:app` → `:addon-contract`.
`scripts/code-metrics` и `scripts/image-standardizer` — отдельные вспомогательные
builds. `addons`, `communication`, `storage`, `download`, `ui` — пакеты внутри
`:app`, а не самостоятельные Gradle-модули. Addon APK находятся за границей
этого репозитория; их внутренние классы здесь не моделируются.

`KsenaxAndroidApplication` собирает зависимости процесса. `OpenKsenaxAddonGraph`
собирает дочерний addon-контур. `KsenaxAgenticWorkController` собирает runtime
host-чата. Это три уровня сборки, а не три конкурирующих глобальных контейнера.

```mermaid
flowchart TD
  App["KsenaxAndroidApplication"] --> Addons["OpenKsenaxAddonGraph"]
  App --> Sessions["KsenaxModelSession / LiteRtKsenaxModelSession"]
  App --> Chats["OKxChatRepository / RoomOKxChatRepository"]
  App --> Work["KsenaxAgenticWorkController"]
  App --> Install["Model install use cases"]
  Addons --> Catalog["catalog: HTTP → decode → validate → cache"]
  Addons --> Discovery["discovery: PackageManager"]
  Catalog --> Registry["registry: единый verdict"]
  Discovery --> Registry
  Coordination["coordination: install / open / manage"] --> Registry
  Provider["modelprovider: Binder authorization"] --> Registry
  Addons --> Coordination
  Addons --> Engine["KsenaxModelGenerationEngine"]
  Provider --> Engine
  Engine --> Sessions
  Work --> Runtime["KsenaxAgenticWorkRuntime"]
  Runtime --> Sessions
  Work --> Tools["OneShot action kits / Android executors"]
  Chats --> DB["OKxChatDatabase → DAO → entities"]
```

Стрелки этой схемы показывают сборку, зависимости и документированный поток
данных. Это обзор, **не call graph**. Точные виды рёбер и source anchors смотри
в `overview.html` и `graph.json`.

## Где искать

Пути ниже относительно `app/src/main/java/com/kolesnikovprod/ksetaorch/`.

| Задача | Контур / точка входа | Что он владеет |
|---|---|---|
| Сборка процесса | `KsenaxAndroidApplication.kt` | Общие model sessions, addon graph, Room, install use cases |
| Запуск экрана | `MainActivity.kt`, `ui/KsenaxAppRoute.kt` | Android Activity → Compose-маршрутизатор `KsenaxAppRoute` |
| Сборка addon-платформы | `addons/OpenKsenaxAddonGraph.kt` | Ktor, catalog, discovery, registry, coordinator, generation adapter |
| Внешний каталог | `addons/catalog/DefaultAddonCatalog.kt` | Получение, декодирование, проверка, кэш, snapshot |
| Установленные APK | `addons/discovery/PackageManagerAddonDiscovery.kt` | Обнаружение; metadata не равна доверию |
| Доверие и совместимость | `addons/registry/DefaultAddonRegistry.kt` | Объединение catalog/discovery/host; готовый authorization state |
| Команды над аддоном | `addons/coordination/DefaultAddonCoordinator.kt` | Установка, удаление, управление и открытие addon UI |
| Передача APK | `addons/download/`, `addons/remote/`, `addons/storage/` | Transport, archive verification, локальные файлы аддонов |
| Входящий Binder | `addons/modelprovider/OpenKsenaxModelProviderService.kt` | Авторизация caller, запросы, отмена и lifecycle сервиса |
| Авторизация caller | `addons/modelprovider/ModelProviderCallerAuthorizer.kt` | Binder UID/packages + verdict registry |
| Модель для аддона | `addons/modelprovider/KsenaxModelGenerationEngine.kt` | Адаптация к общей session через `askStateless` |
| Владение model engine | `communication/model/LiteRtKsenaxModelSession.kt` | Общий model runtime; контракт `OKxModelSession` |
| Agentic host-чат | `ui/controllers/KsenaxAgenticWorkController.kt` | Сборка planner/action sessions, workspace и action kits |
| Маршрутизация действий | `communication/work/runtime/KsenaxAgenticWorkRuntime.kt` | FunctionGemma routing, fast path, G4 planning, action kits |
| Basic / temporaric | `communication/orchestration/basechat/` | Разные режимы общения с model session |
| Состояние экранов чата | `ui/viewmodels/chat/` | UI state, jobs, вход/выход, сохранение через domain repository |
| История | `storage/chat/domain/OKxChatRepository.kt` | Domain-контракт постоянной истории |
| Room | `storage/chat/data/RoomOKxChatRepository.kt` | Транзакции и mapping; база `data/local/OKxChatDatabase.kt` |
| Текстовые workspace | `storage/resolve/text/`, `storage/KsenaxTextFileResolver.kt` | SAF, Documents и private fallback |
| Загрузка моделей | `download/`, `download/domain/usecases/` | Отдельно от загрузки addon APK |
| Голос | `communication/voice/` | Ввод, воспроизведение, интеграция с моделями |
| Публичная IPC ABI | `addon-contract/src/main/java/` и `aidl/` от корня | Типы, Parcelable, management и model AIDL |

## Три маршрута, которые нельзя перепутать

1. **Addon catalog/discovery → registry → management.** Registry централизует
   verdict; coordination потребляет его. Management AIDL возвращает addon-owned
   entry point, host не обязан знать имя Activity. Исходники сборки:
   `OpenKsenaxAddonGraph.kt:62`, registry: `DefaultAddonRegistry.kt:34`.
2. **Addon → Binder Model Provider → registry authorization → общая session.**
   `OpenKsenaxModelProviderService.kt:58`,
   `ModelProviderCallerAuthorizer.kt:25`,
   `KsenaxModelGenerationEngine.kt:34`. В engine вызывается `askStateless`.
   Наличие exported service не означает безусловный доступ к модели.
3. **Host agentic chat → controller → work runtime → action kits.**
   `KsenaxAgenticWorkController.kt:39`, `KsenaxAgenticWorkRuntime.kt:24`.
   Это существующий host pipeline. Не переносить его устройство автоматически
   на самостоятельные addon APK и не считать его оркестратором их сценариев.
   В версии 0.4 `KsenaxAgentExecutionLimits` ограничивает запрос, а `TurnExecution`
   ведёт RAM-журнал текущего turn-а; неизвестный исход не разрешает replay.
   Basic передаёт bounded snapshot через `KsenaxModelContextBudget` и атомарный
   `replacePersistentContext`, отдельно от полной истории Room. Это статический
   bounded-plan контур, не observation-driven перепланирование и не durable
   exactly-once. Проверенные JVM-контракты не заменяют Android-приёмку;
   границы и evidence описаны в `docs/agent-runtime-reconstruction-0.4.md`.

## Запросы без повторного исследования всего проекта

Surreal Fantasy Main Experience: `ui/main/MAIN_EXPERIENCE_0.4.md` описывает
точки входа. Сцена — `SurrealFantasyScene`, бренд — `KsenaxWordmark`, история —
`SurrealChatPanel`, вертикальный выбор режима — `ui/main/mode`, материал — `ui/shared/glass`. Voice view находится в
`communication/voice/view`, компактная загрузка — `download/view`. Монохромные цветовые роли принадлежат
`SurrealFantasyPalette`, внешний свет — `GlassLight`; контракт уточнён в root `DESIGN.md`. Другие темы
сохраняют пиксельные представления; правая addon-панель не перерабатывалась.

Из корня проекта:

```powershell
graphify query "KsenaxModelGenerationEngine KsenaxModelSession" --depth 1 --budget 1500
graphify explain "OKxChatDatabase"
graphify path "ModelProviderCallerAuthorizer" "app/src/main/java/com/kolesnikovprod/ksetaorch/addons/registry/AddonRegistry.kt::AddonRegistry"
graphify path "app/src/main/java/com/kolesnikovprod/ksetaorch/KsenaxAndroidApplication.kt::KsenaxAndroidApplication" "app/src/main/java/com/kolesnikovprod/ksetaorch/communication/model/LiteRtModelSession.kt::LiteRtKsenaxModelSession"
```

При неоднозначном имени используй `путь::символ` или ID из результата.
Начинай с одного-двух точных имён и `--depth 1`: широкий запрос о registry
может захватить сотни узлов и обрезаться по бюджету. Не увеличивай бюджет до
десятков тысяч токенов автоматически — сузь seed или путь.

`path` показывает структурную цепочку, а не гарантированную последовательность
исполнения. `contains`, `owns_file`, `references`, `calls`, `implements`,
`documents_symbol` имеют разный смысл; не интерпретируй их все как вызовы.

## Свежесть и честные ограничения

Проверь снимок командой из AGENTS.md (`build_map.py --check`). Он сравнивает
хеши и состав индексируемых файлов. Изменения документации требуют повторного
semantic extraction; после изменения кода структурная сборка использует AST cache.
Повторный экспорт HTML: `graphify export html`.
Текущий root-корпус содержит 550 файлов. Для его полной структурной пересборки
используй явный бюджет `build_map.py --max-files 600`; обычный лимит остаётся 500.

- Статический AST не является Kotlin compiler resolution. Внешние типы,
  extension functions, генерируемые Room/AIDL реализации и dynamic dispatch
  могут разрешаться частично. Одноимённые символы требуют проверки исходника.
- Два instrumentation-теста имеют предупреждения parser: `LiveGateDiagnosticsTest.kt`
  и `LiveRoutingInstrumentedTest.kt`. Это ограничение покрытия, не диагноз компиляции.
- В `health.json` сохранены dangling endpoints, self loops и кандидаты на
  слияние одинаковых пар. Визуальный DiGraph объединяет часть рёбер;
  `extraction.json` хранит полный извлечённый набор до такого объединения.
- Requirements из AGENTS и исторические SPEC-отчёты не доказывают текущий runtime.
  В частности, старые routing FAIL не переобъявляются текущими результатами.
- Есть расхождение документации: `storage/AGENTS.md` упоминает
  `KsenaxChatDatabase`, тогда как текущий repository принимает `OKxChatDatabase`.
  Карта кода отражает новое имя; чужие незавершённые правки не исправлялись.
- Версия host `0.4`, а Maven-version addon-contract сейчас `0.3.0`.
  Это разные шкалы; не заменять автоматически ABI-версию версией приложения.
- Изображения, модели, секреты, build outputs и отдельный addon repository
  не входят в карту. JSON Room schemas обнаружены, но AST не описывает их таблицы.
- Token benchmark graphify — оценка относительно чтения всего корпуса, а не
  измеренная экономия сессии. Фактическая стоимость host-agent extraction недоступна.
