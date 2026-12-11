const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { resolve } = require('node:path');
const { test } = require('node:test');

const Mustache = require('./vendor/mustache.js');

const TEMPLATE_PATH = resolve(__dirname, '../../main/resources/templates/refactor-first-report.mustache');
const GOLDEN_PATH = resolve(__dirname, '../../test/resources/golden/mustache/refactor-first-report.mustache.html');
// The 25 limit rows of "What things mean", as Java builds them (pinned by ReportGuideTest).
const LIMITS_PATH = resolve(__dirname, '../../test/resources/golden/mustache/report-guide-limits.json');

function loadTemplate() {
    return readFileSync(TEMPLATE_PATH, 'utf8');
}

function escapeHtml(string) {
    return String(string)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function loadGolden() {
    return readFileSync(GOLDEN_PATH, 'utf8');
}

function fixtureView() {
    const project = {
        name: 'TestProject',
        version: '1.0.0',
        repoUrl: 'https://github.com/test/test/blob/',
        baseDir: '/test',
        scanTimestamp: '9/8/26, 7:34 PM',
        hasAnyDisharmony: true,
        analysisFailed: false,
    };
    const classMap = {
        graphId: 'classGraph',
        classCount: 10,
        relationshipCount: 20,
        dotThreshold: 4000,
        dotThresholdExceeded: false,
        hasEdges: false,
    };
    const classRelationshipsToRemove = {
        cycleCount: 1,
        relationshipsToRemoveCount: 1,
        hasRelationships: true,
        relationships: [
            {
                sourceClass: 'com.example.A',
                targetClass: 'com.example.B',
                sourceClassPath: 'src/main/java/com/example/A.java',
                targetClassPath: 'src/main/java/com/example/B.java',
                simpleSourceClassName: 'A',
                simpleTargetClassName: 'B',
                sourceMarked: true,
                targetMarked: false,
                weight: 5,
                priority: 1,
                hasFlag: true,
                flagLevel: '1',
                cycleCount: 3,
                effortRank: 2,
                alsoRemovesPackageRelationship: false,
                packageCycleCount: 0,
            },
        ],
    };
    const packageMap = {
        graphId: 'packageGraph',
        classCount: 0,
        relationshipCount: 0,
        dotThreshold: 4000,
        dotThresholdExceeded: false,
        hasEdges: false,
    };
    const packageRelationshipsToRemove = {
        cycleCount: 0,
        relationshipsToRemoveCount: 0,
        hasRelationships: false,
        relationships: [],
    };
    const disharmonies = [
        {
            type: 'God Class',
            anchorId: 'GOD',
            family: 'god-class', shape: 'class', icon: 'eye', hasShape: true, hasIcon: true,
            title: 'God Classes',
            methodLevel: false,
            problem: 'God Classes take on too much responsibility',
            solution: 'Extract related functionality',
            maxPriority: 5,
            chart: {
                canvasId: 'chart_GOD',
                xAxisLabel: 'Effort to refactor',
                yAxisLabel: 'Relative churn',
                bubbles: [
                    {
                        id: 'TestClass',
                        label: 'TestClass.java',
                        x: 5,
                        y: 10,
                        r: 24,
                        priority: 1,
                        effortRank: 5,
                        changePronenessRank: 10,
                    },
                ],
            },
            table: {
                headers: ['Class', 'Priority', 'Commit Count'],
                rows: [
                    {
                        cells: [
                            { content: 'TestClass.java', path: 'src/main/java/TestClass.java', align: 'left' },
                            { content: '1', align: 'right', hasFlag: true, flagLevel: '1' },
                            { content: '7', align: 'right' }, // one row: nothing to compare, so plain
                        ],
                    },
                ],
            },
        },
        {
            type: 'Feature Envy',
            anchorId: 'FEATURE_ENVY',
            family: 'feature-envy', shape: 'method', icon: 'magnet', hasShape: true, hasIcon: true,
            title: 'Feature Envy',
            methodLevel: true,
            problem: 'Method is more interested in data in other classes than its own class.',
            solution: 'Move the method to the class whose data it uses.',
            maxPriority: 1,
            chart: { canvasId: null, xaxisLabel: null, yaxisLabel: null, bubbles: [] },
            table: {
                headers: ['Class', 'Method', 'Priority'],
                rows: [
                    {
                        cells: [
                            { content: 'OrderLedger.java', path: 'src/main/java/com/example/shop/OrderLedger.java', align: 'left' },
                            { content: 'total()', align: 'left' },
                            { content: '1', align: 'right', hasFlag: true, flagLevel: '1' },
                        ],
                    },
                ],
            },
        },
    ];
    // Worked out by ViewModelFactory.summary from the fixture DTO; typed here by hand.
    const kind = (anchorId, name, family, shape, icon, countText, target) => ({
        anchorId, name, family, shape, icon, hasShape: shape !== '', hasIcon: icon !== '', countText, target,
    });
    const summary = {
        classCount: 10,
        packageCount: 0,
        hasKinds: true,
        kinds: [
            kind('CYCLES', 'Class cycles', 'cycle', '', 'ring', '1 cycle', 'Class Cycles'),
            kind('GOD', 'God Class', 'god-class', 'class', 'eye', '1 of 10 classes', 'God Classes'),
            kind('FEATURE_ENVY', 'Feature Envy', 'feature-envy', 'method', 'magnet', '1 method', 'Feature Envy'),
        ],
    };
    const guide = { limits: JSON.parse(readFileSync(LIMITS_PATH, 'utf8')) };
    // Worked out by NamedInMore from the report builder's findings (InteractiveTemplateFixture.namedInMore);
    // typed here by hand: OrderLedger is a God Class with Feature Envy in two of its methods.
    const namedKind = (anchorId, name, target, family, shape, icon, times) => ({
        anchorId, name, target, family, shape, icon, hasShape: shape !== '', hasIcon: icon !== '', times, hasTimes: times > 1,
    });
    const namedInMore = {
        hasClasses: true,
        countText: '1 class comes up under two or more kinds of problem.',
        hasMore: false,
        classes: [{
            name: 'OrderLedger',
            kinds: [
                namedKind('GOD', 'God Class', 'God Classes', 'god-class', 'class', 'eye', 1),
                namedKind('FEATURE_ENVY', 'Feature Envy', 'Feature Envy', 'feature-envy', 'method', 'magnet', 2),
            ],
        }],
    };
    const classCycles = {
        hasCycles: true,
        summary: [{ cycleName: 'A -> B -> C -> A', priority: 1, classCount: 3, relationshipCount: 3 }],
        largestCycle: {
            hasCycleMap: true,
            cycleName: 'A -> B -> C -> A',
            cycleIdentifier: 'graph_cycle',
            classCount: 2,
            relationshipCount: 2,
            breakdown: [
                { className: 'ClassA', classPath: 'src/main/java/ClassA.java', marked: true, edgesHtml: 'A &#8594; B : 1' },
            ],
        },
    };
    function addUrls(value) {
        if (!value || typeof value !== 'object') return;
        Object.entries(value).forEach(([key, child]) => {
            if (typeof child === 'string' && (key === 'path' || key.endsWith('Path'))) {
                value[key === 'path' ? 'sourceUrl' : key.replace('Path', 'Url')] =
                    project.repoUrl + child.split('/').map(encodeURIComponent).join('/');
            } else addUrls(child);
        });
    }
    [classRelationshipsToRemove, disharmonies, classCycles].forEach(addUrls);
    return {
        project,
        classMap,
        classRelationshipsToRemove,
        packageMap,
        packageRelationshipsToRemove,
        hasDisharmonies: true,
        disharmonies,
        classCycles,
        hasPageParts: true,
        summary,
        guide,
        namedInMore,
        // The rf-data JSON block and inlined-asset markers are pipeline-provided;
        // the fixture pins inert placeholder strings matching DualEngineGoldenTest.
        rfDataBlock: '{"project":{"name":"TestProject"},"graphs":{"classGraph":"digraph {}"}}',
    };
}

// T2.3: cross-language dual-engine golden — the Java mustache engine and the vendored
// mustache.js must render the same fixture view model to the same bytes.
test('mustache.js renders the fixture view model byte-identically to the Java golden', () => {
    const rendered = Mustache.render(loadTemplate(), fixtureView(), undefined, { escape: escapeHtml });
    assert.equal(rendered, loadGolden());
});

// P3/T3.4 subset addition: implicit iterator ({{.}}) over string lists and parent-scope
// dotted lookups — the simple-report template's table subset — must render identically
// to the Java engine (TemplateEngineTest.rendersImplicitIteratorsAndParentScopeDottedLookups).
test('mustache.js renders the implicit-iterator subset like the Java engine', () => {
    const view = {
        project: { repoUrl: 'https://github.com/test/test/blob/' },
        headers: ['Class', 'Priority'],
        rows: [{ path: 'src/main/java/TestClass.java' }],
    };
    const template =
        '{{#headers}}<th scope="col">{{.}}</th>{{/headers}}' +
        '{{#rows}}{{#path}}<a href="{{project.repoUrl}}{{path}}">{{/path}}x{{#path}}</a>{{/path}}{{/rows}}';
    assert.equal(
        Mustache.render(template, view, undefined, { escape: escapeHtml }),
        '<th scope="col">Class</th><th scope="col">Priority</th>' +
            '<a href="https://github.com/test/test/blob/src/main/java/TestClass.java">x</a>');
});

// The report summary: the simple page's new parts, rendered by mustache.js, must be the
// bytes the Java engine renders (SimpleHtmlReportTemplateTest pins the same file).
const SIMPLE_TEMPLATE_PATH = resolve(__dirname, '../../main/resources/templates/refactor-first-simple-report.mustache');
const SIMPLE_PARTS_PATH = resolve(__dirname, '../../test/resources/golden/mustache/simple-report-new-parts.html');

function simpleNewParts(html) {
    const top = html.substring(html.indexOf('<p class="rf-premise">'), html.indexOf('<section '));
    const meaning = html.substring(html.indexOf('<h2 id="WHAT_THINGS_MEAN"'), html.indexOf('</main>'));
    return top + meaning;
}

function renderBoth() {
    const view = fixtureView();
    return {
        full: Mustache.render(loadTemplate(), view, undefined, { escape: escapeHtml }),
        simple: Mustache.render(readFileSync(SIMPLE_TEMPLATE_PATH, 'utf8'), view, undefined, { escape: escapeHtml }),
    };
}

test('simple template renders the summary and What things mean the same as the Java engine', () => {
    // Given the fixture view, When the simple page renders on mustache.js
    const { simple } = renderBoth();
    // Then its premise, index, summary and What things mean are the Java engine's bytes
    assert.equal(simpleNewParts(simple), readFileSync(SIMPLE_PARTS_PATH, 'utf8'));
});

// The marks a piece of the page draws, in order, as their symbol ids.
function marksIn(piece) {
    return [...piece.matchAll(/<use href="#(rf-[a-z-]+)"\/>/g)].map((m) => m[1]);
}

function segment(html, start, end) {
    const from = html.indexOf(start);
    assert.ok(from >= 0, `not on the page: ${start}`);
    return html.substring(from, html.indexOf(end, from) + end.length);
}

test('God Class draws its square and the eye on both pages, and no triangle is left in either sprite', () => {
    // Given both pages rendered on mustache.js
    const { full, simple } = renderBoth();
    for (const html of [full, simple]) {
        const squareThenEye = ['rf-shape-class', 'rf-icon-eye'];
        // Then the summary tag, the Named in more label and the row in The tags draw the square, then the eye
        assert.deepEqual(marksIn(segment(html, '<a class="rf-tag rf-kind-god-class"', '</a>')), squareThenEye);
        assert.deepEqual(marksIn(segment(html, '<a class="rf-kind-label rf-kind-god-class"', '</a>')), squareThenEye);
        const tagsRow = segment(html, '<dt><span class="rf-tag rf-kind-god-class">', '</dt>');
        assert.deepEqual(marksIn(tagsRow), squareThenEye, tagsRow);
        // and so does each God Class row of the limits table
        const rows = [...html.matchAll(/<span class="rf-kind-label rf-kind-god-class">(.*?)<\/span>/g)];
        assert.equal(rows.length, 3, 'the three God Class limits');
        for (const row of rows) assert.deepEqual(marksIn(row[1]), squareThenEye, row[0]);
        // the eye is an outline in the line style of the brain and the data store
        const eye = segment(html, '<symbol id="rf-icon-eye"', '</symbol>');
        assert.ok(eye.includes('fill="none" stroke="currentColor" stroke-width="2"') && !eye.includes('fill="currentColor"'), eye);
        // and the sprite holds no triangle
        const sprite = segment(html, '<svg class="rf-sprite"', '</svg>');
        assert.ok(!sprite.includes('rf-icon-god') && !sprite.includes('M12 3 L22 21 H2 Z'), sprite);
        assert.ok(!html.includes('#rf-icon-god"'), 'no mark draws the old symbol');
    }
});

test('section headings carry their kind marks on both pages, as on the Java engine', () => {
    // Given both pages rendered on mustache.js
    const { full, simple } = renderBoth();
    const heading = (html, start) => {
        const from = html.indexOf(start);
        assert.ok(from >= 0, `no heading ${start}`);
        return html.substring(from, html.indexOf('</h', from) + 5);
    };
    for (const [html, god, envy, edges, cycles] of [
        [full, '<h3 id="GOD"', '<h3 id="FEATURE_ENVY"', '<h2 id="CLASSEDGES"', '<h2 id="CYCLES"'],
        [simple, '<h2 id="GOD-title"', '<h2 id="FEATURE_ENVY-title"', '<h2 id="CLASSEDGES-title"', '<h2 id="CYCLES-title"'],
    ]) {
        // Then each heading carries its hidden marks
        const g = heading(html, god);
        assert.ok(g.includes('<span class="rf-heading-marks" aria-hidden="true">'), g);
        // the eye left of the words and the square right of them, like Brain Class
        assert.deepEqual(marksIn(g), ['rf-icon-eye', 'rf-shape-class'], g);
        const e = heading(html, envy);
        assert.ok(e.includes('<use href="#rf-shape-method"/>') && e.includes('<use href="#rf-icon-magnet"/>'), e);
        // icon left of the words, class or method sign right of them
        assert.ok(e.indexOf('rf-icon-magnet') < e.indexOf('Feature Envy') && e.indexOf('Feature Envy') < e.indexOf('rf-shape-method'), e);
        for (const start of [edges, cycles]) assert.ok(heading(html, start).includes('<use href="#rf-icon-ring"/>'), start);
    }
});

test('every limit row id is unique', () => {
    // Given both pages rendered on mustache.js
    const { full, simple } = renderBoth();
    for (const html of [full, simple]) {
        // When the limit row ids are collected
        const ids = [...html.matchAll(/id="(LIMIT_[A-Za-z_]+)"/g)].map(match => match[1]);
        // Then there are 25, each once
        assert.equal(ids.length, 25);
        assert.equal(new Set(ids).size, 25);
    }
});

test('every section on both pages ends with a back-to-top link to IN_THIS_REPORT', () => {
    const BACK = '<p class="rf-back-top"><a href="#IN_THIS_REPORT">&#8593; Back to top</a></p>';
    const { full, simple } = renderBoth();
    // Full page: one link between each part's heading and the next part's heading
    const parts = ['FINDINGS_SUMMARY', 'CLASSMAP', 'CLASSEDGES', 'GOD', 'FEATURE_ENVY', 'CYCLES', 'WHAT_THINGS_MEAN'];
    parts.forEach((id, i) => {
        const start = full.indexOf(`id="${id}"`);
        const end = i + 1 < parts.length ? full.indexOf(`id="${parts[i + 1]}"`) : full.indexOf('<footer>');
        assert.ok(start > 0 && end > start, `${id} in order`);
        // the findings summary sits at the top, so it has none
        const expected = id === 'FINDINGS_SUMMARY' ? 0 : 1;
        assert.equal(full.substring(start, end).split(BACK).length - 1, expected, `${id} ends with ${expected} link`);
    });
    assert.equal(full.split(BACK).length - 1, parts.length - 1);
    // Simple page: each findings section, plus the summary and What things mean
    const sections = [...simple.matchAll(/<section id="([A-Z_]+)"([\s\S]*?)<\/section>/g)];
    assert.ok(sections.length >= 5);
    for (const [, id, body] of sections) {
        assert.equal(body.split(BACK).length - 1, 1, `${id} ends with one link`);
    }
    assert.equal(simple.split(BACK).length - 1, sections.length + 1);
    for (const html of [full, simple]) {
        assert.equal(html.split('id="IN_THIS_REPORT"').length - 1, 1, 'one target');
    }
});

test('simple cycle navigation follows the availability of its section targets', () => {
    // Given cycles with and without a renderable map
    const template = readFileSync(resolve(__dirname,
        '../../main/resources/templates/refactor-first-simple-report.mustache'), 'utf8');
    for (const hasCycles of [false, true]) {
        for (const hasCycleMap of [false, true]) {
            // When rendering the simple report
            const html = Mustache.render(template, {project: {hasAnyDisharmony: true},
                classCycles: {hasCycles, largestCycle: {hasCycleMap}}});
            // Then each link exists exactly when its target section exists
            assert.equal(html.includes('href="#CYCLES"'), hasCycles);
            assert.equal(html.includes('href="#CYCLEMAP"'), hasCycles && hasCycleMap);
        }
    }
});

// The viewer (viewer/index.html) draws the full-page template straight from refactor-first.json,
// which leaves out what only the page's view model adds. Twin of JsonDrawnPageTest on the Java engine.
test('a page drawn from refactor-first.json leaves the page-only parts out cleanly', () => {
    // Given: JUnit's analysis as refactor-first.json holds it
    const json = JSON.parse(readFileSync(resolve(__dirname, '../resources/samples/junit4-analysis.json'), 'utf8'));

    // When: the template is drawn from the JSON alone, as the viewer does
    const html = Mustache.render(loadTemplate(), json, undefined, { escape: escapeHtml });

    // Then: the findings sections are drawn, and none of the page-only parts
    assert.ok(html.includes('<h3 id="GOD"'), 'the findings sections must still be drawn');
    for (const id of ['IN_THIS_REPORT', 'FINDINGS_SUMMARY', 'WHAT_THINGS_MEAN', 'MEANING_LIMITS', 'NAMED_IN_MORE']) {
        assert.ok(!html.includes(`id="${id}"`), id);
    }
    for (const part of ['rf-premise', 'rf-box-heading', 'rf-counter', 'rf-kinds', 'rf-tag', 'rf-sprite',
        'rf-heading-marks', 'rf-back-top', 'rf-kind-', 'rf-meaning', 'rf-flag', 'rf-limit-', 'rf-named']) {
        assert.ok(!html.includes(part), part);
    }
    // and every link inside the page has its target
    const ids = new Set([...html.matchAll(/\sid="([^"]+)"/g)].map(m => m[1]));
    const dangling = [...new Set([...html.matchAll(/href="#([^"]+)"/g)].map(m => m[1]))].filter(id => !ids.has(id));
    assert.deepEqual(dangling, []);
});
