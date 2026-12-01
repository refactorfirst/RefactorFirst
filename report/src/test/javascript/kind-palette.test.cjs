const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { resolve } = require('node:path');
const { test } = require('node:test');

// The colours of the kinds of problem, read from rf-palette.css itself (palette.json does
// not carry them). A kind's colour is used for an outline, a shape and an icon, never for
// words, so each must pass 3:1 (WCAG 1.4.11) on the page, the grey rows and the cards, in
// both themes. A later stop adds its tokens to KIND_MARKS.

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
