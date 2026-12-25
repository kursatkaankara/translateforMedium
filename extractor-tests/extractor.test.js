const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const path = require('node:path');
const { JSDOM } = require('jsdom');

const script = fs.readFileSync(path.join(__dirname, '../app/src/main/assets/extractor.js'), 'utf8');
const LONG = 'This sentence only exists to make the article long enough to count as a real one. '.repeat(5).trim();

function extract(html, { url = 'https://medium.com/@ada/hello-0123456789ab', state } = {}) {
  const { window } = new JSDOM(html, { url, runScripts: 'outside-only' });
  if (state) window.__APOLLO_STATE__ = state;
  return JSON.parse(window.eval(script));
}

function apolloState(paragraphs, { id = '0123456789ab', locked = false } = {}) {
  const state = {
    ROOT_QUERY: { __typename: 'Query' },
    'User:u1': { id: 'u1', name: 'Ada Lovelace' },
    'ImageMetadata:1*cat.png': { id: '1*cat.png', originalWidth: 1200, originalHeight: 800 },
    'MediaResource:m1': { id: 'm1', title: 'A video', href: 'https://youtu.be/x', iframeSrc: 'https://cdn.embedly.com/y' },
    [`Post:${id}`]: {
      id, title: 'Hello & welcome', detectedLanguage: 'en', readingTime: 4.4, creator: { __ref: 'User:u1' },
      'content({"postMeteringOptions":{}})': {
        isLockedPreviewOnly: locked,
        bodyModel: { paragraphs: paragraphs.map((_, i) => ({ __ref: `Paragraph:${id}_${i}` })) },
      },
    },
  };
  paragraphs.forEach((p, i) => { state[`Paragraph:${id}_${i}`] = { markups: [], ...p }; });
  return state;
}

test('Apollo: bütün paragraf türlerini bloklara çevirir', () => {
  const result = extract('<title>x</title>', {
    state: apolloState([
      { type: 'H3', text: 'Hello & welcome' },
      { type: 'H4', text: 'A subtitle' },
      { type: 'IMG', text: 'A cat', metadata: { __ref: 'ImageMetadata:1*cat.png' } },
      { type: 'P', text: LONG },
      { type: 'H3', text: 'Section' },
      { type: 'OLI', text: 'one' }, { type: 'OLI', text: 'two' },
      { type: 'P', text: 'break' },
      { type: 'OLI', text: 'restart' }, { type: 'ULI', text: 'dot' },
      { type: 'PRE', text: 'if (a < b) {\n  go();\n}' },
      { type: 'BQ', text: 'quote' },
      { type: 'IFRAME', text: '', iframe: { mediaResource: { __ref: 'MediaResource:m1' } } },
      { type: 'MIXTAPE_EMBED', text: 'Other story\nIts summary\nmedium.com', mixtapeMetadata: { href: 'https://medium.com/p/ffffffffffff' } },
    ]),
  });
  assert.equal(result.status, 'ok');
  assert.equal(result.source, 'apollo');
  assert.equal(result.author, 'Ada Lovelace');
  assert.equal(result.id, '0123456789ab');
  assert.equal(result.minutes, 4);
  assert.deepEqual(result.blocks.map((b) => b.type),
    ['title', 'h3', 'image', 'p', 'h2', 'ol', 'ol', 'p', 'ol', 'ul', 'code', 'quote', 'embed', 'embed']);
  assert.equal(result.blocks[0].html, 'Hello &amp; welcome');
  assert.equal(result.blocks[2].src, 'https://miro.medium.com/v2/resize:fit:1400/1*cat.png');
  assert.equal(result.blocks[2].html, 'A cat');
  assert.deepEqual(result.blocks.filter((b) => b.type === 'ol').map((b) => b.ordinal), [1, 2, 1]);
  assert.equal(result.blocks[10].html, 'if (a &lt; b) {\n  go();\n}');
  assert.equal(result.blocks[12].src, 'https://youtu.be/x');
  assert.equal(result.blocks[13].html, 'Other story');
});

test('Apollo: iç içe ve kesişen biçimler geçerli etiketler üretir', () => {
  const text = 'bold link code & <tag>';
  const result = extract('', {
    state: apolloState([
      { type: 'P', text: LONG },
      {
        type: 'P', text,
        markups: [
          { type: 'STRONG', start: 0, end: 9 },
          { type: 'A', start: 5, end: 14, href: 'https://example.com/a?source=post_page-----1&x=1' },
          { type: 'CODE', start: 10, end: 14 },
          { type: 'A', start: 15, end: 16, href: 'javascript:alert(1)' },
        ],
      },
    ]),
  });
  const block = result.blocks[2];
  assert.equal(block.html, '<b>bold <a id="0">link</a></b><a id="0"> <code>code</code></a> &amp; &lt;tag&gt;');
  assert.deepEqual(block.links, ['https://example.com/a?x=1']);
  assert.equal(result.blocks[0].type, 'title');
});

