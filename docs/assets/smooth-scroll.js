// Lenis-matched smooth scrolling (calibrated to heyprosby.com's Lenis v1.3.30 feel):
// - lerp: 0.09 -> exponential factor 1 - exp(-60 * 0.09 * dt) = 1 - exp(-5.4 * dt)
// - wheelMultiplier: 0.9
// - snap threshold: 0.05px (sub-pixel precision, no stair-step jitter)
// - anchor links: 1.2s ease-out-expo honoring CSS scroll-padding-top
// - native touch/keyboard scroll preserved; disabled for prefers-reduced-motion: reduce.
(function () {
  var root = document.documentElement;
  var reduceQuery = window.matchMedia ? window.matchMedia('(prefers-reduced-motion: reduce)') : null;
  var LERP = 0.09;
  var EXP_FACTOR = 60 * LERP; // 5.4
  var WHEEL_MULTIPLIER = 0.9;
  var SNAP_EPSILON = 0.05;
  var ANCHOR_DURATION_MS = 1200;
  var LINE_PX = 100 / 3; // ~33.3px per line notch (matches Chromium default)

  var current = 0;
  var target = 0;
  var rafId = 0;
  var lastTs = 0;
  var anchorAnim = null;
  var prevScrollBehavior = '';
  var behaviorLocked = false;

  function disabled() {
    return !!(reduceQuery && reduceQuery.matches);
  }

  function scrollY() {
    return window.pageYOffset || root.scrollTop || document.body.scrollTop || 0;
  }

  function maxScroll() {
    var se = document.scrollingElement || root;
    return Math.max(0, se.scrollHeight - window.innerHeight);
  }

  function clamp(v, lo, hi) {
    return Math.min(hi, Math.max(lo, v));
  }

  function easeOutExpo(t) {
    return t >= 1 ? 1 : Math.min(1, 1.001 - Math.pow(2, -10 * t));
  }

  function lockBehavior(on) {
    if (on && !behaviorLocked) {
      prevScrollBehavior = root.style.scrollBehavior;
      root.style.scrollBehavior = 'auto';
      behaviorLocked = true;
    } else if (!on && behaviorLocked) {
      root.style.scrollBehavior = prevScrollBehavior;
      behaviorLocked = false;
    }
  }

  function setScrollTop(y) {
    window.scrollTo({ top: y, behavior: 'instant' });
  }

  function hasScrollableAncestor(el, deltaY) {
    var node = el;
    while (node && node !== document.body && node !== root) {
      if (node.nodeType === 1) {
        var oy = window.getComputedStyle(node).overflowY;
        if ((oy === 'auto' || oy === 'scroll') && node.scrollHeight > node.clientHeight + 1) {
          if (deltaY > 0 && node.scrollTop + node.clientHeight < node.scrollHeight - 1) return true;
          if (deltaY < 0 && node.scrollTop > 0) return true;
        }
      }
      node = node.parentNode;
    }
    return false;
  }

  function stop() {
    if (rafId) {
      cancelAnimationFrame(rafId);
      rafId = 0;
    }
    anchorAnim = null;
    lastTs = 0;
    lockBehavior(false);
    current = target = scrollY();
  }

  function tick(ts) {
    if (!rafId) return;

    if (anchorAnim) {
      var elapsed = ts - anchorAnim.startTs;
      var t = clamp(elapsed / anchorAnim.duration, 0, 1);
      var eased = easeOutExpo(t);
      var y = anchorAnim.from + (anchorAnim.to - anchorAnim.from) * eased;
      setScrollTop(y);
      current = target = y;
      if (t >= 1) {
        setScrollTop(anchorAnim.to);
        current = target = anchorAnim.to;
        anchorAnim = null;
        rafId = 0;
        lastTs = 0;
        lockBehavior(false);
        return;
      }
      rafId = requestAnimationFrame(tick);
      return;
    }

    var dt = lastTs ? Math.min((ts - lastTs) / 1000, 0.05) : 1 / 60;
    lastTs = ts;
    target = clamp(target, 0, maxScroll());

    var diff = target - current;
    if (Math.abs(diff) < SNAP_EPSILON) {
      setScrollTop(target);
      current = target;
      rafId = 0;
      lastTs = 0;
      lockBehavior(false);
      return;
    }

    current += diff * (1 - Math.exp(-EXP_FACTOR * dt));
    setScrollTop(current);
    rafId = requestAnimationFrame(tick);
  }

  function start() {
    if (rafId) return;
    lockBehavior(true);
    lastTs = 0;
    rafId = requestAnimationFrame(tick);
  }

  function getScrollPaddingTop() {
    var raw = window.getComputedStyle(root).scrollPaddingTop;
    var parsed = parseFloat(raw);
    return isFinite(parsed) ? parsed : 0;
  }

  window.addEventListener('wheel', function (e) {
    if (disabled() || e.ctrlKey || e.metaKey || e.shiftKey || e.defaultPrevented) return;
    if (document.querySelector('dialog[open]')) return;
    if (e.deltaY === 0 || Math.abs(e.deltaY) <= Math.abs(e.deltaX)) return;
    if (hasScrollableAncestor(e.target, e.deltaY)) return;

    var unit = e.deltaMode === 1 ? LINE_PX : (e.deltaMode === 2 ? window.innerHeight : 1);
    var delta = e.deltaY * unit * WHEEL_MULTIPLIER;
    var m = maxScroll();

    if (anchorAnim) {
      anchorAnim = null;
      current = scrollY();
      target = current;
    } else if (!rafId) {
      current = scrollY();
      target = current;
    }

    var next = clamp(target + delta, 0, m);
    if (!rafId && next === target) return;

    target = next;
    e.preventDefault();
    start();
  }, { passive: false, capture: true });

  window.addEventListener('scroll', function () {
    if (rafId || behaviorLocked) return;
    current = target = scrollY();
  }, { passive: true });

  window.addEventListener('resize', function () {
    if (rafId && !anchorAnim) target = clamp(target, 0, maxScroll());
  }, { passive: true });

  window.addEventListener('keydown', function (e) {
    if (!rafId) return;
    var k = e.key;
    if (k === 'ArrowUp' || k === 'ArrowDown' || k === 'PageUp' || k === 'PageDown' ||
        k === 'Home' || k === 'End' || k === ' ' || k === 'Spacebar') stop();
  }, true);

  window.addEventListener('touchstart', function () {
    if (rafId) stop();
  }, { passive: true });

  window.addEventListener('pointerdown', function (e) {
    if (rafId && (e.target === root || e.target === document.body)) stop();
  }, true);

  document.addEventListener('click', function (e) {
    if (e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
    var el = e.target;
    while (el && el !== document && !(el.tagName === 'A' && el.getAttribute && el.getAttribute('href'))) {
      el = el.parentNode;
    }
    if (!el || el === document) return;
    var href = el.getAttribute('href') || '';
    if (href === '#') {
      e.preventDefault();
      if (disabled()) {
        setScrollTop(0);
      } else {
        stop();
        anchorAnim = { from: scrollY(), to: 0, startTs: performance.now(), duration: ANCHOR_DURATION_MS };
        start();
      }
      return;
    }
    if (href.charAt(0) === '#') {
      var targetEl = document.getElementById(href.slice(1));
      if (!targetEl) return;
      e.preventDefault();
      var to = clamp(
        targetEl.getBoundingClientRect().top + scrollY() - getScrollPaddingTop(),
        0,
        maxScroll()
      );
      if (history.pushState) history.pushState(null, '', href);
      if (disabled()) {
        setScrollTop(to);
      } else {
        stop();
        anchorAnim = { from: scrollY(), to: to, startTs: performance.now(), duration: ANCHOR_DURATION_MS };
        start();
      }
      return;
    }
    if (href.indexOf('#') !== -1) stop();
  });

  if (reduceQuery) {
    var onChange = function () { if (reduceQuery.matches) stop(); };
    if (reduceQuery.addEventListener) reduceQuery.addEventListener('change', onChange);
    else if (reduceQuery.addListener) reduceQuery.addListener(onChange);
  }
})();
