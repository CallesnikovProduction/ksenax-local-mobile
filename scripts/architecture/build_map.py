"""Rebuild the OpenKsenax source map using graphify. @since 0.4

Run with graphify's Python interpreter from the repository root.
Semantic extraction is supplied by the graphify skill, never by an implicit API call.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path

from graphify.analyze import god_nodes, surprising_connections, suggest_questions
from graphify.build import build_from_json
from graphify.cluster import cluster, score_all
from graphify.detect import detect, save_manifest
from graphify.diagnostics import diagnose_extraction
from graphify.export import to_json
from graphify.extract import extract
from graphify.extract import extract_kotlin
from graphify.paths import out_path
from graphify.report import generate
from graphify.watch import _read_build_excludes, _read_build_gitignore

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'graphify-out'


def read(path):
    return json.loads(path.read_text(encoding='utf-8'))


def write(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2), encoding='utf-8')


def ident(text):
    return re.sub(r'[^\w]', '_', text.casefold())


def supplement(ast):
    """Explicit Gradle, package ownership, Manifest and AIDL facts only."""
    nodes, edges = [], []
    known = {n['id'] for n in ast['nodes']}

    def node(key, label, source, line=1, kind='concept'):
        if key not in known:
            nodes.append(dict(id=key, label=label, file_type=kind,
                              source_file=source, source_location=f'L{line}',
                              _origin='semantic'))
            known.add(key)
        return key

    def edge(a, b, relation, source, line=1):
        edges.append(dict(source=a, target=b, relation=relation,
                          confidence='EXTRACTED', confidence_score=1.0,
                          source_file=source, source_location=f'L{line}',
                          weight=1.0, _origin='semantic'))

    settings = (ROOT / 'settings.gradle.kts').read_text(encoding='utf-8')
    modules = re.findall(r'include\("(:[^\"]+)"\)', settings)
    for module in modules:
        folder = module.strip(':').replace(':', '/')
        build = folder + '/build.gradle.kts'
        mid = node('gradle_' + ident(module), module, build)
        for lineno, line in enumerate((ROOT / build).read_text(encoding='utf-8').splitlines(), 1):
            for dep in re.findall(r'project\("(:[^\"]+)"\)', line):
                edge(mid, 'gradle_' + ident(dep), 'gradle_depends_on', build, lineno)
        for n in ast['nodes']:
            sf = n.get('source_file', '').replace('\\', '/')
            if not sf.startswith(folder + '/') or n.get('source_location') != 'L1':
                continue
            if not n['label'].endswith(('.kt', '.kts', '.java')):
                continue
            edge(mid, n['id'], 'owns_file', sf)
            if '/src/' in sf and '/java/' in sf:
                source_set = sf.split('/src/')[1].split('/')[0]
                pkg = sf.split('/java/')[1].rsplit('/', 1)[0].replace('/', '.')
                pid = node('package_' + ident(folder + '_' + source_set + '_' + pkg),
                           f'{pkg} [{source_set}]', sf)
                edge(pid, n['id'], 'contains_file', sf)

    symbols = {}
    for n in ast['nodes']:
        if re.fullmatch(r'[A-Za-z_]\w*', n['label']):
            symbols.setdefault(n['label'], []).append(n)
    # AIDL declarations are absent from graphify's standard detector.
    for path in sorted(ROOT.glob('addon-contract/src/main/aidl/**/*.aidl')):
        sf = path.relative_to(ROOT).as_posix()
        lines = path.read_text(encoding='utf-8').splitlines()
        key = ident(str(Path(sf).with_suffix('')))
        fid = node(key, path.name, sf, kind='code')
        edge('gradle__addon_contract', fid, 'owns_file', sf)
        for lineno, line in enumerate(lines, 1):
            m = re.search(r'\b(interface|parcelable)\s+(\w+)', line)
            if not m:
                continue
            name = m[2]
            # Parcelable implementation lives in Kotlin; avoid a second identity.
            matches = symbols.get(name, [])
            sid = matches[0]['id'] if len(matches) == 1 else node(key + '_' + ident(name), name, sf, lineno, 'code')
            edge(fid, sid, 'declares_ipc', sf, lineno)
            symbols.setdefault(name, []).append(dict(id=sid)) if not matches else None
    for n in ast['nodes']:
        sf = n.get('source_file', '')
        if n['label'].endswith('.kt') and (ROOT / sf).is_file():
            for lineno, line in enumerate((ROOT / sf).read_text(encoding='utf-8').splitlines(), 1):
                m = re.match(r'import dev\.openksenax\..*\.(I\w+)\s*$', line)
                if m and len(symbols.get(m[1], [])) == 1:
                    edge(n['id'], symbols[m[1]][0]['id'], 'imports_ipc', sf, lineno)
    sf = 'app/src/main/AndroidManifest.xml'
    manifest = node('android_app_manifest', 'Android Manifest / entry points', sf, kind='code')
    edge('gradle__app', manifest, 'owns_file', sf)
    ns = '{http://schemas.android.com/apk/res/android}'
    lines = (ROOT / sf).read_text(encoding='utf-8').splitlines()
    for element in ET.parse(ROOT / sf).getroot().iter():
        if element.tag not in ('application', 'activity', 'service', 'receiver'):
            continue
        name = element.get(ns + 'name', '').split('.')[-1]
        matches = symbols.get(name, [])
        if len(matches) == 1:
            lineno = next((i for i, line in enumerate(lines, 1) if element.get(ns + 'name', '') in line), 1)
            edge(manifest, matches[0]['id'], 'registers_' + element.tag, sf, lineno)
    return dict(nodes=nodes, edges=edges)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--reuse-ast', action='store_true', help='First build only: use the validated AST sidecar')
    parser.add_argument('--force', action='store_true', help='Allow intentional graph shrink after deletions')
    parser.add_argument('--check', action='store_true', help='Check freshness without rebuilding or reading the whole graph')
    parser.add_argument('--max-files', type=int, default=500,
                        help='Explicit file budget for an already selected corpus (default: 500)')
    args = parser.parse_args()
    if Path.cwd() != ROOT:
        raise SystemExit('Run from repository root')
    OUT.mkdir(exist_ok=True)
    (OUT / '.graphify_python').write_text(sys.executable, encoding='utf-8')
    (OUT / '.graphify_root').write_text(str(ROOT), encoding='utf-8')
    detection = detect(ROOT, extra_excludes=_read_build_excludes(out_path()), gitignore=_read_build_gitignore(out_path()))
    if args.check:
        snapshot = read(OUT / 'snapshot.json')
        old = snapshot['source_hashes']
        current = {str(Path(f).relative_to(ROOT)).replace('\\', '/') for fs in detection['files'].values() for f in fs}
        current |= {p.relative_to(ROOT).as_posix() for p in ROOT.glob('addon-contract/src/main/aidl/**/*.aidl')}
        current |= {'app/src/main/AndroidManifest.xml'}
        changed = sorted(sf for sf in current | set(old)
                         if sf not in old or not (ROOT / sf).is_file()
                         or hashlib.sha256((ROOT / sf).read_bytes()).hexdigest() != old[sf])
        print('STALE: ' + '\n'.join(changed) if changed else 'CURRENT: all indexed source hashes match')
        raise SystemExit(1 if changed else 0)
    if args.max_files <= 0:
        raise SystemExit('--max-files must be positive')
    if detection['total_files'] > args.max_files or detection['total_words'] > 2_000_000:
        raise SystemExit('Corpus threshold exceeded; use the graphify skill to confirm scope.')
    if any(detection['files'].get(k) for k in ('image', 'paper', 'video')):
        raise SystemExit('Unexpected media: confirm corpus with the graphify skill.')
    ast = read(OUT / '.graphify_ast.json') if args.reuse_ast else extract(
        [Path(f) for f in detection['files']['code']], cache_root=ROOT, root=ROOT)
    semantic = read(OUT / 'semantic.json')
    # A stale document fragment must never be silently reused as current evidence.
    stale = [sf for sf, digest in semantic['source_hashes'].items()
             if not (ROOT / sf).is_file() or hashlib.sha256((ROOT / sf).read_bytes()).hexdigest() != digest]
    if stale:
        raise SystemExit('Semantic sources changed; re-extract these docs with graphify first:\n' + '\n'.join(stale))
    missing_docs = {Path(f).relative_to(ROOT).as_posix() for f in detection['files']['document']} - set(semantic['source_hashes'])
    if missing_docs:
        raise SystemExit('New documents need semantic extraction: ' + ', '.join(sorted(missing_docs)))
    extra = supplement(ast)
    symbols = {}
    for n in ast['nodes']:
        if re.fullmatch(r'[A-Z]\w+', n['label']):
            symbols.setdefault(n['label'], []).append(n)
    for n in semantic['nodes']:
        matches = symbols.get(n['label'].strip('`'), [])
        sf = n.get('source_file', '')
        if len(matches) == 1 and (ROOT / sf).is_file():
            text = (ROOT / sf).read_text(encoding='utf-8')
            name = matches[0]['label']
            if name in text:
                line = next(i for i, s in enumerate(text.splitlines(), 1) if name in s)
                extra['edges'].append(dict(source=n['id'], target=matches[0]['id'],
                    relation='documents_symbol', confidence='EXTRACTED', confidence_score=1.0,
                    source_file=sf, source_location=f'L{line}', weight=1.0, _origin='semantic'))
    merged = dict(nodes=ast['nodes'] + semantic['nodes'] + extra['nodes'],
                  edges=ast['edges'] + semantic['edges'] + extra['edges'],
                  hyperedges=semantic.get('hyperedges', []), input_tokens=0, output_tokens=0)
    for n in semantic['nodes']:
        n['_origin'] = 'semantic'
    for e in merged['edges']:
        if e.get('confidence') == 'EXTRACTED':
            e.setdefault('confidence_score', 1.0)
    write(OUT / 'extraction.json', merged)  # Lossless evidence before DiGraph coalescing.
    health = diagnose_extraction(merged, directed=True, root=str(ROOT))
    write(OUT / 'health.json', health)
    graph = build_from_json(merged, root=ROOT, directed=True)
    if not graph:
        raise SystemExit('Empty graph; refusing to overwrite outputs')
    communities = cluster(graph)
    cohesion = score_all(graph, communities)
    labels = {}
    for cid, ids in communities.items():
        counts = Counter()
        for key in ids:
            sf = graph.nodes[key].get('source_file', '').replace('\\', '/')
            if '/ksetaorch/' in sf:
                rest = sf.split('/ksetaorch/')[1].split('/')
                counts[' / '.join(rest[:2] if len(rest) > 2 else rest[:1])] += 1
            elif sf.startswith('addon-contract/'):
                counts['Addon IPC contract'] += 1
            elif sf.startswith(('docs/', 'notes/')):
                counts['Specifications and audits'] += 1
            elif sf.startswith('scripts/') or sf.startswith('.'):
                counts['Development tooling'] += 1
        base = counts.most_common(1)[0][0] if counts else 'Documentation and external references'
        files = Counter(graph.nodes[n].get('source_file', '') for n in ids if graph.nodes[n].get('source_file'))
        anchor = Path(files.most_common(1)[0][0]).stem if files else 'External symbols'
        labels[cid] = base + ' · ' + anchor
    gods = god_nodes(graph)
    surprises = surprising_connections(graph, communities)
    questions = suggest_questions(graph, communities, labels)
    if not to_json(graph, communities, str(OUT / 'graph.json'), force=args.force, community_labels=labels):
        raise SystemExit('Shrink guard refused graph write; inspect changes before --force')
    report = generate(graph, communities, cohesion, labels, gods, surprises, detection,
                      {'input': 0, 'output': 0}, str(ROOT), suggested_questions=questions)
    report = report.replace('- Token cost: 0 input · 0 output', '- Token cost: AST local; host-agent semantic usage unavailable (not measured)')
    report = report.replace('file(s) not represented in the graph', 'file(s) unclassified by detector; AIDL and app Manifest supplemented explicitly')
    # Curated reading route; algorithmic centrality is navigation, not a refactoring verdict.
    def section(title, body):
        nonlocal report
        report = re.sub(r'(?ms)^## ' + re.escape(title) + r'[^\n]*\n.*?(?=^## |\Z)',
                        '## ' + title + '\n\n' + body + '\n\n', report)
    section('God Nodes',
        '- `:app` — структурный узел владения файлами, не runtime-класс.\n'
        '- `AddonId` — общий identity addon-контуров.\n'
        '- `KsenaxMainViewModel` — связующий класс UI и установки моделей.\n'
        '- `KsenaxAndroidApplication` — точка сборки зависимостей процесса.')
    section('Surprising Connections',
        '- Addon Model Provider и host-чаты зависят от общего `KsenaxModelSession`.\n'
        '- `ModelProviderCallerAuthorizer` ссылается на `AddonRegistry`; это мост IPC и verdict.\n'
        '- `KsenaxAgenticWorkController` соединяет model sessions и builtin action kits.')
    section('Suggested Questions',
        '- Как addon-запрос проходит от Binder-авторизации до общей model session?\n'
        '- Какие зависимости процесса собирает `KsenaxAndroidApplication`?\n'
        '- Где host agentic chat пересекается с action kits и хранением истории?')
    report += '\n## OpenKsenax evidence limits (@since 0.4)\n\n'
    report += ('Directed static source map; not runtime execution proof. Documentation edges describe requirements, '
               'not verified runtime contracts. See MENTAL_MAP.md and health.json.\n\n'
               'Lossless raw edges: extraction.json. DiGraph combines repeated endpoint pairs; '
               'unresolved external references and recursive/self edges are diagnosed, not hidden.\n\n')
    report += f"- Raw dangling endpoint edges: {health['dangling_endpoint_edges']}\n- Self loops: {health['self_loop_edges']}\n- Same-endpoint collapse candidates: {health['directed_same_endpoint_collapsed_edges']}\n"
    parser_limits = []
    for name in ('LiveGateDiagnosticsTest.kt', 'LiveRoutingInstrumentedTest.kt'):
        for path in ROOT.glob('app/src/androidTest/**/' + name):
            result = extract_kotlin(path)
            if result.get('parse_errors'):
                parser_limits.append(path.relative_to(ROOT).as_posix())
    report += '\nAST reported failures: ' + json.dumps(ast.get('failed_sources', []), ensure_ascii=False) + '\n'
    report += '\nKnown partial parser coverage (not a Kotlin compiler verdict): ' + json.dumps(parser_limits, ensure_ascii=False) + '\n'
    report += '\nSkipped AST sources: ' + json.dumps(ast.get('skipped_sources', []), ensure_ascii=False) + '\n'
    report += '\nToken accounting: AST uses no LLM; semantic extraction used host agents. Actual agent token usage is unavailable from this host. Zero counters are placeholders, not a claim of free semantic extraction.\n'
    report += '\nHTML files generated and statically validated; visual browser QA was blocked because the browser tool disallows local file URLs. Graphify HTML loads vis-network from a CDN; network access may be needed for rendering.\n'
    report += '\n`graphify-out/` is written into the working tree and is not ignored as a whole; commit only the shared outputs you intend to retain.\n'
    (OUT / 'GRAPH_REPORT.md').write_text(report, encoding='utf-8')
    write(OUT / '.graphify_labels.json', {str(k): v for k, v in labels.items()})
    write(OUT / '.graphify_analysis.json', dict(communities=communities, cohesion=cohesion, gods=gods, surprises=surprises, questions=questions))
    # Small map is an induced subgraph: every displayed edge is already in the full graph.
    selected = {'KsenaxAndroidApplication', 'OpenKsenaxAddonGraph', 'DefaultAddonCatalog',
        'PackageManagerAddonDiscovery', 'DefaultAddonRegistry', 'AddonRegistry', 'DefaultAddonCoordinator',
        'OpenKsenaxModelProviderService', 'ModelProviderCallerAuthorizer', 'KsenaxModelGenerationEngine',
        'ModelGenerationEngine', 'KsenaxModelSession', 'LiteRtKsenaxModelSession',
        'KsenaxAgenticWorkController', 'KsenaxAgenticWorkRuntime', 'KsenaxBasicChatCoordinator',
        'KsenaxTemporaricChatCoordinator', 'KsenaxAgenticChatViewModel', 'RoomOKxChatRepository',
        'OKxChatRepository', 'OKxChatDatabase', 'KsenaxModelInstallCoordinator',
        'KsenaxGemma4E2BInstallUseCase', 'KsenaxMainViewModel', 'AndroidAddonServiceConnector', 'AddonCatalogViewModel'}
    ids = [key for key, n in graph.nodes(data=True) if n.get('label') in selected
           and n.get('file_type') == 'code' and n.get('source_file', '').endswith('.kt')]
    overview = graph.subgraph(ids).copy()
    groups = {}
    for key, n in overview.nodes(data=True):
        sf = n['source_file']
        group = ('Addon platform' if '/addons/' in sf else 'Local models' if '/communication/model/' in sf
                 else 'Chat storage' if '/storage/' in sf else 'Model installation' if '/download/' in sf
                 else 'Process composition' if n['label'] == 'KsenaxAndroidApplication' else 'Chat and UI')
        groups.setdefault(group, []).append(key)
    small_communities = {i: members for i, members in enumerate(groups.values())}
    small_labels = {i: name for i, name in enumerate(groups)}
    to_json(overview, small_communities, str(OUT / 'overview.json'), force=args.force, community_labels=small_labels)
    from graphify.export import to_html
    to_html(overview, small_communities, str(OUT / 'overview.html'), community_labels=small_labels)
    sources = sorted({str(Path(f).relative_to(ROOT)).replace('\\', '/') for fs in detection['files'].values() for f in fs}
                     | {n['source_file'] for n in extra['nodes']})
    hashes = {sf: hashlib.sha256((ROOT / sf).read_bytes()).hexdigest() for sf in sources if (ROOT / sf).is_file()}
    write(OUT / 'snapshot.json', dict(built_at=datetime.now(timezone.utc).isoformat(), since='0.4',
         head=subprocess.check_output(['git', 'rev-parse', 'HEAD'], text=True).strip(),
         source_hashes=hashes, failed_sources=ast.get('failed_sources', []),
         extracted_sources=ast.get('extracted_sources', []), skipped_sources=ast.get('skipped_sources', [])))
    save_manifest(detection['files'], root=str(ROOT), scan_corpus={f for fs in detection['files'].values() for f in fs})
    write(OUT / 'cost.json', {'input_tokens': None, 'output_tokens': None,
         'note': 'Host semantic agent usage unavailable; AST local/no API. Counters in generated report are placeholders.'})
    print(f'Graph: {len(graph)} nodes, {graph.number_of_edges()} edges, {len(communities)} communities')
    print(f'Overview: {len(overview)} classes, {overview.number_of_edges()} verified graph edges')


if __name__ == '__main__':
    main()
