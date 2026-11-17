# SPEC-002A — Storage Audit

OpenKsenax 0.4, 2026-10-15. @since 0.4

## /spec

Outcome: сохранить существующие данные, проверить границы model/document storage,
исправить подтверждённые нарушения без перестройки Download.
Constraints: read-only ADB, без UI redesign, commit/push и миграций данных устройства.
По последнему указанию пользователя сборка, компиляция и Gradle-тесты запрещены:
проверки исполнения остаются за пользователем. Статический review не заменяет тесты.

Поток моделей: pinned gateway spec → DownloadManager → UUID `.partial` в
external-files `models/.downloads-<target>` → InstallCandidateFinalizer под target
mutex → size/SHA-256 → atomic file promotion либо проверяемая Vosk extraction →
checked terminal preferences → coordinator reconciliation → runtime из того же use case.
WorkManager делает повторную финализацию независимо от UI; второй registry моделей нет.
`KsenaxInstallTarget.id` — идентичность цели; URL/revision, имя, размер и digest —
закреплённая спецификация gateway. Vosk legacy tree проверяется структурно, без
заявления о криптографической проверке уже распакованных файлов.

## /plan — Findings Before Edits

| Место | Доказательство | Severity | Решение |
| --- | --- | --- | --- |
| DocumentsFolderTextFileManager replace | catch после ошибки удаления backup удаляет уже promoted URI | BLOCKER | Разделить commit и best-effort cleanup; тестировать отказ cleanup |
| SAF/MediaStore marker cleanup | удаляет все совпавшие имена, даже с другим текстом | BLOCKER | Сравнивать содержимое, сохранять конфликты, зарезервировать marker-имена |
| ObsidianWriterToolExecutor | read и write раздельны; два append теряют один блок | ISSUE | Общая storage transaction по workspace, охватывающая read–modify–write |
| FallbackPrivateTextArtifactStorage | directoryName напрямую входит в File(filesDir, name) | ISSUE | Одиночное имя, containment, запрет symlink |
| Vosk install use case | invalid old root с saved-voices переносится в backup и затем удаляется | BLOCKER | Отказ автоматической замены занятого invalid root; сохранить recovery backup |
| deleteLocalArtifacts | публичное удаление не проверяет runtime/transfer quiescence; production callers отсутствуют | ISSUE | Fail-closed до подтверждённого владельцем runtime разрешения |
| Activity/crash cache cleanup | процессный runtime жив после Activity; очистка не синхронизирована с engine | ISSUE | Не очищать cache живого процесса по уничтожению Activity/исключению |
| staging + pinned hash + atomic model promotion | ownership checks и task-local cleanup уже реализованы | KEEP | Сохранить API/DownloadManager/Worker |
| addon catalog/cache и user documents | отдельные internal-files / SAF roots | KEEP | Не смешивать с model cleanup |

Срезы: model protection; document transaction/replace; marker/path safety; review
прямой lifecycle-интеграции. Проверка: новые regression fixtures, статический diff,
повторная read-only инвентаризация; сборка и тесты только пользователем.

## Storage Inventory

`EF` ниже означает `Context.getExternalFilesDir(null)`, `IF` — `Context.filesDir`.
Пути через Context — контракт; абсолютные пути ниже подтверждены только для
подключённой debug-установки, их нельзя переносить в production-константы.

