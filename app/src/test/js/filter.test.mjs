// Runs the real filter and rules against data shaped like the sites'. Run with: node --test app/src/test/js/filter.test.mjs
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import vm from 'node:vm';

const read = (name) => readFileSync(new URL(`../../main/assets/web/${name}`, import.meta.url), 'utf8');
const engine = read('filter.js');
const rules = JSON.parse(read('rules.json'));

/** A page just big enough for the filter to start in. */
function page(site, groups, pathname = '/') {
  const seen = { css: [], left: null };
  const context = vm.createContext({
    seen,
    Response: class {
      constructor(text) { this.body = text; }
      async text() { return this.body; }
    },
    XMLHttpRequest: class { get response() { return this.data; } },
    CSSStyleSheet: class { insertRule(rule) { seen.css.push(rule); } },
    document: { adoptedStyleSheets: [] },
    history: { pushState(_, __, path) { context.location.pathname = path; }, replaceState() {} },
    location: { pathname, replace(path) { seen.left = path; } },
    addEventListener() {},
  });
  context.window = context.top = context;
  vm.runInContext(`${engine}\nbonkFilter(${JSON.stringify(rules[site])}, ${JSON.stringify(groups)});`, context);
  const parse = (value) => JSON.parse(vm.runInContext(`JSON.stringify(JSON.parse(${JSON.stringify(JSON.stringify(value))}))`, context));
  return { context, seen, parse };
}

const video = { richItemRenderer: { content: { videoWithContextRenderer: { videoId: 'a' } } } };
const ad = { richItemRenderer: { content: { adSlotRenderer: { fulfillmentContent: {} } } } };
const shelf = { richSectionRenderer: { content: { gridShelfViewModel: { header: {}, contents: [{ shortsLockupViewModel: {} }] } } } };
const feed = (...contents) => ({ richGridRenderer: { contents } });
const all = ['ads', 'shortsInFeeds', 'shortsEverywhere'];

test('takes ads out of a feed and leaves videos', () => {
  assert.deepEqual(page('youtube', ['ads']).parse(feed(ad, video, shelf)), feed(video, shelf));
});

test('takes the Shorts shelf out of feeds, but not a channel\'s own Shorts', () => {
  const own = { richItemRenderer: { content: { shortsLockupViewModel: {} } } };
  assert.deepEqual(page('youtube', all.slice(0, 2)).parse(feed(shelf, video, own)), feed(video, own));
  assert.deepEqual(page('youtube', all).parse(feed(shelf, video, own)), feed(video));
});

test('drops a section left empty and keeps the list it was in', () => {
  const section = (...contents) => ({ itemSectionRenderer: { contents } });
  const results = { sectionListRenderer: { contents: [section({ adSlotRenderer: {} })] } };
  assert.deepEqual(page('youtube', ['ads']).parse(results), { sectionListRenderer: { contents: [] } });
});

test('takes the Shorts tab out of the bottom bar', () => {
  const tab = (id) => ({ pivotBarItemRenderer: { pivotIdentifier: id } });
  assert.deepEqual(page('youtube', all).parse([tab('FEwhat_to_watch'), tab('FEshorts')]), [tab('FEwhat_to_watch')]);
});

test('clears ads from the player response, however the page gets it', async () => {
  const player = { videoDetails: { videoId: 'a' }, adPlacements: [{}], adSlots: [{}], playerAds: [{}] };
  const clean = { videoDetails: { videoId: 'a' } };
  const { context, parse } = page('youtube', ['ads']);
  assert.deepEqual(parse(player), clean);
  context.text = JSON.stringify(player);
  const run = (code) => vm.runInContext(code, context);
  assert.deepEqual(JSON.parse(await run('new Response(text).json().then(JSON.stringify)')), clean);
  assert.deepEqual(JSON.parse(run('var ytInitialPlayerResponse = eval(`(${text})`); JSON.stringify(ytInitialPlayerResponse)')), clean);
});

test('takes sponsored posts out of the Instagram feed', () => {
  const post = { node: { media: { id: '1' }, ad: null } };
  const sponsored = { node: { media: null, ad: { items: [{ id: '2' }] } } };
  const asAds = { node: { media: null, ad: null, ad4ad_in_webfeed: { id: '3' } } };
  const wrap = (...edges) => ({ data: { xdt_api__v1__feed__timeline__connection: { edges, page_info: { end_cursor: 'x' } } } });
  assert.deepEqual(page('instagram', ['ads']).parse(wrap(post, sponsored, asAds)), wrap(post));
});

test('turns away from short videos only when they are blocked', () => {
  assert.equal(page('instagram', all, '/reels/abc/').seen.left, '/');
  assert.equal(page('instagram', all, '/nasa/reel/abc/').seen.left, '/');
  assert.equal(page('instagram', all, '/reelsfan/').seen.left, null);
  assert.equal(page('instagram', all.slice(0, 2), '/reels/abc/').seen.left, null);
  const { context, seen } = page('youtube', all);
  vm.runInContext('history.pushState(null, "", "/shorts/abc")', context);
  assert.equal(seen.left, '/');
});

test('leaves other data alone, including broken text', () => {
  const { context, parse } = page('youtube', all);
  assert.deepEqual(parse({ a: [1, null, 'adSlotRenderer'], b: {} }), { a: [1, null, 'adSlotRenderer'], b: {} });
  assert.throws(() => vm.runInContext('JSON.parse("{")', context), { name: 'SyntaxError' });
});
