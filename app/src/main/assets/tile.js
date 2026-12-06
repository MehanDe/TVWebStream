(function () {
  if (window.__tvNav) return;

  // Selectors for real interactive elements
  var SEL = 'a[href],button,input:not([type=hidden]):not([type=range]),select,textarea,summary,' +
            '[tabindex]:not([tabindex="-1"]),[role=button],[role=link],[role=tab],' +
            '[role=menuitem],[role=option],[role=checkbox],[role=switch],[onclick]';

  var STRONG = /^(A|BUTTON|INPUT|SELECT|TEXTAREA|SUMMARY)$/;
  var cur = null;
  var ring = null;
  var stamp = 0;
  var shown = false;
  var hideTimer = null;
  var dirty = true;
  var ptrCache = null;
  var ptrTime = 0;
  var ptrRoot = null;

  // Same hide timing as original (~3.5 s)
  var HIDE_MS = 3500;

  // Force instant scrolling (no smooth animation lag)
  try {
    var st = document.createElement('style');
    st.textContent = 'html,body,*{scroll-behavior:auto !important}';
    (document.head || document.documentElement).appendChild(st);
  } catch (e) {}

  function arm() {
    if (hideTimer) clearTimeout(hideTimer);
    hideTimer = setTimeout(function () {
      shown = false;
      if (ring) ring.style.display = 'none';
    }, HIDE_MS);
  }

  function rootEl() {
    return document.fullscreenElement || document.webkitFullscreenElement || document;
  }

  function hostEl() {
    return document.fullscreenElement || document.webkitFullscreenElement ||
           document.body || document.documentElement;
  }

  function ensureRing() {
    if (!ring) {
      ring = document.createElement('div');
      ring.id = '__tv_ring';
      // Slightly stronger but still clean look
      ring.style.cssText =
        'position:fixed;z-index:2147483647;pointer-events:none;' +
        'border:4px solid #FFD400;border-radius:10px;box-sizing:border-box;display:none;' +
        'box-shadow:0 0 0 2px rgba(0,0,0,.9),0 0 16px 3px rgba(255,212,0,.55);' +
        'transition:none;';
    }
    var h = hostEl();
    if (ring.parentNode !== h) h.appendChild(ring);
    return ring;
  }

  function drawRing() {
    if (!cur) return;
    var rg = ensureRing();
    if (!shown || !cur.isConnected) {
      rg.style.display = 'none';
      return;
    }
    var r = cur.getBoundingClientRect();
    if (r.width === 0 && r.height === 0) {
      rg.style.display = 'none';
      return;
    }
    rg.style.display = 'block';
    rg.style.left = (r.left - 5) + 'px';
    rg.style.top = (r.top - 5) + 'px';
    rg.style.width = (r.width + 10) + 'px';
    rg.style.height = (r.height + 10) + 'px';
  }

  function inView(r) {
    // Allow a little margin so elements near the edge still count
    return !(r.bottom < -20 || r.right < -20 ||
             r.top > window.innerHeight + 20 || r.left > window.innerWidth + 20);
  }

  function hit(el, r) {
    var x = Math.min(Math.max((r.left + r.right) / 2, 1), window.innerWidth - 1);
    var y = Math.min(Math.max((r.top + r.bottom) / 2, 1), window.innerHeight - 1);
    x = Math.min(Math.max(x, r.left + 1), r.right - 1);
    y = Math.min(Math.max(y, r.top + 1), r.bottom - 1);
    var t = document.elementFromPoint(x, y);
    return !!t && (t === el || el.contains(t) || t.contains(el));
  }

  function usable(el, r) {
    if (r.width < 6 || r.height < 6 || !inView(r)) return false;
    if (el.disabled || el.id === '__tv_ring') return false;

    var cs = getComputedStyle(el);
    if (cs.visibility === 'hidden' || cs.display === 'none' || cs.pointerEvents === 'none') return false;
    if (parseFloat(cs.opacity) < 0.05) return false;

    // Ignore huge full-page wrappers
    if (!STRONG.test(el.tagName) &&
        r.width > window.innerWidth * 0.88 &&
        r.height > window.innerHeight * 0.88) return false;

    // Ignore very thin full-width bars (often seek bars)
    if (r.width > window.innerWidth * 0.7 && r.height < 28) return false;

    return true;
  }

  function gather() {
    stamp++;
    var out = [], r0 = rootEl(), i, el, r, list;

    // 1. Real interactive elements
    list = r0.querySelectorAll(SEL);
    for (i = 0; i < list.length; i++) {
      el = list[i];
      r = el.getBoundingClientRect();
      if (!usable(el, r) || !hit(el, r)) continue;
      el.__tvS = stamp;
      out.push({ el: el, r: r });
    }

    // 2. Elements with cursor:pointer (cached)
    var now = Date.now();
    var base = (r0 === document) ? document : r0;

    if (!dirty && ptrCache && ptrRoot === base && now - ptrTime < 2200) {
      for (i = 0; i < ptrCache.length; i++) {
        el = ptrCache[i];
        if (!el.isConnected || el.__tvS === stamp) continue;
        r = el.getBoundingClientRect();
        if (!usable(el, r) || !hit(el, r)) continue;
        el.__tvS = stamp;
        out.push({ el: el, r: r });
      }
    } else {
      ptrCache = [];
      ptrRoot = base;
      ptrTime = now;
      dirty = false;

      list = r0.querySelectorAll('div,span,li,img,svg,i,label,p,section,article,figure,h1,h2,h3,h4');
      var n = Math.min(list.length, 4500);
      for (i = 0; i < n; i++) {
        el = list[i];
        if (el.__tvS === stamp) continue;
        r = el.getBoundingClientRect();
        if (r.width < 10 || r.height < 10 || !inView(r)) continue;

        var cs = getComputedStyle(el);
        if (cs.cursor !== 'pointer') continue;

        // Prefer the outermost pointer element
        var p = el.parentElement;
        if (p && getComputedStyle(p).cursor === 'pointer') continue;

        ptrCache.push(el);
        if (!usable(el, r) || !hit(el, r)) continue;
        el.__tvS = stamp;
        out.push({ el: el, r: r });
      }
    }

    // Remove nested duplicates (keep the more specific / smaller one when possible)
    var cleaned = [];
    for (i = 0; i < out.length; i++) {
      var keep = true;
      for (var j = 0; j < out.length; j++) {
        if (i === j) continue;
        if (out[i].el.contains(out[j].el) && out[i].el !== out[j].el) {
          // Prefer the inner element if it is reasonably sized
          if (out[j].r.width * out[j].r.height > 80) {
            keep = false;
            break;
          }
        }
      }
      if (keep) cleaned.push(out[i]);
    }
    return cleaned;
  }

  function center(r) {
    return { x: (r.left + r.right) / 2, y: (r.top + r.bottom) / 2 };
  }

  // Improved direction picking – more weight on primary axis, less on secondary
  function pick(dir, from, cands) {
    var best = null, bestScore = Infinity;
    var fr = from.r, fc = center(fr);

    for (var i = 0; i < cands.length; i++) {
      var c = cands[i];
      if (c.el === from.el || c.el.contains(from.el) || from.el.contains(c.el)) continue;

      var cc = center(c.r);
      var prim, sec;

      if (dir === 'right') {
        if (cc.x <= fc.x + 4) continue;
        prim = Math.max(0, c.r.left - fr.right);
        sec = Math.abs(cc.y - fc.y);
      } else if (dir === 'left') {
        if (cc.x >= fc.x - 4) continue;
        prim = Math.max(0, fr.left - c.r.right);
        sec = Math.abs(cc.y - fc.y);
      } else if (dir === 'down') {
        if (cc.y <= fc.y + 4) continue;
        prim = Math.max(0, c.r.top - fr.bottom);
        sec = Math.abs(cc.x - fc.x);
      } else { // up
        if (cc.y >= fc.y - 4) continue;
        prim = Math.max(0, fr.top - c.r.bottom);
        sec = Math.abs(cc.x - fc.x);
      }

      // Strong preference for the main direction, lighter penalty for side offset
      var score = prim * 1.0 + sec * 1.6;

      // Small bonus if the element is roughly aligned
      if (sec < 40) score *= 0.85;

      if (score < bestScore) {
        bestScore = score;
        best = c;
      }
    }
    return best;
  }

  function wake(el) {
    try {
      var r = el.getBoundingClientRect();
      var o = {
        bubbles: true,
        cancelable: true,
        view: window,
        clientX: r.left + r.width / 2,
        clientY: r.top + r.height / 2
      };
      el.dispatchEvent(new MouseEvent('mouseover', o));
      el.dispatchEvent(new MouseEvent('mousemove', o));
    } catch (e) {}
  }

  function setCur(el) {
    cur = el;
    try { if (el.focus) el.focus({ preventScroll: true }); } catch (e) {}
    try { el.scrollIntoView({ block: 'nearest', inline: 'nearest' }); } catch (e) {}
    wake(el);
    shown = true;
    drawRing();
    arm();
  }

  function canScroll(e, dx, dy) {
    var cs = getComputedStyle(e);
    if (dy > 0 && /(auto|scroll)/.test(cs.overflowY) && e.scrollTop + e.clientHeight < e.scrollHeight - 2) return true;
    if (dy < 0 && /(auto|scroll)/.test(cs.overflowY) && e.scrollTop > 0) return true;
    if (dx > 0 && /(auto|scroll)/.test(cs.overflowX) && e.scrollLeft + e.clientWidth < e.scrollWidth - 2) return true;
    if (dx < 0 && /(auto|scroll)/.test(cs.overflowX) && e.scrollLeft > 0) return true;
    return false;
  }

  function doScroll(target, dx, dy) {
    try { target.scrollBy({ left: dx, top: dy, behavior: 'instant' }); }
    catch (e) { target.scrollBy(dx, dy); }
  }

  function scrollDir(el, dir) {
    var e = el, dx, dy;
    while (e && e !== document.documentElement) {
      dx = 0; dy = 0;
      if (dir === 'down') dy = Math.round(e.clientHeight * 0.75);
      else if (dir === 'up') dy = -Math.round(e.clientHeight * 0.75);
      else if (dir === 'right') dx = Math.round(e.clientWidth * 0.75);
      else dx = -Math.round(e.clientWidth * 0.75);

      if (canScroll(e, dx, dy)) {
        doScroll(e, dx, dy);
        return true;
      }
      e = e.parentElement;
    }

    // Fallback to window scroll
    dx = 0; dy = 0;
    if (dir === 'down') dy = Math.round(window.innerHeight * 0.75);
    else if (dir === 'up') dy = -Math.round(window.innerHeight * 0.75);
    else if (dir === 'right') dx = Math.round(window.innerWidth * 0.75);
    else dx = -Math.round(window.innerWidth * 0.75);

    var de = document.scrollingElement || document.documentElement;
    var can = (dy > 0 && window.pageYOffset + window.innerHeight < de.scrollHeight - 2) ||
              (dy < 0 && window.pageYOffset > 0) ||
              (dx > 0 && window.pageXOffset + window.innerWidth < de.scrollWidth - 2) ||
              (dx < 0 && window.pageXOffset > 0);

    if (can) {
      doScroll(window, dx, dy);
      return true;
    }
    return false;
  }

  function nearestToCenter(cands) {
    var best = null, bd = Infinity;
    var mx = window.innerWidth / 2, my = window.innerHeight / 2;
    for (var i = 0; i < cands.length; i++) {
      var c = cands[i];
      var cc = center(c.r);
      var d = Math.abs(cc.x - mx) + Math.abs(cc.y - my);
      // Prefer elements that are currently on screen
      if (cc.y < 0 || cc.y > window.innerHeight) d += 4000;
      if (d < bd) { bd = d; best = c; }
    }
    return best;
  }

  // Main entry called from Java
  window.__tvNav = function (dir, nativeW) {
    if (cur && !cur.isConnected) cur = null;

    // First press after hide → just reveal the current highlight again
    if (cur && !shown) {
      shown = true;
      wake(cur);
      drawRing();
      arm();
      return 'reveal';
    }

    var cands = gather();
    var nxt;

    if (!cur || dir === 'start') {
      if (cur) {
        drawRing();
        arm();
        return 'ring';
      }
      nxt = nearestToCenter(cands);
      if (nxt) {
        setCur(nxt.el);
        return 'start';
      }
      if (dir !== 'start') scrollDir(document.body, dir);
      return 'none';
    }

    var from = { el: cur, r: cur.getBoundingClientRect() };
    nxt = pick(dir, from, cands);

    if (nxt) {
      setCur(nxt.el);
      return 'move';
    }

    // No candidate in that direction → try scrolling, then re-pick
    if (scrollDir(cur, dir)) {
      // small delay is handled by Java side busy flag; here we re-gather immediately
      cands = gather();
      from = { el: cur, r: cur.getBoundingClientRect() };
      nxt = pick(dir, from, cands);
      if (nxt) setCur(nxt.el);
      else drawRing();
      return 'scroll';
    }

    wake(cur);
    return 'edge';
  };

  // Returns [x, y] in app coordinates for the current highlighted element
  window.__tvSel = function (nativeW) {
    if (!cur || !cur.isConnected || !shown) return null;
    arm();
    var r = cur.getBoundingClientRect();
    var k = nativeW / window.innerWidth;
    var x = Math.min(Math.max((r.left + r.right) / 2, 1), window.innerWidth - 1);
    var y = Math.min(Math.max((r.top + r.bottom) / 2, 1), window.innerHeight - 1);
    x = Math.min(Math.max(x, r.left + 1), r.right - 1);
    y = Math.min(Math.max(y, r.top + 1), r.bottom - 1);
    return [x * k, y * k];
  };

  window.__tvPage = function (dir) {
    var el = (cur && cur.isConnected) ? cur : null;
    if (!el) {
      var c = nearestToCenter(gather());
      el = c ? c.el : document.body;
    }
    scrollDir(el, dir);
    return 'page';
  };

  window.__tvOff = function () {
    cur = null;
    shown = false;
    if (ring) ring.style.display = 'none';
  };

  window.addEventListener('scroll', function () {
    dirty = true;
    if (shown) drawRing();
  }, true);

  window.addEventListener('resize', function () {
    dirty = true;
    if (shown) drawRing();
  });

  // Keep ring in sync if the page moves elements
  setInterval(function () {
    if (shown) drawRing();
  }, 500);
})();