| Категория | Путь из кода | Владелец / persistence | Наблюдение на устройстве |
| --- | --- | --- | --- |
| Gemma | EF/models/gemma-4-e2b/openksenax_gemma_4_e2b_it.litertlm | gateway spec, persistent app data | файла нет; saved-voices и runtime-cache directories есть |
| FunctionGemma | EF/models/functiongemma-270m/openksenax_functiongemma_270m_mobile_actions_q8_ekv1024.litertlm | gateway spec, persistent app data | файла нет; runtime-cache 272685920 bytes есть |
| Vosk | EF/models/vosk | gateway + install use case, persistent app data | 11 обязательных непустых файлов на месте; SHA распакованного дерева не проверяли |
| Transfer staging | EF/models/.downloads-target/artifact.UUID.partial | DownloadManager, recoverable temporary | .downloads-functiongemma-270m есть, файлов в baseline scan нет |
| Vosk extraction / backup | EF/models/.vosk-installing-id, .vosk-backup | install use case, temporary / recovery | в baseline не обнаружены |
| Runtime cache | EF/models/target/runtime-cache | LiteRT runtime, disposable | отдельно от .litertlm; FunctionGemma cache остался без модели |
| Saved voices | EF/models/target/saved-voices | запись голоса, persistent user state | метаданные 2 Gemma и 9 Vosk файлов; содержимое не читали |
| Install metadata | shared_prefs/ksenax_download_preferences.xml | DownloadIdPreferencesStore, persistent | FunctionGemma failed/MISSING_TASK; активных id и installed-флагов нет |
| Model selection | shared_prefs/ksenax_model_preferences.xml | settings, persistent | файл есть; значения не читали |
| App preferences | shared_prefs/ksenax_app_settings.xml, ksenax_preferences.xml | settings, persistent | файлы есть; значения не читали |
| Process cache marker | shared_prefs/ksenax_runtime_cache_cleanup.xml | cleanup manager, persistent marker | файл есть; значения не читали |
| Addon catalog | IF/addon-catalog/stable-*.json | FileAddonCatalogCache, offline-recoverable cache | 1587 bytes; directory имеет read-only mode, происхождение не установлено |
| Addon assets | IF/addons | addon local store, persistent app data | APK/metadata/banner есть; не читали их содержимое |
| Application cache | Context.cacheDir | disposable | диагностические XNNPACK cache-файлы; не удаляли |
| Chat + workspace identity | databases/ksenax_chats.db, WAL/SHM | Room, persistent user data | метаданные файлов доступны; SQL/историю не читали |
| Private text | IF/tool-artifacts | Fallback resolver, persistent | этот root в baseline IF listing отсутствует |
| User documents | Documents/ksenax-workspace или SAF tree | пользователь, user-controlled | в содержимое папок не заходили; реальные grants не проверяли |

Модельные файлы не лежат в cacheDir. Runtime получает путь из тех же install
use cases, что обслуживают download; отдельного JSON/Room registry моделей нет.
Catalog аддонов не является model registry и не определяет доверие по наличию APK.

## ADB Inventory

- Device: Honor ELI_NX9 / ELI-NX9, serial AJ4UVB4611033107, Android API 36.
- Build/package: com.kolesnikovprod.ksetaorch, versionName 0.4, versionCode 4,
  DEBUGGABLE/TEST_ONLY, minSdk 28, targetSdk 36.
- Internal root: /data/user/0/com.kolesnikovprod.ksetaorch; штатный run-as разрешён.
- External root наблюдали через /sdcard/Android/data/com.kolesnikovprod.ksetaorch/files.
  run-as на /storage/emulated/0/... вернул Permission denied; стандартный shell
  имел доступ через /sdcard. Root/изменение permissions не применяли.
- Основные .litertlm отсутствуют; оставшиеся cache/voice файлы классифицированы,
  принадлежность не использовалась как разрешение на удаление.
- Vosk: final.mdl 15862383, HCLr.fst 32993810, Gr.fst 32288259 bytes;
  conf/ivector обязательные файлы непустые. Это структурное наблюдение.
- Download preferences: только failed/MISSING_TASK для FunctionGemma, без
  активного id. Противоречия «installed=true при отсутствующем файле» не обнаружено.
- Во время финальной сверки устройство отключилось: adb сообщил device not found.
  Поэтому неизменность размеров/timestamps после baseline не подтверждена.
- Device data changed by audit: NO. APK не устанавливали, приложение не запускали,
  модели не хешировали/скачивали, пользовательские документы не открывали.

Команды baseline: adb devices -l; getprop ro.build.version.sdk; dumpsys package
с фильтром версии/flags; run-as pwd; ls -ld/ls -la служебных roots;
find models -maxdepth 4 -type f -exec stat -c %n,%s,%Y {} +;
run-as cat **только** ksenax_download_preferences.xml. Другие preference values,
conversation contents, документы и credentials не экспортировали. Первую
попытку stat с shell separator в формате исправили на comma-format; данные
при ошибке команды не менялись.

