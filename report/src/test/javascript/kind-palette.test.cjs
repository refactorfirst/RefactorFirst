const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { resolve } = require('node:path');
const { test } = require('node:test');

// The colours of the kinds of problem, read from rf-palette.css itself (palette.json does
// not carry them). A kind's colour is used for an outline, a shape and an icon, never for
// words, so each must pass 3:1 (WCAG 1.4.11) on the page, the grey rows and the cards, in
// both themes. Later changes add their tokens to KIND_MARKS.

const PALETTE_CSS = resolve(__dirname, '../../main/resources/assets/rf-palette.css');
const LIGHT = ':root';
const DARK = ':root:has(#rf-theme-dark:checked)';
const BACKGROUNDS = ['--bg-color', '--surface-color', '--card-bg'];

const KIND_MARKS = [
    '--kind-cycle',
    '--kind-god-class',
    '--kind-brain-class',
    '--kind-brain-method',
    '--kind-feature-envy',
    '--kind-coupling',
    '--kind-other-smell',
];

function luminance(hex) {
    const value = hex.replace('#', '');
    const channels = [0, 2, 4].map(offset => {
        const channel = parseInt(value.slice(offset, offset + 2), 16) / 255;
        return channel <= 0.03928
            ? channel / 12.92
            : Math.pow((channel + 0.055) / 1.055, 2.4);
    });
    return 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2];
}

function contrastRatio(foreground, background) {
    const l1 = luminance(foreground);
    const l2 = luminance(background);
    const [lighter, darker] = l1 >= l2 ? [l1, l2] : [l2, l1];
    return (lighter + 0.05) / (darker + 0.05);
}

function parseRules(noCommentsCss) {
    const rules = new Map();
    const ruleRe = /([^{}]+)\{([^{}]*)\}/g;
    let match;
    while ((match = ruleRe.exec(noCommentsCss)) !== null) {
        for (const selector of match[1].split(',')) {
            rules.set(selector.trim(), match[2]);
        }
    }
    return rules;
}

function cssVarsOf(body) {
    const vars = new Map();
    const varRe = /(--[\w-]+)\s*:\s*([^;]+);/g;
    let match;
    while ((match = varRe.exec(body)) !== null) {
        vars.set(match[1], match[2].trim());
    }
    return vars;
}

const rules = parseRules(readFileSync(PALETTE_CSS, 'utf8').replace(/\/\*[\s\S]*?\*\//g, ''));

// Colours used for words must pass 4.5:1 (WCAG 1.4.3) on the same backgrounds.
// Commit Count's red and orange are words too.
const TEXT_COLOURS = ['--slogan-color', '--limit-far', '--limit-near'];

// The flags on priority 1, 2 and 3 are marks (3:1). On the light page the yellow and the orange
// fills are too pale, so the dark outline carries the flag. On the dark page the outline and pole
// take the page's text colour, so the pole shows; the outline and each fill pass on their own.
const FLAG_FILLS = ['--flag-1', '--flag-2', '--flag-3'];

for (const [theme, selector, marks] of [
    ['light', LIGHT, ['--flag-outline']],
    ['dark', DARK, ['--flag-outline', ...FLAG_FILLS]],
]) {
    test(`the flags pass 3:1 on the ${theme} backgrounds through ${marks.join(', ')}`, () => {
        const vars = cssVarsOf(rules.get(selector) || '');
        const failures = [];
        for (const mark of marks) {
            for (const background of BACKGROUNDS) {
                const fg = vars.get(mark);
                if (!fg) { failures.push(`${mark} missing`); continue; }
                const ratio = contrastRatio(fg, vars.get(background));
                if (ratio < 3) failures.push(`${mark} ${fg} on ${background}: ${ratio.toFixed(2)}`);
            }
        }
        assert.deepEqual(failures, []);
    });
}

for (const [theme, selector] of [['light', LIGHT], ['dark', DARK]]) {
    test(`every summary text colour passes 4.5:1 on the ${theme} backgrounds`, () => {
        const vars = cssVarsOf(rules.get(selector) || '');
        const failures = [];
        for (const colour of TEXT_COLOURS) {
            for (const background of BACKGROUNDS) {
                const fg = vars.get(colour);
                if (!fg) { failures.push(`${colour} missing`); continue; }
                const ratio = contrastRatio(fg, vars.get(background));
                if (ratio < 4.5) failures.push(`${colour} ${fg} on ${background}: ${ratio.toFixed(2)}`);
            }
        }
        assert.deepEqual(failures, []);
    });
}

for (const [theme, selector] of [['light', LIGHT], ['dark', DARK]]) {
    test(`every kind colour passes 3:1 as a mark on the ${theme} backgrounds`, () => {
        // Given the theme's palette block
        const vars = cssVarsOf(rules.get(selector) || '');
        const failures = [];
        for (const mark of KIND_MARKS) {
            // When each kind colour is measured against each background
            for (const background of BACKGROUNDS) {
                const fg = vars.get(mark);
                const bg = vars.get(background);
                if (!fg) { failures.push(`${mark} missing`); continue; }
                const ratio = contrastRatio(fg, bg);
                if (ratio < 3) failures.push(`${mark} ${fg} on ${background} ${bg}: ${ratio.toFixed(2)}`);
            }
        }
        // Then none falls under 3:1
        assert.deepEqual(failures, []);
    });
}
