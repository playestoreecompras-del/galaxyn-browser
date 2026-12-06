(function () {
  function limpiarLogos() {
    var selectores = [
      'a[href="/"]',
      'a[aria-label*="Startpage" i]',
      'svg[aria-label*="Startpage" i]',
      'img[alt*="Startpage" i]',
      '[class*="logo" i]',
      '[data-testid*="logo" i]',
      'button[aria-label*="menu" i]',
      '#logo',
      '[aria-label="Google"]',
      '#gb'
    ];
    selectores.forEach(function (sel) {
      document.querySelectorAll(sel).forEach(function (el) {
        if (!el.closest('form')) {
          el.style.setProperty('display', 'none', 'important');
        }
      });
    });
    document.querySelectorAll('header').forEach(function (hdr) {
      if (!hdr.querySelector('input')) {
        hdr.style.setProperty('display', 'none', 'important');
      }
    });
  }
  limpiarLogos();
  var obs = new MutationObserver(limpiarLogos);
  obs.observe(document.documentElement, { childList: true, subtree: true });
})();