## /build — Изменения

### Document Commit

Проблема: общий catch трактовал отказ удаления backup как отказ promotion и
удалял новый target. Теперь `DocumentReplacement` хранит актуальные URI после
rename и завершает commit после проверки фактического имени. Cleanup backup
идёт отдельно и не удаляет committed target. При отказе проверки имени cleanup
освобождает текущий URI до rollback. Если provider не позволяет восстановить
исходное имя, backup остаётся для ручного восстановления.

Файлы: storage/resolve/text/DocumentReplacement.kt,
DocumentsFolderTextFileManager.kt, UserSelectedTextWorkspaceStorage.kt.
Новые документы также проверяют имя и убирают только собственный незавершённый
документ при ошибке. Provider atomicity и process-death recovery остаются
ограничениями: backup/temp нельзя удалять сканером по префиксу.

### Text Transactions

`KsenaxTextFileResolver.updateText` охватывает read–modify–replace одним gate.
ObsidianWriterToolExecutor передаёт сборку markdown через transform; все три
backend-а используют unlocked read/write внутри gate. Обычные read/write
участвуют в той же блокировке. Ошибка чтения останавливает update, ожидающий
writer можно отменить, CancellationException не становится обычным Failure.
Suspend IO выполняется на Dispatchers.IO; синхронный initializeWorkspaceZone
по-прежнему требует IO-контекста вызывающего.

ADR-002A: используем один process-wide Mutex для текстовых операций. Разные
SAF/MediaStore идентификаторы могут указывать в одну физическую папку; displayPath
не годится как identity. Выбор сериализует и независимые папки, зато не требует
непроверяемого URI→File mapping. Это ограничение пропускной способности text IO,
а не model download. Внешние редакторы/другие процессы не входят в транзакцию.

### Marker / Paths

Cleanup сравнивает полный текст marker-дубликата до/после добавления директории.
Файлы с отличающимся текстом сохраняются, даже если имя похоже на marker.
Marker-имена зарезервированы для обычного read/write. Канонический marker один;
конфликтные legacy-документы остаются как пользовательские данные. Обновление
marker тоже staged; File marker требует atomic move.

`TextStoragePaths` отклоняет traversal/NUL/separators и symlink-потомков,
проверяет containment. Fallback применяет его к directoryName, marker, target
и temporary path, Legacy Documents — к directory root и target. Доверенный
Context root допускает системный alias выше него. Защиту от внешней подмены
после проверки (TOCTOU) этот File API не обещает.

### Model / Runtime Safety

`VoskDirectoryInstaller` публикует fresh verified tree только при отсутствии
root и backup. При непригодном существующем root storage отказывает вместо
удаления saved-voices и неизвестных файлов. Исправную старую модель использует
повторно. Восстановление структурно пригодного backup при отсутствующем root
сохранено. Автоматический repair повреждённого root требует отдельного решения
с владельцем данных; сейчас это явный fail-closed результат.

Обе production-реализации deleteLocalArtifacts возвращают false без IO.
Production callers не найдены. Отсутствие download id не доказывает отсутствие
активного runtime; безопасное удаление требует будущего quiescence-контракта.
Transfer cancellation/failure удаляет только принадлежащий задаче staging;
DownloadManager/Worker, pinned metadata и пути runtime сохранены.

KsenaxRuntimeCacheCleanupManager больше не удаляет cache по Activity/crash
callback. Совместимый метод finishProcessSessionAndClearCache стал no-op;
dirty-marker обрабатывается при старте следующего процесса до создания engine.
Startup cleanup не следует по вложенным symlink и обрабатывает недоступный
external root как отказ cleanup. MainActivity, UI, inference и STT не менялись.

## Reconciliation / Deletion Policy

