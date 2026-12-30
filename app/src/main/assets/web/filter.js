// Takes things out of a page by reading the site's data before the page does, with CSS for what's left.
// What to remove is in rules.json. Nothing here sends, stores or reports anything.
function bonkFilter(site, groups) {
  const rules = groups.map((name) => site[name]).filter(Boolean);
  const all = (key) => rules.flatMap((rule) => rule[key] || []);

  const clear = new Set(all('clear'));
  const drop = new Set(all('drop'));
  const tests = all('dropWhen').map((rule) => {
    const [path, pattern] = rule.split(' ~ ');
    return { path: path.split('.'), pattern: pattern && new RegExp(pattern) };
  });
  const wrappers = new Set(site.wrappers || []);
  const leave = all('leave').map((pattern) => new RegExp(pattern));

  // Most of what a page parses has nothing to remove, and a quick look at the text says so.
  const names = [...clear, ...drop, ...tests.map(({ path }) => path[path.length - 1])];
  const mentions = names.length ? new RegExp(`"(?:${names.join('|')})\\\\*"`) : null;

  const has = (item, { path, pattern }) => {
    for (const key of path) {
      if (item === null || typeof item !== 'object') return false;
      item = item[key];
    }
    if (pattern) return typeof item === 'string' && pattern.test(item);
    return item !== null && item !== undefined && item !== false;
  };

  const UNWANTED = 1;
  const EMPTIED = 2;

  // Cleans a value in place. Says so when the value itself should go, because it is unwanted or has nothing left.
  function goes(value) {
    if (value === null || typeof value !== 'object') return 0;
    if (Array.isArray(value)) {
      const kept = value.filter((item) => !goes(item));
      if (kept.length === value.length) return 0;
      value.splice(0, value.length, ...kept);
      return kept.length ? 0 : EMPTIED;
    }
    if (tests.some((test) => has(value, test))) return UNWANTED;
    for (const key of Object.keys(value)) {
      if (drop.has(key)) return UNWANTED;
      if (clear.has(key)) {
        delete value[key];
        continue;
      }
      const why = goes(value[key]);
      if (why && wrappers.has(key)) return why;
      // Pages expect their main lists to be there, even with nothing in them.
      if (why === UNWANTED) delete value[key];
    }
    return 0;
  }

  const clean = (value) => {
    try {
      goes(value);
    } catch (e) {
      // A page with an ad in it is better than a broken page.
    }
    return value;
  };

  if (mentions) {
    const parse = JSON.parse;
    JSON.parse = function (text, reviver) {
      const value = parse.call(this, text, reviver);
      return typeof text === 'string' && mentions.test(text) ? clean(value) : value;
    };
    Response.prototype.json = function () {
      return this.text().then((text) => JSON.parse(text));
    };
    const response = Object.getOwnPropertyDescriptor(XMLHttpRequest.prototype, 'response');
    const cleaned = new WeakSet();
    Object.defineProperty(XMLHttpRequest.prototype, 'response', {
      ...response,
      get() {
        const value = response.get.call(this);
        if (this.responseType === 'json' && value && !cleaned.has(value)) {
          cleaned.add(value);
          clean(value);
        }
        return value;
      },
    });
    // Data the page sets directly in a script, without parsing it.
    for (const name of site.globals || []) {
      let value;
      Object.defineProperty(window, name, {
        configurable: true,
        enumerable: true,
        get: () => value,
        set: (next) => { value = clean(next); },
      });
    }
  }

  const sheet = new CSSStyleSheet();
  for (const selector of all('hide')) {
    try {
      sheet.insertRule(`${selector} { display: none !important; }`);
    } catch (e) {
      // One selector this web view doesn't know shouldn't cost the others.
    }
  }
  document.adoptedStyleSheets = [...document.adoptedStyleSheets, sheet];

  // These sites move between pages without loading them, so an address has to be checked on every move.
  if (leave.length && window === window.top) {
    const check = () => {
      if (leave.some((pattern) => pattern.test(location.pathname))) location.replace('/');
    };
    for (const name of ['pushState', 'replaceState']) {
      const move = history[name];
      history[name] = function (...args) {
        const result = move.apply(this, args);
        check();
        return result;
      };
    }
    window.addEventListener('popstate', check);
    check();
  }
}
