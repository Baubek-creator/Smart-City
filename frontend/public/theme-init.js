// Resolve and apply the theme before first paint so a reload never flashes
// the wrong colors. Mirrors src/features/theme/ThemeContext.tsx.
(function () {
  try {
    var stored = localStorage.getItem('ss-theme');
    var prefersDark = window.matchMedia('(prefers-color-scheme: dark)').matches;
    var theme = stored === 'dark' || stored === 'light' ? stored : prefersDark ? 'dark' : 'light';
    document.documentElement.setAttribute('data-theme', theme);
  } catch {
    /* ignore */
  }
})();