test('Apollo: önerilen yazılar yerine adresteki yazıyı seçer', () => {
  const state = {
    ...apolloState([{ type: 'P', text: 'wrong' }, { type: 'P', text: LONG }, { type: 'P', text: LONG }], { id: 'aaaaaaaaaaaa' }),
    ...apolloState([{ type: 'P', text: `right ${LONG}` }]),
  };
  assert.match(extract('', { state }).blocks[1].html, /^right/);
});

test('Kilitli önizleme işaretlenir; sayfada tamamı varsa DOM kazanır ve kilit kalkar', () => {
  const state = apolloState([{ type: 'P', text: LONG }], { locked: true });
  assert.equal(extract('', { state }).locked, true);

  const full = `<article><h1>Hello</h1>${`<p class="pw-post-body-paragraph">${LONG}</p>`.repeat(4)}</article>`;
  const result = extract(full, { state });
  assert.equal(result.source, 'dom');
  assert.equal(result.locked, false);
  assert.equal(result.author, 'Ada Lovelace');
});

test('DOM: Medium sayfasındaki yazar satırını ve düğmeleri atlar', () => {
  const result = extract(`<article>
    <h1 data-testid="storyTitle" class="pw-post-title">Story</h1>
    <h2 class="pw-subtitle-paragraph">Sub</h2>
    <div class="speechify-ignore ab"><p>Ada</p><p>5 min read</p><button>Follow</button></div>
    <p>Listen</p>
    <figure><picture>
      <source srcset="https://miro.medium.com/v2/resize:fit:640/a.png 640w, https://miro.medium.com/v2/resize:fit:1400/a.png 1400w, https://miro.medium.com/v2/resize:fit:2000/a.png 2000w">
      <img width="700" height="400"></picture><figcaption>Photo by <a href="https://unsplash.com/x">X</a></figcaption></figure>
    <p class="pw-post-body-paragraph ab">${LONG} <strong>Bold</strong> &amp; <em>it</em></p>
    <h1 class="ab">Part</h1>
    <ol><li class="pw-post-body-paragraph">one</li><li class="pw-post-body-paragraph">two</li></ol>
    <pre><span>a = 1<br>b = 2</span></pre>
    <blockquote><p class="pw-post-body-paragraph">q</p></blockquote>
  </article>`);
  assert.deepEqual(result.blocks.map((b) => b.type), ['title', 'h3', 'image', 'p', 'h2', 'ol', 'ol', 'code', 'quote']);
  assert.equal(result.blocks[2].src, 'https://miro.medium.com/v2/resize:fit:1400/a.png');
  assert.equal(result.blocks[2].html, 'Photo by <a id="0">X</a>');
  assert.ok(result.blocks[3].html.endsWith('<b>Bold</b> &amp; <i>it</i>'));
  assert.equal(result.blocks[6].ordinal, 2);
  assert.equal(result.blocks[7].html, 'a = 1\nb = 2');
});

test('DOM: Medium dışındaki bir blog da okunur', () => {
  const result = extract(`<html lang="en-US"><head><meta name="author" content="Bob"><title>T</title></head><body>
    <nav><p>${LONG}</p></nav><main><header><h1>Post</h1></header>
    <div>${LONG}</div><p><img src="/pic.png">text</p><ul><li>a<ul><li>b</li></ul></li></ul>
    <div class="post-comments"><p>first!</p></div></main></body></html>`, { url: 'https://blog.example.com/post' });
  assert.deepEqual(result.blocks.map((b) => b.type), ['title', 'p', 'image', 'p', 'ul', 'ul']);
  assert.equal(result.blocks[2].src, 'https://blog.example.com/pic.png');
  assert.equal(result.lang, 'en');
  assert.equal(result.author, 'Bob');
});

test('Boş sayfa ve doğrulama ekranı ayrı durumlar döndürür', () => {
  assert.equal(extract('<article><p>short</p></article>').status, 'empty');
  assert.equal(extract('<title>Just a moment...</title>').status, 'challenge');
  const blocked = `<h1>Sorry, you have been blocked</h1><h2>Why have I been blocked?</h2><p>${LONG}</p>`;
  assert.equal(extract(`<title>Attention Required! | Cloudflare</title>${blocked}`).status, 'challenge');
  assert.equal(extract(`<div class="cf-error-details-wrapper">${blocked}</div>`).status, 'challenge');
});
