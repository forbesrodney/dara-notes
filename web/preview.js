/* Markdown preview: markdown-it + footnotes, sup/sub, KaTeX math, task lists,
   Foam wikilinks / embeds and Mermaid diagrams. `window.Android` is the native bridge. */
(function () {
  'use strict';
  const stub = {
    resolve: () => '', readNote: () => '', openWikilink() {}, openLink() {}, toggleTask() {}
  };
  // Looked up on each call: the desktop app adds window.Android after the page has loaded.
  const bridge = () => window.Android || stub;
  const IMAGE = /\.(png|jpe?g|gif|svg|webp|bmp|avif)$/i;
  let embedDepth = 0;

  function escapeHtml(s) {
    return s.replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  }
  function repoUrl(path) {
    return '/repo/' + path.split('/').map(encodeURIComponent).join('/');
  }

  // [[target]], [[target|alias]], [[target#section]] and ![[embed]]
  function wikilinks(md) {
    function rule(embed) {
      return function (state, silent) {
        const start = state.pos;
        const open = embed ? '![[' : '[[';
        if (!state.src.startsWith(open, start)) return false;
        const close = state.src.indexOf(']]', start + open.length);
        if (close < 0) return false;
        const inner = state.src.slice(start + open.length, close);
        if (!inner.trim() || inner.includes('\n') || inner.includes('[')) return false;
        if (!silent) {
          const tok = state.push(embed ? 'wikiembed' : 'wikilink', '', 0);
          const pipe = inner.indexOf('|');
          tok.meta = {
            target: (pipe >= 0 ? inner.slice(0, pipe) : inner).trim(),
            alias: pipe >= 0 ? inner.slice(pipe + 1).trim() : null
          };
        }
        state.pos = close + 2;
        return true;
      };
    }
    md.inline.ruler.before('link', 'wikilink', rule(false));
    md.inline.ruler.before('image', 'wikiembed', rule(true));

    md.renderer.rules.wikilink = function (tokens, idx) {
      const { target, alias } = tokens[idx].meta;
      const resolved = target.startsWith('#') ? 'self' : bridge().resolve(target);
      const cls = 'wikilink' + (resolved ? '' : ' missing');
      return '<a class="' + cls + '" href="#" data-target="' + escapeHtml(target) + '">' +
        escapeHtml(alias || target) + '</a>';
    };
    md.renderer.rules.wikiembed = function (tokens, idx, options, env) {
      const { target, alias } = tokens[idx].meta;
      const path = bridge().resolve(target);
      if (path && IMAGE.test(path)) {
        return '<img src="' + repoUrl(path) + '" alt="' + escapeHtml(alias || target) + '">';
      }
      if (!path || embedDepth >= 2) {
        return '<a class="wikilink' + (path ? '' : ' missing') + '" href="#" data-target="' +
          escapeHtml(target) + '">' + escapeHtml(alias || target) + '</a>';
      }
      embedDepth++;
      try {
        const html = md.render(markConflicts(stripFrontMatter(bridge().readNote(path))), { embedded: true });
        return '<div class="embed"><div class="embed-title"><a class="wikilink" href="#" data-target="' +
          escapeHtml(target) + '">' + escapeHtml(target) + '</a></div>' + html + '</div>';
      } finally {
        embedDepth--;
      }
    };
  }

  // - [ ] / - [x] task lists. Each checkbox carries its 0-based source line.
  function taskLists(md) {
    md.core.ruler.after('inline', 'task-lists', function (state) {
      const tokens = state.tokens;
      for (let i = 2; i < tokens.length; i++) {
        const tok = tokens[i];
        if (tok.type !== 'inline' || tokens[i - 1].type !== 'paragraph_open' ||
            tokens[i - 2].type !== 'list_item_open') continue;
        const m = /^\[([ xX])\](?:\s|$)/.exec(tok.content);
        if (!m || !tok.children.length || tok.children[0].type !== 'text') continue;
        const first = tok.children[0];
        first.content = first.content.replace(/^\[[ xX]\]\s?/, '');
        const line = tokens[i - 1].map ? tokens[i - 1].map[0] : -1;
        const box = new state.Token('html_inline', '', 0);
        box.content = '<input type="checkbox" class="task" data-line="' + line + '"' +
          (m[1] !== ' ' ? ' checked' : '') + (state.env.embedded ? ' disabled' : '') + '>';
        tok.children.unshift(box);
        tokens[i - 2].attrJoin('class', 'task-list-item');
      }
    });
  }

  // ```mermaid fences become diagrams.
  function mermaidFences(md) {
    const fallback = md.renderer.rules.fence;
    md.renderer.rules.fence = function (tokens, idx, options, env, self) {
      const tok = tokens[idx];
      if (tok.info.trim().split(/\s+/)[0] === 'mermaid') {
        return '<pre class="mermaid">' + escapeHtml(tok.content) + '</pre>';
      }
      return fallback(tokens, idx, options, env, self);
    };
  }

  // Replace YAML front matter with blank lines so source line numbers stay aligned.
  function stripFrontMatter(src) {
    const m = /^---\r?\n[\s\S]*?\r?\n---[ \t]*(\r?\n|$)/.exec(src);
    if (!m) return src;
    return m[0].replace(/[^\n]/g, '') + src.slice(m[0].length);
  }

  // Merge conflicts a sync left in the note (see Conflicts.kt). Their marker lines would
  // otherwise render as a heading underline, list text and nested quotes. Each complete
  // block's markers become one-line HTML comments carrying the sides' names (so source
  // lines, and the checkboxes' line numbers, stay put); wrapConflicts then turns them into
  // a box with one labeled section per version.
  const MARK = { ours: /^<{7}(?: (.*))?$/, base: /^\|{7}(?: (.*))?$/, split: /^={7}$/, theirs: /^>{7}(?: (.*))?$/ };
  // Keep in step with sideNames in ui/.../ConflictUi.kt.
  // Labels start a line here, so the app's own wording is capitalized; device names are
  // shown as written ("iPhone", not "IPhone").
  function sideNames(ours, theirs) {
    const git = l => !l || l === 'HEAD' || l.startsWith('refs/') || /^[0-9a-f]{7,40}$/.test(l);
    if (git(ours) || git(theirs)) return ['First version', 'Second version'];
    const shown = l => l === 'another device' ? 'Another device' : l; // Conflicts.UNKNOWN_DEVICE
    if (ours.toLowerCase() === theirs.toLowerCase()) return [shown(ours) + ' (first)', shown(theirs) + ' (second)'];
    return [shown(ours), shown(theirs)];
  }
  function markConflicts(src) {
    if (src.indexOf('<<<<<<<') < 0) return src;
    const lines = src.split('\n');
    const bare = i => lines[i].replace(/\r$/, '');
    const comment = (kind, label) => '<!--dara-conflict:' + kind + ':' + encodeURIComponent(label || '') + '-->';
    for (let i = 0; i < lines.length; i++) {
      const open = MARK.ours.exec(bare(i));
      if (!open) continue;
      let base = -1, split = -1, close = -1;
      for (let j = i + 1; j < lines.length; j++) {
        const l = bare(j);
        if (MARK.ours.test(l)) break;
        if (split < 0 && base < 0 && MARK.base.test(l)) base = j;
        else if (split < 0 && MARK.split.test(l)) split = j;
        else if (split >= 0 && MARK.theirs.test(l)) { close = j; break; }
      }
      if (split < 0 || close < 0) continue;
      const names = sideNames((open[1] || '').trim(), (MARK.theirs.exec(bare(close))[1] || '').trim());
      lines[i] = comment('ours', names[0]);
      if (base >= 0) lines[base] = comment('base', 'Before both changes');
      lines[split] = comment('split', names[1]);
      lines[close] = comment('end', '');
      i = close;
    }
    return lines.join('\n');
  }
  function wrapConflicts(root) {
    let box = null, body = null;
    function section(label, extra) {
      const sec = document.createElement('div');
      sec.className = 'conflict-side' + (extra ? ' ' + extra : '');
      const title = document.createElement('div');
      title.className = 'conflict-label';
      title.textContent = label;
      body = document.createElement('div');
      sec.append(title, body);
      box.appendChild(sec);
    }
    Array.from(root.childNodes).forEach(function (n) {
      const m = n.nodeType === Node.COMMENT_NODE && /^dara-conflict:(\w+):(.*)$/.exec(n.data);
      if (m) {
        const label = decodeURIComponent(m[2]);
        if (m[1] === 'ours') {
          box = document.createElement('div');
          box.className = 'conflict';
          const head = document.createElement('div');
          head.className = 'conflict-title';
          head.textContent = 'Merge conflict: two versions of these lines. Edit the note to keep one or both.';
          box.appendChild(head);
          n.replaceWith(box);
          section(label);
        } else {
          if (box && m[1] === 'base') section(label, 'conflict-base');
          else if (box && m[1] === 'split') section(label);
          else if (m[1] === 'end') box = body = null;
          n.remove();
        }
      } else if (body) {
        body.appendChild(n);
      }
    });
  }

  const md = window.markdownit({ html: true, linkify: true })
    .use(window.markdownitFootnote)
    .use(window.markdownitSup)
    .use(window.markdownitSub)
    .use(texmath, { engine: katex, delimiters: ['dollars', 'brackets'], katexOptions: { throwOnError: false } })
    .use(taskLists)
    .use(wikilinks)
    .use(mermaidFences);

  // GitHub-style heading IDs, for #links and tables of contents. Keep in step with Toc.slug
  // and Toc.headings in shared/src/commonMain/kotlin/app/daranotes/core/Toc.kt.
  function slug(text) {
    return text.trim().toLowerCase().replace(/[^\p{L}\p{M}\p{N}\p{Pc} -]/gu, '').replace(/ /g, '-');
  }
  function headingIds(root) {
    const seen = Object.create(null);
    root.querySelectorAll('h1, h2, h3, h4, h5, h6').forEach(h => {
      if (h.closest('.embed')) return; // an embedded note's headings aren't this note's
      const base = slug(h.textContent.replace(/\s+/g, ' '));
      let id = base;
      while (id in seen) {
        seen[base]++;
        id = base + '-' + seen[base];
      }
      seen[id] = 0;
      h.id = id;
    });
  }

  let mermaidTheme = null;
  const content = document.getElementById('content');

  window.render = function (src, baseDir, dark) {
    document.documentElement.classList.toggle('dark', !!dark);
    document.getElementById('base').href = repoUrl(baseDir || '').replace(/\/?$/, '/');
    const y = window.scrollY;
    let html;
    try {
      html = md.render(markConflicts(stripFrontMatter(src || '')), {});
    } catch (e) {
      html = '<pre>' + escapeHtml(String(e && e.stack || e)) + '</pre>';
    }
    content.innerHTML = html.trim() ? html : '<p class="empty">Empty note</p>';
    wrapConflicts(content);
    content.querySelectorAll('.embed').forEach(wrapConflicts); // embedded notes' own conflicts
    headingIds(content);
    window.scrollTo(0, y);
    const nodes = content.querySelectorAll('pre.mermaid');
    if (nodes.length && window.mermaid) {
      const theme = dark ? 'dark' : 'default';
      if (theme !== mermaidTheme) {
        mermaid.initialize({ startOnLoad: false, theme: theme, securityLevel: 'strict' });
        mermaidTheme = theme;
      }
      return mermaid.run({ nodes: nodes, suppressErrors: false }).catch(err => console.error(err));
    }
    return Promise.resolve();
  };

  // For exporting (PDF): the note in a light, printable layout, with links that can't lead
  // anywhere outside the app (wikilinks, links to its own headings) as plain text. Calls
  // the bridge's exported() once diagrams and images are drawn.
  window.renderExport = function (src, baseDir) {
    document.documentElement.classList.add('export');
    Promise.resolve(window.render(src, baseDir, false)).then(function () {
      content.querySelectorAll('a').forEach(function (a) {
        const href = a.getAttribute('href') || '';
        if (a.classList.contains('wikilink') || href.startsWith('#') || href.startsWith('/repo/') || !/^[a-z][a-z0-9+.-]*:/i.test(href)) {
          const span = document.createElement('span');
          span.className = a.className ? 'was-link' : '';
          while (a.firstChild) span.appendChild(a.firstChild);
          a.replaceWith(span);
        }
      });
      const empty = content.querySelector('p.empty');
      if (empty) empty.remove();
      return Promise.all(Array.from(content.querySelectorAll('img')).map(function (img) {
        return img.complete ? null : new Promise(function (done) { img.onload = img.onerror = done; });
      }));
    }).catch(function (e) { console.error(e); }).then(function () {
      const b = bridge();
      if (b.exported) b.exported();
    });
  };

  document.addEventListener('click', function (e) {
    const box = e.target.closest('input.task');
    if (box) {
      e.preventDefault();
      if (!box.disabled) bridge().toggleTask(Number(box.dataset.line));
      return;
    }
    const a = e.target.closest('a');
    if (!a) return;
    e.preventDefault();
    if (a.classList.contains('wikilink')) {
      const t = a.dataset.target;
      if (t.startsWith('#')) scrollToHeading(t.slice(1)); else bridge().openWikilink(t);
      return;
    }
    const href = a.getAttribute('href') || '';
    if (href.startsWith('#')) {
      const el = document.getElementById(decodeURIComponent(href.slice(1)));
      if (el) el.scrollIntoView({ behavior: 'smooth' });
      return;
    }
    bridge().openLink(a.href);
  });

  function scrollToHeading(text) {
    const want = text.trim().toLowerCase();
    const h = Array.from(content.querySelectorAll('h1,h2,h3,h4,h5,h6'))
      .find(el => el.textContent.trim().toLowerCase() === want);
    if (h) h.scrollIntoView({ behavior: 'smooth' });
  }

  if (window.Android && window.Android.ready) window.Android.ready();
})();
