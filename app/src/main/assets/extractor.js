/*
 * Açık sayfadaki makaleyi sade bir blok listesine çevirir. WebView içinde çalıştırılır ve JSON metni döndürür.
 *
 * İki kaynak denenir, daha çok metin veren kazanır:
 *   1. Medium'un sayfaya gömdüğü window.__APOLLO_STATE__ verisi (temiz ve tam biçimli)
 *   2. Sayfanın DOM'u (oturum açıkken sonradan yüklenen metin ve Medium dışındaki siteler için)
 *
 * Satır içi biçim yalnızca şu etiketlerle taşınır: <b> <i> <code> <br> <a id="n">; n, bloğun "links" listesindeki sıradır.
 */
(function () {
  'use strict';

  var MIN_TEXT = 200;

  function esc(s) {
    return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  }

  function cleanUrl(href) {
    try {
      var u = new URL(href, location.href);
      if (u.protocol !== 'http:' && u.protocol !== 'https:') return null;
      if (/^post_page|^rss|^user_profile|^---/.test(u.searchParams.get('source') || '')) u.searchParams.delete('source');
      return u.href;
    } catch (e) {
      return null;
    }
  }

  function textLength(blocks) {
    return blocks.reduce(function (n, b) { return n + (b.html || '').replace(/<[^>]+>/g, '').length; }, 0);
  }

  // ---------------------------------------------------------------- Apollo

  var MARK_TAGS = { STRONG: 'b', EM: 'i', CODE: 'code', A: 'a' };

  function renderMarkups(text, markups, links) {
    var marks = [];
    markups.forEach(function (m) {
      var tag = m && MARK_TAGS[m.type];
      var start = Math.max(0, m && m.start || 0);
      var end = Math.min(text.length, m && m.end || 0);
      if (!tag || end <= start) return;
      var open = '<' + tag + '>';
      if (tag === 'a') {
        var href = m.href || (m.anchorType === 'USER' && m.userId ? 'https://medium.com/u/' + m.userId : null);
        var url = href && cleanUrl(href);
        if (!url) return;
        open = '<a id="' + links.length + '">';
        links.push(url);
      }
      marks.push({ start: start, end: end, open: open, close: '</' + tag + '>' });
    });

    var cuts = { 0: 1 };
    cuts[text.length] = 1;
    marks.forEach(function (m) { cuts[m.start] = 1; cuts[m.end] = 1; });
    var points = Object.keys(cuts).map(Number).sort(function (a, b) { return a - b; });

    var out = '', stack = [];
    points.forEach(function (at, i) {
      // Biten etiketi kapatmak için üstündekiler de kapanıp yeniden açılır; böylece iç içelik bozulmaz.
      var first = stack.findIndex(function (m) { return m.end === at; });
      if (first >= 0) {
        var popped = stack.splice(first);
        popped.slice().reverse().forEach(function (m) { out += m.close; });
        popped.forEach(function (m) { if (m.end > at) { stack.push(m); out += m.open; } });
      }
      marks.filter(function (m) { return m.start === at; })
        .sort(function (a, b) { return b.end - a.end; })
        .forEach(function (m) { stack.push(m); out += m.open; });
      if (i + 1 < points.length) out += esc(text.slice(at, points[i + 1])).replace(/\n/g, '<br>');
    });
    return out;
  }

  function fromApollo(state) {
    if (!state) return null;
    var deref = function (v) { return v && v.__ref ? state[v.__ref] : v; };

    var best = null;
    Object.keys(state).forEach(function (key) {
      if (key.indexOf('Post:') !== 0) return;
      var post = state[key];
      Object.keys(post).forEach(function (field) {
        if (field.indexOf('content') !== 0) return;
        var content = deref(post[field]);
        var model = content && deref(content.bodyModel);
        var paragraphs = model && model.paragraphs;
        if (!paragraphs || !paragraphs.length) return;
        var inUrl = post.id && location.href.indexOf(post.id) >= 0;
        var score = paragraphs.length + (inUrl ? 1e6 : 0);
        if (!best || score > best.score) {
          best = { score: score, post: post, content: content, paragraphs: paragraphs.map(deref).filter(Boolean) };
        }
      });
    });
    if (!best) return null;

    var post = best.post, blocks = [], ordinal = 0;
    best.paragraphs.forEach(function (p) {
      var links = [];
      var text = p.text || '';
      var html = renderMarkups(text, (p.markups || []).map(deref).filter(Boolean), links);
      var block = { type: 'p', html: html, links: links };
      ordinal = p.type === 'OLI' ? ordinal + 1 : 0;

      switch (p.type) {
        case 'H2': case 'H3': block.type = 'h2'; break;
        case 'H4': block.type = 'h3'; break;
        case 'BQ': case 'PQ': block.type = 'quote'; break;
        case 'ULI': block.type = 'ul'; break;
        case 'OLI': block.type = 'ol'; block.ordinal = ordinal; break;
        case 'PRE': block = { type: 'code', html: esc(text) }; break;
        case 'IMG': {
          var meta = deref(p.metadata) || {};
          var id = meta.id || (p.metadata && p.metadata.__ref || '').replace('ImageMetadata:', '');
          if (!id) return;
          block.type = 'image';
          block.src = 'https://miro.medium.com/v2/resize:fit:1400/' + id;
          block.width = meta.originalWidth || 0;
          block.height = meta.originalHeight || 0;
          break;
        }
        case 'IFRAME': {
          var media = deref(deref(p.iframe || {}).mediaResource) || {};
          var src = cleanUrl(media.href || media.iframeSrc || (media.id ? 'https://medium.com/media/' + media.id : ''));
          if (!src || !(media.href || media.iframeSrc || media.id)) return;
          block = { type: 'embed', html: esc(media.title || ''), src: src };
          break;
        }
        case 'MIXTAPE_EMBED': {
          var mix = deref(p.mixtapeMetadata) || {};
          var target = cleanUrl(mix.href || links[0] || '');
          if (!(mix.href || links[0]) || !target) return;
          // Kartın ilk satırı başlıktır; kalanı alt yazı ve site adıdır.
          block = { type: 'embed', html: esc(text.split('\n')[0]), src: target };
          break;
        }
      }
      if (block.html || block.src) blocks.push(block);
    });

    var plain = function (b) { return b.html.replace(/<[^>]+>/g, '').trim(); };
    var title = post.title || document.title;
    var head = blocks.slice(0, 3).findIndex(function (b) {
      return b.type === 'h2' && plain(b).slice(0, 40) === esc(title).trim().slice(0, 40);
    });
    if (head >= 0) blocks[head].type = 'title';
    else blocks.unshift({ type: 'title', html: esc(title), links: [] });

    var creator = deref(post.creator) || {};
    return {
      source: 'apollo',
      id: post.id || null,
      author: creator.name || null,
      lang: post.detectedLanguage || null,
      minutes: Math.round(post.readingTime || 0),
      locked: !!best.content.isLockedPreviewOnly,
      blocks: blocks
    };
  }

  // ------------------------------------------------------------------- DOM

  var SKIP = /^(SCRIPT|STYLE|NOSCRIPT|TEMPLATE|NAV|FOOTER|ASIDE|FORM|BUTTON|SVG|INPUT|SELECT|TEXTAREA|DIALOG)$/;
  var JUNK = /(^|[\s_-])(speechify-ignore|comments?|related|sharedaddy|newsletter|sidebar|cookies?|social|breadcrumbs?|screen-reader-text)([\s_-]|$)/i;
  var BLOCKS = 'p,h1,h2,h3,h4,h5,h6,ul,ol,pre,blockquote,figure,table,div,section,article,iframe';

  function skipped(el) {
    return SKIP.test(el.tagName.toUpperCase()) ||
      el.getAttribute('aria-hidden') === 'true' || el.hidden ||
      JUNK.test((el.getAttribute('class') || '') + ' ' + (el.id || ''));
  }

  function inline(node, links) {
    var out = '';
    node.childNodes.forEach(function (n) {
      if (n.nodeType === 3) { out += esc(n.nodeValue.replace(/\s+/g, ' ')); return; }
      if (n.nodeType !== 1 || skipped(n) || /^(UL|OL|PRE|IMG|PICTURE|FIGURE)$/.test(n.tagName)) return;
      if (n.tagName === 'BR') { out += '<br>'; return; }
      var tag = { B: 'b', STRONG: 'b', I: 'i', EM: 'i', CODE: 'code', KBD: 'code', SAMP: 'code' }[n.tagName];
      var url = n.tagName === 'A' && n.getAttribute('href') && cleanUrl(n.getAttribute('href'));
      if (url) links.push(url);
      var id = links.length - 1;
      var inner = inline(n, links);
      if (!inner.trim()) { out += inner; return; }
      if (url) out += '<a id="' + id + '">' + inner + '</a>';
      else out += tag ? '<' + tag + '>' + inner + '</' + tag + '>' : inner;
    });
    return out;
  }

  function imageOf(el) {
    var img = el.tagName === 'IMG' ? el : el.querySelector('img');
    var best = null, bestWidth = 0;
    var sets = Array.prototype.slice.call(el.querySelectorAll('source')).concat(img ? [img] : []);
    sets.forEach(function (s) {
      (s.getAttribute('srcset') || '').split(/,\s+/).forEach(function (part) {
        var m = part.trim().match(/^(\S+)\s+(\d+)w$/);
        if (m && +m[2] <= 1400 && +m[2] > bestWidth) { best = m[1]; bestWidth = +m[2]; }
      });
    });
    var width = img && +img.getAttribute('width') || 0, height = img && +img.getAttribute('height') || 0;
    if (width && height && Math.max(width, height) < 100) return null;
    var src = best || img && (img.getAttribute('src') || img.getAttribute('data-src') || img.getAttribute('data-lazy-src'));
    src = src && cleanUrl(src);
    return src ? { type: 'image', src: src, width: width, height: height, html: '', links: [] } : null;
  }

  function fromDom() {
    var root = document.querySelector('article') || document.querySelector('main,[role=main]') || document.body;
    if (!root) return null;
    var medium = !!root.querySelector('.pw-post-body-paragraph');
    var blocks = [], hasTitle = false;

    function push(type, el, extra) {
      var links = [];
      var html = inline(el, links).trim();
      if (!html.replace(/<[^>]+>/g, '').trim()) return;
      var block = { type: type, html: html, links: links };
      for (var k in extra) block[k] = extra[k];
      blocks.push(block);
    }

    function list(el, ordered) {
      var n = +el.getAttribute('start') || 1;
      Array.prototype.forEach.call(el.children, function (li) {
        if (li.tagName !== 'LI' || skipped(li)) return;
        push(ordered ? 'ol' : 'ul', li, ordered ? { ordinal: n++ } : null);
        Array.prototype.forEach.call(li.children, function (c) {
          if (/^(UL|OL|PRE|FIGURE)$/.test(c.tagName)) visit(c);
        });
      });
    }

    function figure(el) {
      var pre = el.querySelector('pre'), frame = el.querySelector('iframe');
      if (pre) return visit(pre);
      if (frame) return visit(frame);
      var image = imageOf(el);
      if (!image) return;
      var caption = el.querySelector('figcaption');
      if (caption) image.html = inline(caption, image.links).trim();
      blocks.push(image);
    }

    function visit(el) {
      if (skipped(el)) return;
      var tag = el.tagName;
      switch (tag) {
        case 'H1':
          push(hasTitle ? 'h2' : 'title', el);
          hasTitle = true;
          return;
        case 'H2': push(medium ? 'h3' : 'h2', el); return;
        case 'H3': case 'H4': case 'H5': case 'H6': push('h3', el); return;
        case 'UL': list(el, false); return;
        case 'OL': list(el, true); return;
        case 'FIGURE': figure(el); return;
        case 'IMG': case 'PICTURE': {
          var image = imageOf(el);
          if (image) blocks.push(image);
          return;
        }
        case 'IFRAME': {
          var src = el.getAttribute('src') && cleanUrl(el.getAttribute('src'));
          if (src) blocks.push({ type: 'embed', html: esc(el.getAttribute('title') || ''), src: src });
          return;
        }
        case 'PRE': {
          var copy = el.cloneNode(true);
          copy.querySelectorAll('br').forEach(function (br) { br.replaceWith('\n'); });
          var code = copy.textContent.replace(/\s+$/, '');
          if (code) blocks.push({ type: 'code', html: esc(code) });
          return;
        }
        case 'BLOCKQUOTE': {
          var parts = el.querySelectorAll('p');
          if (parts.length) parts.forEach(function (p) { push('quote', p); }); else push('quote', el);
          return;
        }
        case 'P':
          if (medium && !el.classList.contains('pw-post-body-paragraph')) return;
          el.querySelectorAll('img').forEach(function (i) { var b = imageOf(i); if (b) blocks.push(b); });
          push('p', el);
          return;
      }
      // Bazı siteler paragrafları <p> yerine yalın <div> içine yazar.
      if (!medium && !el.querySelector(BLOCKS) && el.textContent.trim().length > 80) { push('p', el); return; }
      Array.prototype.forEach.call(el.children, visit);
    }

    visit(root);
    if (!blocks.length) return null;
    var meta = function (q) { var m = document.querySelector(q); return m && m.getAttribute('content') || null; };
    if (!hasTitle) {
      blocks.unshift({ type: 'title', html: esc(meta('meta[property="og:title"]') || document.title || ''), links: [] });
    }
    return {
      source: 'dom',
      id: null,
      author: meta('meta[name=author]'),
      lang: medium ? null : (document.documentElement.lang || '').slice(0, 2).toLowerCase() || null,
      minutes: 0,
      locked: false,
      blocks: blocks
    };
  }

  // ---------------------------------------------------------------- Sonuç

  function run() {
    // Cloudflare'in doğrulama ve engel sayfaları da makale sayılacak kadar uzun metin içerir.
    if (document.querySelector('#challenge-form,#challenge-running,#cf-challenge-running,#cf-error-details,.cf-error-details-wrapper,script[src*="challenge-platform"][src*="orchestrate"]') ||
        /^(Just a moment|Bir dakika lütfen|Attention Required! \| Cloudflare)/.test(document.title)) {
      return { status: 'challenge' };
    }
    var apollo = null, dom = null;
    try { apollo = fromApollo(window.__APOLLO_STATE__); } catch (e) { /* biçim değiştiyse DOM yeterli */ }
    try { dom = fromDom(); } catch (e) { /* Apollo yeterli olabilir */ }

    var a = apollo ? textLength(apollo.blocks) : 0, d = dom ? textLength(dom.blocks) : 0;
    var best = apollo && a >= d * 0.85 ? apollo : dom;
    if (!best || Math.max(a, d) < MIN_TEXT) return { status: 'empty' };
    if (best === dom && apollo) {
      best.id = apollo.id;
      best.author = apollo.author || best.author;
      best.lang = apollo.lang;
      best.minutes = apollo.minutes;
      // Gömülü veri önizleme olsa da sayfadaki metin belirgin biçimde uzunsa makalenin tamamı yüklenmiştir.
      best.locked = apollo.locked && d < a * 1.5;
    }
    best.status = 'ok';
    best.url = location.href.split('#')[0];
    return best;
  }

  return JSON.stringify(run());
})();
