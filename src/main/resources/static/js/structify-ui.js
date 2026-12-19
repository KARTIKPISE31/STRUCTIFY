/* ==========================================================================
   STRUCTIFY INTERACTIVE UI ENGINE
   - Auto-assigns unique architectural backgrounds for every route
   - Tactile click ripples & button micro-interactions
   - Smooth top progress bar on page navigation/redirection
   - Form submit loading spinners
   - Scroll reveal animations
   ========================================================================== */
(function () {
  function detectPageKey(pathname) {
    const p = (pathname || '/').toLowerCase();
    if (p === '/' || p === '/index') return 'home';
    if (p.startsWith('/demo')) return 'demo';
    if (p.startsWith('/login')) return 'login';
    if (p.startsWith('/register')) return 'register';
    if (p.startsWith('/forgot-password') || p.startsWith('/reset-password')) return 'forgot';
    if (p.startsWith('/admin/verify-queue')) return 'admin-queue';
    if (p.startsWith('/admin/users')) return 'admin-users';
    if (p.startsWith('/admin')) return 'admin-dashboard';
    if (p.startsWith('/builder/appointments')) return 'builder-appointments';
    if (p.startsWith('/builder/portfolio')) return 'builder-portfolio';
    if (p.startsWith('/builder/profile')) return 'builder-profile';
    if (p.startsWith('/builder/verify')) return 'builder-verify';
    if (p.startsWith('/builder')) return 'builder-dashboard';
    if (p.startsWith('/user/estimator')) return 'estimator';
    if (p.startsWith('/user/chat')) return 'user-chat';
    if (p.startsWith('/user/appointments')) return 'user-appointments';
    if (p.startsWith('/user/builders') || p.startsWith('/projects')) return 'builders';
    if (p.startsWith('/user/dashboard')) return 'user-dashboard';
    if (p.startsWith('/messages')) return 'messages';
    if (p.startsWith('/profile') || p.startsWith('/user/profile')) return 'profile';
    if (p.startsWith('/notifications')) return 'notifications';
    return 'error';
  }

  // Apply page key ASAP to avoid background flash
  function applyPageBackground() {
    if (document.body) {
      document.body.setAttribute('data-page', detectPageKey(window.location.pathname));
    }
  }

  if (document.body) {
    applyPageBackground();
  }

  document.addEventListener('DOMContentLoaded', function () {
    applyPageBackground();

    // 1. Create top navigation progress bar
    let bar = document.getElementById('structify-progress-bar');
    if (!bar) {
      bar = document.createElement('div');
      bar.id = 'structify-progress-bar';
      document.body.appendChild(bar);
    }

    function startProgress() {
      bar.style.opacity = '1';
      bar.style.width = '35%';
      setTimeout(() => { bar.style.width = '78%'; }, 160);
    }

    function finishProgress() {
      bar.style.width = '100%';
      setTimeout(() => {
        bar.style.opacity = '0';
        setTimeout(() => { bar.style.width = '0%'; }, 250);
      }, 180);
    }

    // Quick arrival flourish
    bar.style.width = '100%';
    setTimeout(finishProgress, 180);

    // 2. Click Ripple Animation on interactive buttons & cards
    document.addEventListener('click', function (e) {
      const target = e.target.closest('.btn, .suggested-prompt-btn, .list-group-item-action');
      if (!target) return;

      const rect = target.getBoundingClientRect();
      const size = Math.max(rect.width, rect.height);
      const ripple = document.createElement('span');
      ripple.className = 'structify-ripple';
      ripple.style.width = ripple.style.height = size + 'px';
      ripple.style.left = (e.clientX - rect.left - size / 2) + 'px';
      ripple.style.top = (e.clientY - rect.top - size / 2) + 'px';
      target.appendChild(ripple);
      setTimeout(() => ripple.remove(), 650);
    });

    // 3. Smooth progress bar on internal page links
    document.addEventListener('click', function (e) {
      const link = e.target.closest('a[href]');
      if (!link) return;
      const href = link.getAttribute('href') || '';
      if (href.startsWith('#') || href.startsWith('javascript:') || href.startsWith('mailto:') || link.target === '_blank') {
        return;
      }
      if (link.origin && link.origin !== window.location.origin) return;
      startProgress();
    });

    // 4. Tactile submit spinner + progress bar on standard forms (skip ajax chat or cancelled confirms)
    document.querySelectorAll('form').forEach(function (form) {
      form.addEventListener('submit', function (e) {
        if (e.defaultPrevented || form.dataset.ajaxChat === 'true') return;
        startProgress();
        const btn = form.querySelector('button[type="submit"]:not([disabled])');
        if (btn && !btn.dataset.originalHtml) {
          btn.dataset.originalHtml = btn.innerHTML;
          setTimeout(() => {
            btn.disabled = true;
            btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>Working...';
          }, 30);
        }
      });
    });

    // 5. Scroll reveal animation for feature blocks & cards below the fold
    if ('IntersectionObserver' in window) {
      const observer = new IntersectionObserver(function (entries) {
        entries.forEach(function (entry) {
          if (entry.isIntersecting) {
            entry.target.classList.add('reveal-visible');
            observer.unobserve(entry.target);
          }
        });
      }, { threshold: 0.08 });

      document.querySelectorAll('.card-hover-lift, section').forEach(function (el) {
        const rect = el.getBoundingClientRect();
        if (rect.top > window.innerHeight * 0.92) {
          el.classList.add('reveal-ready');
          observer.observe(el);
        }
      });
    }

    // 6. Reset progress bar on browser back/forward cache restore
    window.addEventListener('pageshow', function (ev) {
      if (ev.persisted) {
        finishProgress();
        document.querySelectorAll('button[data-original-html]').forEach(function (btn) {
          btn.disabled = false;
          btn.innerHTML = btn.dataset.originalHtml;
        });
      }
    });
  });
})();
