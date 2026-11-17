# Проверка карты OpenKsenax

@since 0.4 · 2026-11-17

PASS: направленный граф сохранён; все endpoints сохранённого graph.json существуют.
PASS: обзорные 27 классов / 38 рёбер являются подграфом полного графа.
PASS: пути и L-anchors исходного extraction.json проверены на существование и границы строк.
PASS: повторное полное чтение 6 изменённых/новых документов (1684 строки), coverage и schema проверены. Остальные 32 semantic-источника сохранены. Coverage и SHA-256 всех 38 документов совпадают с текущими файлами.
PASS: встроенные скрипты graph.html и overview.html прошли node --check.
PASS: build_map.py без --force/--reuse-ast; graphify export html; проверка свежести CURRENT.
PASS: graphify explain для KsenaxAgentExecutionLimits находит code-символ и документальные связи ADR/AGENTS/отчёта.
PASS: все 18927 проверяемых L-anchors extraction.json существуют и укладываются в длину файла.

Граф: 5058 узлов / 14254 ребра / 275 сообществ. После предупреждения о пороге 5000 HTML экспортирован в агрегированном виде: 275 community nodes / 1082 cross-community edges. Подробные узлы остаются в graph.json и query/explain.

NOT RUN в этом обновлении карты: визуальная browser QA и Android build/device tests. HTML использует CDN vis-network. Проверки приложения в основной задаче документированы отдельно в docs/agent-runtime-reconstruction-0.4.md; статическая карта их не заменяет.

## Ограничения извлечения

- raw_edge_count: 14972
- dangling_endpoint_edges: 2224
- self_loop_edges: 89
- directed_same_endpoint_collapsed_edges: 689
- missing_endpoint_edges: 0
- unverified_node_count: 0

Исходные рёбра сохранены в extraction.json до объединения DiGraph. Неразрешённые ссылки не считаются доказанными связями с реализациями. Parser частично покрывает два Live instrumentation-теста — см. GRAPH_REPORT.md. Имя из документа может дублировать code-символ: для path/explain используй путь::символ.

Semantic refresh: 71 узел / 47 рёбер из 6 документов; сохранены 168 узлов / 122 ребра других источников. Guard первой сборки остановил замену 16 прежних concept IDs. Повторное чтение подтвердило все 16 тем в текущих документах: узлы сохранены с актуальными anchors и обновлённым cache, не через --force и не по старому graph без проверки.

Benchmark graphify — расчёт модели инструмента, не замер экономии сессии. Реальные semantic agent tokens недоступны; нулевые placeholders не трактуются как стоимость.

Существующие изменения приложения сохранены. Commit/push не выполнялись.
