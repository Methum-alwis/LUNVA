/**
 * LUNVA — Admin Control Center & Cashier POS Interactive Motion Engine
 * Handles collapsible sidebar persistence, dynamic time-of-day greeting,
 * Ctrl+K global admin search, live notification bell feed, staggered reveals,
 * smooth KPI counters, and accessible reduced-motion compliance.
 */
(function (window, document) {
    'use strict';

    // Automatic same-origin Spring Security CSRF token attachment for Admin & POS mutating fetch() calls
    (function installCsrfFetchInterceptor() {
        if (window.__lunvaCsrfFetchInstalled || typeof window.fetch !== 'function') return;
        window.__lunvaCsrfFetchInstalled = true;
        const nativeFetch = window.fetch.bind(window);
        const readXsrfCookie = () => {
            const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
            return match ? decodeURIComponent(match[1]) : '';
        };
        window.fetch = function (input, init) {
            const opts = init ? Object.assign({}, init) : {};
            const method = String(opts.method || (input instanceof Request ? input.method : 'GET')).toUpperCase();
            if (!['GET', 'HEAD', 'OPTIONS', 'TRACE'].includes(method)) {
                const urlStr = typeof input === 'string' ? input : (input && input.url ? input.url : '');
                const isSameOrigin = !urlStr || urlStr.startsWith('/') || urlStr.startsWith(window.location.origin);
                if (isSameOrigin) {
                    const token = readXsrfCookie();
                    if (token) {
                        const headers = new Headers(opts.headers || (input instanceof Request ? input.headers : undefined));
                        if (!headers.has('X-XSRF-TOKEN')) {
                            headers.set('X-XSRF-TOKEN', token);
                        }
                        opts.headers = headers;
                    }
                }
            }
            return nativeFetch(input, opts);
        };
    })();

    const SIDEBAR_KEY = 'lunva_admin_sidebar_collapsed';
    const prefersReduced = () =>
        Boolean(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches);

    function esc(s) {
        return String(s || '').replace(/[&<>"']/g, (m) => ({
            '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
        }[m]));
    }

    function fmtLkr(val, decimals = 0) {
        return 'LKR ' + Number(val || 0).toLocaleString('en-US', {
            minimumFractionDigits: decimals,
            maximumFractionDigits: decimals
        });
    }

    /** Reusable Luxury Toast */
    function showToast(msg, isError) {
        let el = document.getElementById('lunvaDashToast');
        if (!el) {
            el = document.createElement('div');
            el.id = 'lunvaDashToast';
            el.className = 'lunva-toast';
            el.setAttribute('role', 'status');
            el.setAttribute('aria-live', 'polite');
            el.innerHTML = '<i id="lunvaDashToastIcon" class="fa-solid fa-circle-check text-[#B99A75]"></i><span id="lunvaDashToastMsg"></span>';
            document.body.appendChild(el);
        }
        const icon = document.getElementById('lunvaDashToastIcon');
        const text = document.getElementById('lunvaDashToastMsg');
        if (icon) icon.className = isError ? 'fa-solid fa-circle-exclamation text-red-400' : 'fa-solid fa-circle-check text-[#B99A75]';
        if (text) text.textContent = msg;
        el.classList.add('is-visible');
        clearTimeout(window._lunvaDashToastTimer);
        window._lunvaDashToastTimer = setTimeout(() => el.classList.remove('is-visible'), 3200);
    }

    /** 1. Collapsible Sidebar + Mobile Drawer */
    function initSidebar() {
        const sidebar = document.getElementById('lunvaAdminSidebar');
        const toggleBtns = document.querySelectorAll('[data-sidebar-toggle]');
        if (sidebar) {
            const saved = localStorage.getItem(SIDEBAR_KEY) === '1';
            if (saved && window.innerWidth >= 768) {
                sidebar.classList.add('is-collapsed');
            }
            const syncIcons = () => {
                const collapsed = sidebar.classList.contains('is-collapsed');
                toggleBtns.forEach((btn) => {
                    btn.setAttribute('aria-expanded', String(!collapsed));
                    const icon = btn.querySelector('i');
                    if (icon && btn.dataset.sidebarToggle === 'desktop') {
                        icon.className = collapsed ? 'fa-solid fa-angles-right text-xs' : 'fa-solid fa-angles-left text-xs';
                    }
                });
            };
            syncIcons();
            toggleBtns.forEach((btn) => {
                btn.addEventListener('click', () => {
                    if (btn.dataset.sidebarToggle === 'mobile') {
                        openMobileSidebar();
                        return;
                    }
                    sidebar.classList.toggle('is-collapsed');
                    const isCollapsed = sidebar.classList.contains('is-collapsed');
                    try { localStorage.setItem(SIDEBAR_KEY, isCollapsed ? '1' : '0'); } catch (_) {}
                    syncIcons();
                });
            });
        }

        const mobileOv = document.getElementById('lunvaAdminMobileOverlay');
        const mobileClose = document.getElementById('lunvaAdminMobileClose');
        function openMobileSidebar() {
            if (!mobileOv) return;
            mobileOv.classList.remove('hidden');
            requestAnimationFrame(() => mobileOv.classList.add('opacity-100'));
        }
        function closeMobileSidebar() {
            if (!mobileOv) return;
            mobileOv.classList.add('hidden');
        }
        if (mobileClose) mobileClose.addEventListener('click', closeMobileSidebar);
        if (mobileOv) {
            mobileOv.addEventListener('click', (e) => {
                if (e.target === mobileOv) closeMobileSidebar();
            });
        }
    }

    /** 2. Dynamic Time-of-Day Greeting & Formatted Date */
    function initDynamicGreeting() {
        const greetEl = document.getElementById('lunvaGreetingText');
        const dateEl = document.getElementById('lunvaDateLabel');
        const now = new Date();
        if (greetEl) {
            const hr = now.getHours();
            const prefix = hr < 12 ? 'Good morning' : (hr < 17 ? 'Good afternoon' : 'Good evening');
            const name = greetEl.getAttribute('data-staff-name') || 'Admin';
            greetEl.textContent = `${prefix}, ${name}`;
        }
        if (dateEl) {
            dateEl.textContent = now.toLocaleDateString('en-US', {
                weekday: 'long', day: 'numeric', month: 'long', year: 'numeric'
            });
        }
    }

    /** 3. Staggered Card Reveals & Animated KPI Count-Ups */
    function initStaggeredReveals() {
        const nodes = Array.from(document.querySelectorAll('[data-dash-reveal]'));
        if (!nodes.length) return;
        if (prefersReduced()) {
            nodes.forEach((n) => n.classList.add('is-in'));
            return;
        }
        document.documentElement.classList.add('lunva-anim-ready');
        requestAnimationFrame(() => {
            nodes.forEach((el, idx) => {
                const delay = Math.min(idx * 55, 420);
                setTimeout(() => el.classList.add('is-in'), delay + 30);
            });
        });
        // Fail-safe guard: never leave any card hidden
        setTimeout(() => nodes.forEach((n) => n.classList.add('is-in')), 900);
    }

    function initCountUps() {
        const els = Array.from(document.querySelectorAll('[data-countup]'));
        if (!els.length || prefersReduced()) return;

        els.forEach((el) => {
            const target = parseFloat(el.getAttribute('data-countup'));
            if (!Number.isFinite(target)) return;
            const prefix = el.getAttribute('data-prefix') || '';
            const suffix = el.getAttribute('data-suffix') || '';
            const decimals = parseInt(el.getAttribute('data-decimals') || '0', 10);
            const duration = 720;
            const start = performance.now();

            function tick(now) {
                const t = Math.min(1, (now - start) / duration);
                const eased = 1 - Math.pow(1 - t, 3);
                const current = target * eased;
                el.textContent = prefix + current.toLocaleString('en-US', {
                    minimumFractionDigits: decimals,
                    maximumFractionDigits: decimals
                }) + suffix;
                if (t < 1) requestAnimationFrame(tick);
            }
            requestAnimationFrame(tick);
        });
    }

    /** 4. Global Admin Command Search (Ctrl+K / live MySQL lookup) */
    function initGlobalAdminSearch() {
        const input = document.getElementById('adminGlobalSearch');
        const resultsBox = document.getElementById('adminSearchResults');
        if (!input || !resultsBox) return;

        let debounceTimer = null;

        const closeBox = () => resultsBox.classList.remove('is-open');

        async function runSearch(q) {
            try {
                const res = await fetch('/api/admin/search?q=' + encodeURIComponent(q));
                if (!res.ok) return;
                const data = await res.json();
                renderSearchResults(data, q);
                resultsBox.classList.add('is-open');
            } catch (_) {}
        }

        function renderSearchResults(data, q) {
            const products = data.products || [];
            const orders = data.orders || [];
            const pages = data.pages || [];
            let html = '';

            if (pages.length) {
                html += `<div class="px-3.5 pt-3 pb-1 text-[0.58rem] uppercase tracking-[0.2em] font-bold text-muted">Quick Jump</div>`;
                html += `<div class="px-2 pb-2 flex flex-wrap gap-1.5">`;
                pages.forEach((p) => {
                    html += `<a href="${esc(p.url)}" class="px-2.5 py-1 rounded-lg bg-ivory hover:bg-noir hover:text-white text-[0.68rem] font-medium text-noir transition-colors inline-flex items-center gap-1.5"><i class="fa-solid ${esc(p.icon)} text-[0.62rem] text-gold-dark"></i>${esc(p.label)}</a>`;
                });
                html += `</div>`;
            }

            if (products.length) {
                html += `<div class="px-3.5 pt-2.5 pb-1 text-[0.58rem] uppercase tracking-[0.2em] font-bold text-muted border-t border-[#F1EEE8]">Products &amp; Stock</div><div class="p-1.5 space-y-0.5">`;
                products.forEach((p) => {
                    html += `
                        <a href="/admin-events?q=${encodeURIComponent(p.name)}" class="flex items-center gap-3 px-2.5 py-2 rounded-xl hover:bg-ivory transition-colors">
                            <img src="${esc(p.image)}" alt="" class="w-8 h-10 rounded-lg object-cover object-top border border-[#E8E4DC] bg-ivory shrink-0" onerror="this.src='/images/lunva-image-required.svg'"/>
                            <div class="min-w-0 flex-1">
                                <div class="text-xs font-semibold text-noir truncate">${esc(p.name)}</div>
                                <div class="text-[0.62rem] text-muted">${esc(p.sku)} &bull; ${esc(p.category)} &bull; ${p.stock} left</div>
                            </div>
                            <span class="font-mono text-xs font-semibold text-noir shrink-0">${fmtLkr(p.price, 0)}</span>
                        </a>`;
                });
                html += `</div>`;
            }

            if (orders.length) {
                html += `<div class="px-3.5 pt-2.5 pb-1 text-[0.58rem] uppercase tracking-[0.2em] font-bold text-muted border-t border-[#F1EEE8]">Recent Orders</div><div class="p-1.5 space-y-0.5">`;
                orders.forEach((o) => {
                    html += `
                        <a href="/admin-book" class="flex items-center justify-between gap-3 px-2.5 py-2 rounded-xl hover:bg-ivory transition-colors text-xs">
                            <div class="min-w-0">
                                <span class="font-mono font-semibold text-noir">${esc(o.ref)}</span>
                                <span class="ml-1.5 text-muted truncate">${esc(o.customer)}</span>
                            </div>
                            <span class="font-mono font-semibold text-noir shrink-0">${fmtLkr(o.amount, 0)}</span>
                        </a>`;
                });
                html += `</div>`;
            }

            if (!products.length && !orders.length && !pages.length) {
                html = `<div class="p-6 text-center text-xs text-muted">No admin matches for "${esc(q)}".</div>`;
            }

            resultsBox.innerHTML = html;
        }

        input.addEventListener('focus', () => {
            if (!resultsBox.innerHTML.trim()) runSearch(input.value.trim());
            else resultsBox.classList.add('is-open');
        });

        input.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => runSearch(input.value.trim()), 180);
        });

        document.addEventListener('keydown', (e) => {
            if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
                e.preventDefault();
                input.focus();
                input.select();
            } else if (e.key === 'Escape') {
                closeBox();
                document.getElementById('adminNotifPanel')?.classList.remove('is-open');
                document.getElementById('adminProfileMenu')?.classList.remove('is-open');
            }
        });

        document.addEventListener('click', (e) => {
            if (!input.closest('.lunva-search-wrap')?.contains(e.target)) {
                closeBox();
            }
        });
    }

    /** 5. Live Notification Center & Profile Popover */
    function initTopbarPopovers() {
        const notifBtn = document.getElementById('adminNotifBtn');
        const notifPanel = document.getElementById('adminNotifPanel');
        const notifBadge = document.getElementById('adminNotifBadge');
        const notifList = document.getElementById('adminNotifList');

        const profileBtn = document.getElementById('adminProfileBtn');
        const profileMenu = document.getElementById('adminProfileMenu');

        async function loadNotifications() {
            if (!notifList) return;
            try {
                const res = await fetch('/api/admin/notifications');
                if (!res.ok) return;
                const data = await res.json();
                const items = data.items || [];
                const alertCount = Number(data.alertCount || 0);

                if (notifBadge) {
                    notifBadge.textContent = String(alertCount > 99 ? '99+' : alertCount);
                    notifBadge.classList.toggle('hidden', alertCount === 0);
                }

                if (!items.length) {
                    notifList.innerHTML = `<div class="p-6 text-center text-xs text-muted"><i class="fa-solid fa-circle-check text-emerald-600 mr-1.5"></i>All operations clear — no pending alerts.</div>`;
                    return;
                }

                notifList.innerHTML = items.map((it) => {
                    const tone = it.severity === 'danger'
                        ? 'bg-red-50 text-red-700 border-red-200'
                        : (it.severity === 'warning' ? 'bg-amber-50 text-amber-800 border-amber-200' : 'bg-ivory text-noir border-[#E8E4DC]');
                    return `
                        <a href="${esc(it.url)}" class="flex items-start gap-3 p-3 rounded-xl hover:bg-ivory transition-colors">
                            <span class="w-8 h-8 rounded-lg border flex items-center justify-center shrink-0 ${tone}">
                                <i class="fa-solid ${esc(it.icon)} text-xs"></i>
                            </span>
                            <div class="min-w-0 flex-1">
                                <div class="text-xs font-semibold text-noir leading-snug">${esc(it.title)}</div>
                                <div class="text-[0.68rem] text-muted mt-0.5">${esc(it.detail)}</div>
                            </div>
                        </a>`;
                }).join('');
            } catch (_) {}
        }

        if (notifBtn && notifPanel) {
            loadNotifications();
            notifBtn.addEventListener('click', (e) => {
                e.stopPropagation();
                profileMenu?.classList.remove('is-open');
                const willOpen = !notifPanel.classList.contains('is-open');
                notifPanel.classList.toggle('is-open', willOpen);
                if (willOpen) loadNotifications();
            });
        }

        if (profileBtn && profileMenu) {
            profileBtn.addEventListener('click', (e) => {
                e.stopPropagation();
                notifPanel?.classList.remove('is-open');
                profileMenu.classList.toggle('is-open');
            });
        }

        document.addEventListener('click', (e) => {
            if (notifPanel && !notifPanel.contains(e.target) && !notifBtn?.contains(e.target)) {
                notifPanel.classList.remove('is-open');
            }
            if (profileMenu && !profileMenu.contains(e.target) && !profileBtn?.contains(e.target)) {
                profileMenu.classList.remove('is-open');
            }
        });
    }

    function boot() {
        initSidebar();
        initDynamicGreeting();
        initStaggeredReveals();
        initCountUps();
        initGlobalAdminSearch();
        initTopbarPopovers();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', boot);
    } else {
        boot();
    }

    window.LunvaDash = {
        toast: showToast,
        fmtLkr
    };
})(window, document);