| Ситуация | Поведение |
| --- | --- |
| completed transfer | pinned size/hash, подготовка, проверка, guarded promotion; не один in-memory flag |
| partial transfer | staging; не runtime path и не installed |
| persisted installed, файл отсутствует | observer проверяет filesystem и не подтверждает stale installed |
| файл есть, metadata отсутствует | local candidate recovery и проверка; отсутствие записи не разрешает удаление |
| final опубликован, terminal commit не прошёл | ownership сохранено/ошибка видима; повторная проверка installed path при reconciliation |
| legacy completed system row указывает на runtime | clearing id не вызывает remove, который удалил бы модель |
| отсутствующий/failed row | failed outcome; cleanup ограничен task staging |
| provider cursor недоступен | bounded retry с сохранением id/байтов, не «файл потерян» |
| orphan staging/backup/diagnostic cache | classify only; audit ничего не удаляет |
| Vosk root/backup содержит неизвестное | отказ destructive repair; данные остаются |
| model currently in use / неизвестен usage | deleteLocalArtifacts запрещён |
| user documents | остаются вне model/cache cleanup |

## /test

| Gate | Статус / доказательство |
| --- | --- |
| Static diff integrity | PASS: git diff --check, exit 0; Git сообщает только LF/CRLF warnings |
| Independent source review | Выполнен; замечание об URI после rename исправлено, reviewer перепроверил исправление |
| New unit fixtures | 28 новых тестов; в пяти затронутых suite-файлах 30 @Test, включая 2 прежних |
| Focused tests | NOT RUN: пользователь запретил компиляцию/Gradle-тесты |
| Full tests / build / lint | NOT RUN по тому же указанию; результат не выводится из static review |
| Download integration fixtures | существующие ArtifactFileInstaller/FileIntegrityVerifier/InstallLifecycle tests сохранены; не перезапускали |
| New device runtime | NOT RUN: APK не заменяли; новые пути не исполнялись на устройстве |
| ADB baseline | PASS только metadata inventory доступных roots |
| ADB before/after | BLOCKED: устройство отключилось к повторному снимку |

Новые fixtures: TextStoragePathsTest (12), DocumentReplacementTest (5),
TextFileTransactionsTest (3), VoskDirectoryInstallerTest (6), два новых теста
в KsenaxTextFileResolverTest. Проверяют pathname/symlink policy, stream/disk-full
и permission failures через контролируемый provider, rollback/cleanup, URI change,
отмену, конкурентный append, сохранность Vosk root/backup. Это код тестов,
а не результаты исполнения. Тесты не используют реальные пользовательские файлы.

Для самостоятельной проверки после разрешения пользователя:

```powershell
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:testDebugUnitTest --tests "*storage.*" --tests "*download.*"
.\gradlew.bat :app:lintDebug
```

## /review

| Axis | Verdict | Evidence / limit |
| --- | --- | --- |
| Correctness | ISSUE | подтверждённые причины исправлены по source review; compile/test gate не выполнен |
| Architecture | PASS | существующие owners/identity/Worker сохранены; transaction и replacement имеют конкретные обязанности |
| Robustness | ISSUE | fail-closed repair/delete и rollback fixtures есть; process kill/provider/OEM matrix не исполнена |
| Maintainability | PASS | общий replacement вместо двух расходящихся алгоритмов; без зависимостей/второго registry |
| Scope compliance | PASS | storage и прямая интеграция notes/cache lifecycle; UI redesign/Chat/STT/schema/commit/push отсутствуют |

Оставшиеся ограничения: legacy Android 9 public Documents не обеспечен
WRITE_EXTERNAL_STORAGE в текущем Manifest. Broad permissions не добавляли;
там следует выбирать SAF или private storage. Синхронные Download start/cancel
и startup cleanup ещё могут делать короткие provider/filesystem/commit операции
на Main; переход на suspend command API требует согласованной caller migration.
Повторное хеширование при reconciliation допустимо для явной integrity-проверки,
но два прохода prepare/validate single-file установки остаются кандидатом на
отдельную оптимизацию с сохранением доказательства актуальности файла.

## /ship

SPEC-002A BLOCKED — STORAGE ISSUES REMAIN

Правки подготовлены для пользовательской сборки. Этот verdict не означает
обнаруженное падение сборки: её не запускали. До подтверждения compile/tests
и Android provider/recovery-сценариев нельзя объявлять SPEC пройденным.
Android 9 permission-policy и main-thread command migration перечислены выше.
Commit/push и изменение данных устройства не выполнялись.
