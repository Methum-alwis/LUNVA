/**
 * LUNVA — Defined by Elegance
 * Cinematic Editorial Scroll & Micro-Interaction Engine
 *
 * Calibrated editorial durations:
 *  - Hero image & word reveal: 1.15s–1.35s
 *  - Collection hero & editorial banners: 0.8s–0.9s
 *  - Product card reveals: 0.55s–0.65s (GPU transform + opacity)
 *  - Navigation, drawers, Quick View & hover micro-interactions: 0.25s–0.36s
 *
 * Performance & Accessibility Guarantees:
 *  - Native browser scrolling only (zero scroll hijacking)
 *  - Pure GPU-composited transform & opacity animations
 *  - Expensive clipPath & scroll-scrub parallax disabled on mobile (< 768px)
 *  - Automatic IntersectionObserver fallback if GSAP CDN is unreachable
 *  - Strict prefers-reduced-motion compliance
 *  - Fail-safe visibility guard ensuring zero blank sections on fast scroll
 */
(function (window, document) {
    'use strict';

    // Automatic same-origin Spring Security CSRF token attachment for all mutating fetch() calls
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

    const prefersReducedMotion = () =>
        Boolean(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches);

    const isCompactViewport = () =>
        Boolean(window.matchMedia && window.matchMedia('(max-width: 767px)').matches);

    /**
     * Smooth announcement bar policy rotator (pauses on hover, skipped on reduced-motion)
     */
    function initAnnouncementRotator() {
        const el = document.getElementById('dineeAnnouncementText');
        if (!el || prefersReducedMotion()) return;
        const raw = (el.getAttribute('data-messages') || '').trim();
        const messages = raw.split('|').map((m) => m.trim()).filter(Boolean);
        if (messages.length <= 1) return;

        let index = 0;
        let paused = false;
        const bar = el.closest('.dinee-ticker-bar');
        if (bar) {
            bar.addEventListener('mouseenter', () => { paused = true; });
            bar.addEventListener('mouseleave', () => { paused = false; });
        }

        setInterval(() => {
            if (paused || document.hidden) return;
            el.classList.add('is-exiting');
            setTimeout(() => {
                index = (index + 1) % messages.length;
                el.textContent = messages[index];
                el.classList.remove('is-exiting');
                el.classList.add('is-entering');
                void el.offsetWidth;
                requestAnimationFrame(() => el.classList.remove('is-entering'));
            }, 420);
        }, 4800);
    }

    /**
     * Sticky header compact state & subtle scroll shadow (rAF-throttled)
     */
    function initStickyHeader() {
        const header = document.getElementById('mainHeader');
        if (!header) return;
        let ticking = false;
        const sync = () => {
            ticking = false;
            header.classList.toggle('scrolled', window.scrollY > 24);
        };
        sync();
        window.addEventListener('scroll', () => {
            if (!ticking) {
                ticking = true;
                requestAnimationFrame(sync);
            }
        }, { passive: true });
    }

    /**
     * Centers active collection tab horizontally without vertical page jump
     */
    function initActiveCategoryTabScroll() {
        const bar = document.querySelector('.dinee-category-bar');
        const activeTab = bar ? bar.querySelector('.dinee-editorial-tab.active') : null;
        if (!bar || !activeTab) return;
        const targetLeft = activeTab.offsetLeft - (bar.clientWidth / 2) + (activeTab.clientWidth / 2);
        if (targetLeft > 0) {
            bar.scrollTo({ left: targetLeft, behavior: prefersReducedMotion() ? 'auto' : 'smooth' });
        }
    }

    /**
     * Hydrates verified alternate-angle hover photos (data-hover-img) on product cards
     * and clears skeleton shimmer once primary garment photography finishes loading.
     */
    function initProductCardMedia() {
        document.querySelectorAll('.dinee-card-media').forEach((media) => {
            const primary = media.querySelector('img.dinee-card-img-primary, img');
            if (primary) {
                const markLoaded = () => media.classList.add('img-loaded');
                if (primary.complete && primary.naturalWidth >= 0) markLoaded();
                else {
                    primary.addEventListener('load', markLoaded, { once: true });
                    primary.addEventListener('error', markLoaded, { once: true });
                }
            }

            const hoverUrl = (media.getAttribute('data-hover-img') || '').trim();
            if (!hoverUrl || hoverUrl.includes('lunva-image-required.svg') || hoverUrl.includes('dinee-image-pending.svg')) return;
            if (media.querySelector('img.dinee-card-img-secondary')) return;

            const host = (primary && primary.closest('a')) || media;
            const sec = document.createElement('img');
            sec.src = hoverUrl;
            sec.alt = '';
            sec.loading = 'lazy';
            sec.decoding = 'async';
            sec.setAttribute('aria-hidden', 'true');
            sec.className = 'dinee-card-img-secondary';
            sec.addEventListener('error', () => { sec.style.display = 'none'; }, { once: true });
            host.appendChild(sec);
        });
    }

    /**
     * Accessible word-by-word heading splitter (preserves full aria-label text for screen readers)
     */
    function splitHeadingWords(el) {
        if (!el || el.dataset.dineeSplit === '1') {
            return el ? Array.from(el.querySelectorAll('.dinee-word-inner')) : [];
        }
        const rawText = (el.textContent || '').trim();
        if (!rawText) return [];

        el.dataset.dineeSplit = '1';
        el.setAttribute('aria-label', rawText);

        const words = rawText.split(/\s+/);
        el.textContent = '';

        const inners = [];
        words.forEach((word, idx) => {
            const mask = document.createElement('span');
            mask.className = 'dinee-word-mask';
            mask.setAttribute('aria-hidden', 'true');

            const inner = document.createElement('span');
            inner.className = 'dinee-word-inner';
            inner.textContent = word;

            mask.appendChild(inner);
            el.appendChild(mask);
            inners.push(inner);

            if (idx < words.length - 1) {
                el.appendChild(document.createTextNode(' '));
            }
        });
        return inners;
    }

    /**
     * Wishlist heart micro-interaction
     */
    function popWishlist(btn) {
        if (!btn || prefersReducedMotion()) return;
        const target = btn.querySelector('i') || btn;
        target.classList.remove('wishlist-pop');
        void target.offsetWidth;
        target.classList.add('wishlist-pop');
        setTimeout(() => target.classList.remove('wishlist-pop'), 480);
    }

    /**
     * Add-to-Bag button confirmation + bag badge pulse
     */
    function feedbackAddToBag(btn) {
        const badge = document.getElementById('bagCountBadge');
        const mobileBadge = document.getElementById('mobileBagBadge');
        if (!prefersReducedMotion()) {
            [badge, mobileBadge].forEach((b) => {
                if (!b) return;
                b.classList.remove('badge-pulse');
                void b.offsetWidth;
                b.classList.add('badge-pulse');
                setTimeout(() => b.classList.remove('badge-pulse'), 520);
            });
        }

        if (!btn || btn.dataset.addingFeedback === '1') return;
        const originalHtml = btn.innerHTML;
        btn.dataset.addingFeedback = '1';
        btn.classList.add('btn-added-success');
        btn.innerHTML = '<i class="fa-solid fa-check mr-1"></i><span>Added</span>';
        setTimeout(() => {
            btn.classList.remove('btn-added-success');
            btn.innerHTML = originalHtml;
            delete btn.dataset.addingFeedback;
        }, 1200);
    }

    /**
     * Smooth product-grid transition when toggling column density (3 vs 4 columns)
     */
    function animateGridReflow(gridEl) {
        if (!gridEl || prefersReducedMotion() || !window.gsap) return;
        const cards = gridEl.querySelectorAll('.dinee-card');
        if (!cards.length) return;
        window.gsap.fromTo(
            cards,
            { opacity: 0.45, y: 12, scale: 0.985 },
            {
                opacity: 1,
                y: 0,
                scale: 1,
                duration: 0.42,
                stagger: { amount: 0.16, from: 'start' },
                ease: 'power3.out',
                overwrite: true,
                clearProps: 'transform,opacity'
            }
        );
    }

    /**
     * Smooth modal dialog entrance for Quick View & Search Overlay
     */
    function animateModalOpen(modalEl) {
        if (!modalEl || prefersReducedMotion() || !window.gsap) return;
        const dialog = modalEl.querySelector('.dinee-modal-dialog') || modalEl.firstElementChild;
        if (!dialog) return;
        window.gsap.fromTo(
            dialog,
            { y: 16, scale: 0.975, opacity: 0 },
            {
                y: 0,
                scale: 1,
                opacity: 1,
                duration: 0.34,
                ease: 'power3.out',
                overwrite: true,
                clearProps: 'transform,opacity'
            }
        );
    }

    /**
     * Accessible, hover-intent + click + keyboard controller for the SHOP Mega Dropdown Menu.
     * Eliminates premature closing during diagonal mouse movement from SHOP into category columns,
     * supports click-to-toggle on desktop/touch laptops, and full keyboard arrow/Escape navigation.
     */
    function initMegaMenu() {
        const triggers = Array.from(document.querySelectorAll('.mega-menu-trigger'));
        if (!triggers.length) return;

        triggers.forEach((trigger) => {
            if (trigger.dataset.megaBound === '1') return;
            trigger.dataset.megaBound = '1';

            const link = trigger.querySelector(':scope > .dinee-nav-link, :scope > a, :scope > button');
            const dropdown = trigger.querySelector('.mega-menu-dropdown');
            if (!link || !dropdown) return;

            link.setAttribute('aria-haspopup', 'true');
            link.setAttribute('aria-expanded', 'false');

            const menuLinks = Array.from(dropdown.querySelectorAll('a[href]'));
            menuLinks.forEach((item) => {
                if (!item.getAttribute('role')) item.setAttribute('role', 'menuitem');
            });

            let closeTimer = null;
            let pinnedByClick = false;
            let pointerDownInside = false;
            let lastPointerX = 0;
            let lastPointerY = 0;
            let docMouseMoveBound = false;

            const clearCloseTimer = () => {
                if (closeTimer) {
                    clearTimeout(closeTimer);
                    closeTimer = null;
                }
            };

            const isPointInRect = (x, y, rect, pad = 0) =>
                x >= rect.left - pad && x <= rect.right + pad && y >= rect.top - pad && y <= rect.bottom + pad;

            const isInSafeCorridor = (x, y, movingDownward) => {
                const header = trigger.closest('header') || document.getElementById('mainHeader');
                const ddRect = dropdown.getBoundingClientRect();
                const trigRect = trigger.getBoundingClientRect();

                // Inside dropdown or trigger itself
                if (isPointInRect(x, y, ddRect, 6) || isPointInRect(x, y, trigRect, 8)) {
                    return true;
                }

                // Moving across the header bar toward the open full-width dropdown
                if (header) {
                    const hdrRect = header.getBoundingClientRect();
                    if (y >= hdrRect.top && y <= ddRect.top + 8 && x >= hdrRect.left && x <= hdrRect.right) {
                        // Allow smooth slow diagonal travel from SHOP toward any column (Dresses .. Editorial)
                        if (movingDownward || y >= trigRect.bottom - 14) {
                            return true;
                        }
                    }
                }
                return false;
            };

            const onDocMouseMove = (e) => {
                if (!trigger.classList.contains('mega-open') || pinnedByClick) {
                    lastPointerX = e.clientX;
                    lastPointerY = e.clientY;
                    return;
                }

                const dy = e.clientY - lastPointerY;
                const movingDownward = dy >= -1;
                lastPointerX = e.clientX;
                lastPointerY = e.clientY;

                const ddRect = dropdown.getBoundingClientRect();
                const trigRect = trigger.getBoundingClientRect();

                // If cursor is directly over another top-level sibling nav link AND not moving downward toward dropdown, schedule close
                const hoveredSiblingLink = e.target && e.target.closest
                    ? e.target.closest('.dinee-header .dinee-nav-link')
                    : null;
                if (hoveredSiblingLink && !trigger.contains(hoveredSiblingLink) && !movingDownward) {
                    scheduleClose(180);
                    return;
                }

                if (isInSafeCorridor(e.clientX, e.clientY, movingDownward)) {
                    clearCloseTimer();
                } else if (!isPointInRect(e.clientX, e.clientY, ddRect, 8) && !isPointInRect(e.clientX, e.clientY, trigRect, 8)) {
                    scheduleClose(260);
                }
            };

            const bindCorridorTracking = () => {
                if (docMouseMoveBound) return;
                docMouseMoveBound = true;
                document.addEventListener('mousemove', onDocMouseMove, { passive: true });
            };

            const unbindCorridorTracking = () => {
                if (!docMouseMoveBound) return;
                docMouseMoveBound = false;
                document.removeEventListener('mousemove', onDocMouseMove);
            };

            const openMenu = (pinned) => {
                clearCloseTimer();
                if (pinned) pinnedByClick = true;
                trigger.classList.add('mega-open');
                link.setAttribute('aria-expanded', 'true');
                bindCorridorTracking();
            };

            const closeMenu = (returnFocus) => {
                clearCloseTimer();
                pinnedByClick = false;
                trigger.classList.remove('mega-open');
                link.setAttribute('aria-expanded', 'false');
                unbindCorridorTracking();
                if (returnFocus) {
                    link.focus();
                }
            };

            const scheduleClose = (delayMs) => {
                clearCloseTimer();
                if (pinnedByClick || pointerDownInside) return;
                const wait = typeof delayMs === 'number' ? delayMs : 460;
                closeTimer = setTimeout(() => {
                    if (pinnedByClick || pointerDownInside) return;
                    if (trigger.matches(':hover') || dropdown.matches(':hover')) return;
                    closeMenu(false);
                }, wait);
            };

            // Prevent mousedown/pointerdown anywhere inside trigger or dropdown from triggering focusout close
            const markPointerDown = () => {
                pointerDownInside = true;
                clearCloseTimer();
            };
            const clearPointerDown = () => {
                if (!pointerDownInside) return;
                setTimeout(() => { pointerDownInside = false; }, 0);
            };
            trigger.addEventListener('pointerdown', markPointerDown, true);
            trigger.addEventListener('mousedown', markPointerDown, true);
            dropdown.addEventListener('pointerdown', markPointerDown, true);
            dropdown.addEventListener('mousedown', markPointerDown, true);
            window.addEventListener('pointerup', clearPointerDown, true);
            window.addEventListener('mouseup', clearPointerDown, true);

            // Hover-intent open & corridor-aware close grace (supports slow straight & diagonal paths)
            trigger.addEventListener('mouseenter', (e) => {
                lastPointerX = e.clientX;
                lastPointerY = e.clientY;
                openMenu(false);
            });
            trigger.addEventListener('mouseleave', (e) => {
                if (pinnedByClick || pointerDownInside) return;
                if (isInSafeCorridor(e.clientX, e.clientY, e.clientY >= lastPointerY - 1)) {
                    scheduleClose(520);
                } else {
                    scheduleClose(300);
                }
            });
            dropdown.addEventListener('mouseenter', () => openMenu(false));
            dropdown.addEventListener('mouseleave', () => scheduleClose(260));

            // Desktop click & touch-laptop tap toggle on SHOP
            link.addEventListener('click', (e) => {
                if (e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
                e.preventDefault();
                if (trigger.classList.contains('mega-open') && pinnedByClick) {
                    closeMenu(false);
                } else {
                    openMenu(true);
                }
            });

            // Selecting any category/edit link closes menu state cleanly and navigates natively
            menuLinks.forEach((item, idx) => {
                item.addEventListener('click', () => {
                    clearCloseTimer();
                    pinnedByClick = false;
                    unbindCorridorTracking();
                    trigger.classList.remove('mega-open');
                    link.setAttribute('aria-expanded', 'false');
                });

                item.addEventListener('keydown', (e) => {
                    if (e.key === 'ArrowDown') {
                        e.preventDefault();
                        const next = menuLinks[(idx + 1) % menuLinks.length];
                        if (next) next.focus();
                    } else if (e.key === 'ArrowUp') {
                        e.preventDefault();
                        const prev = menuLinks[(idx - 1 + menuLinks.length) % menuLinks.length];
                        if (prev) prev.focus();
                    } else if (e.key === 'Home') {
                        e.preventDefault();
                        if (menuLinks[0]) menuLinks[0].focus();
                    } else if (e.key === 'End') {
                        e.preventDefault();
                        if (menuLinks[menuLinks.length - 1]) menuLinks[menuLinks.length - 1].focus();
                    } else if (e.key === 'Escape') {
                        e.preventDefault();
                        e.stopPropagation();
                        closeMenu(true);
                    }
                });
            });

            // Keyboard support on SHOP trigger (Enter / Space / ArrowDown / Escape)
            link.addEventListener('keydown', (e) => {
                if (e.key === 'ArrowDown') {
                    e.preventDefault();
                    openMenu(true);
                    void dropdown.offsetWidth;
                    if (menuLinks[0]) menuLinks[0].focus();
                } else if (e.key === ' ' || e.key === 'Enter') {
                    e.preventDefault();
                    if (trigger.classList.contains('mega-open') && pinnedByClick) {
                        closeMenu(false);
                    } else {
                        openMenu(true);
                    }
                } else if (e.key === 'Escape') {
                    e.preventDefault();
                    e.stopPropagation();
                    closeMenu(false);
                }
            });

            // Keyboard Tab focus tracking — NEVER closes during pointerdown inside trigger/dropdown
            trigger.addEventListener('focusin', () => openMenu(false));
            trigger.addEventListener('focusout', (e) => {
                if (pointerDownInside) return;
                if (e.relatedTarget && trigger.contains(e.relatedTarget)) return;
                // Only close on focusout when focus actually moved via keyboard Tab to another element outside
                if (e.relatedTarget) {
                    closeMenu(false);
                }
            });

            // Outside click dismissal
            document.addEventListener('click', (e) => {
                if (!trigger.classList.contains('mega-open')) return;
                if (!trigger.contains(e.target) && !dropdown.contains(e.target)) {
                    closeMenu(false);
                }
            });
        });
    }

    /**
     * Global Escape key dismissal for all active overlays, drawers, and mega menus
     */
    function initKeyboardDismiss() {
        document.addEventListener('keydown', (e) => {
            if (e.key !== 'Escape') return;

            document.querySelectorAll('.mega-menu-trigger.mega-open').forEach((t) => {
                t.classList.remove('mega-open');
                const btn = t.querySelector(':scope > .dinee-nav-link, :scope > a, :scope > button');
                if (btn) btn.setAttribute('aria-expanded', 'false');
            });

            const qv = document.getElementById('quickViewModal');
            if (qv && qv.classList.contains('opacity-100') && typeof window.closeQuickView === 'function') {
                window.closeQuickView();
                return;
            }
            const sm = document.getElementById('searchModal');
            if (sm && sm.classList.contains('opacity-100') && typeof window.closeSearchModal === 'function') {
                window.closeSearchModal();
                return;
            }
            const lb = document.getElementById('lightboxModal');
            if (lb && lb.classList.contains('opacity-100') && typeof window.closeLightbox === 'function') {
                window.closeLightbox();
                return;
            }
            const fd = document.getElementById('filterDrawer');
            if (fd && !fd.classList.contains('translate-x-full') && typeof window.toggleFilterDrawer === 'function') {
                window.toggleFilterDrawer();
                return;
            }
            const bd = document.getElementById('bagDrawer');
            if (bd && !bd.classList.contains('translate-x-full') && typeof window.closeBag === 'function') {
                window.closeBag();
                return;
            }
            const wd = document.getElementById('wishlistDrawer');
            if (wd && !wd.classList.contains('translate-x-full') && typeof window.closeWishlistDrawer === 'function') {
                window.closeWishlistDrawer();
                return;
            }
            const md = document.getElementById('mobileDrawer');
            if (md && !md.classList.contains('-translate-x-full') && typeof window.closeMobileMenu === 'function') {
                window.closeMobileMenu();
            }
        });
    }

    /**
     * LUNVA Cinematic 5-Second Fashion Hero Slider
     * - Exact 5s autoplay with real-time champagne progress bar
     * - Smooth directional left-to-right / right-to-left slide + crossfade
     * - Alternating slow Ken Burns zoom-in / zoom-out
     * - Staggered word-mask heading & Shop Now button reveal on every slide
     * - Hover/focus/tab-visibility pause, mobile touch swipe, keyboard arrows, reduced-motion safety
     */
    function initCinematicHeroSlider(reducedMotionMode) {
        const sliderRoot = document.getElementById('lunvaHeroSlider');
        const stage = document.getElementById('lunvaHeroStage');
        const slidesWrap = document.getElementById('lunvaHeroSlides');
        if (!sliderRoot || !stage || !slidesWrap) return false;

        const slides = Array.from(slidesWrap.querySelectorAll('.dinee-hero-slide'));
        if (slides.length <= 1) return false;

        const dots = Array.from(sliderRoot.querySelectorAll('[data-hero-dot]'));
        const prevBtn = document.getElementById('heroPrevBtn');
        const nextBtn = document.getElementById('heroNextBtn');
        const pauseBtn = document.getElementById('heroPauseBtn');
        const pauseIcon = document.getElementById('heroPauseIcon');
        const counterEl = document.getElementById('heroSlideCurrent');

        const gsap = window.gsap;
        const ScrollTrigger = window.ScrollTrigger;
        const mobile = isCompactViewport();
        const reduced = Boolean(reducedMotionMode || prefersReducedMotion());
        const AUTOPLAY_SECONDS = 5;

        let currentIdx = 0;
        let isTransitioning = false;
        let userPaused = reduced;
        let hoverPaused = false;
        let focusPaused = false;
        let kbTween = null;
        let progressTween = null;
        let fallbackTimer = null;

        // Preload and decode all slide photos upfront to prevent blank flashes or loading delays
        slides.forEach((slide) => {
            const img = slide.querySelector('.dinee-hero-img');
            if (img && img.src) {
                const pre = new Image();
                pre.decoding = 'async';
                pre.src = img.src;
                if (typeof pre.decode === 'function') {
                    pre.decode().catch(() => {});
                }
            }
            if (!reduced) {
                const titleEl = slide.querySelector('.dinee-hero-title');
                if (titleEl) splitHeadingWords(titleEl);
            }
        });

        function formatNum(n) {
            return n < 10 ? '0' + n : String(n);
        }

        function syncPauseUI() {
            const paused = userPaused || hoverPaused || focusPaused || document.hidden;
            if (pauseBtn) {
                pauseBtn.setAttribute('aria-pressed', String(userPaused));
                pauseBtn.setAttribute('aria-label', userPaused ? 'Resume automatic slideshow' : 'Pause automatic slideshow');
            }
            if (pauseIcon) {
                pauseIcon.className = userPaused ? 'fa-solid fa-play text-[0.62rem]' : 'fa-solid fa-pause text-[0.62rem]';
            }
            if (progressTween) {
                if (paused || reduced) progressTween.pause();
                else progressTween.resume();
            }
            if (kbTween) {
                if (paused || reduced) kbTween.pause();
                else kbTween.resume();
            }
        }

        function syncIndicators(idx) {
            if (counterEl) counterEl.textContent = formatNum(idx + 1);
            dots.forEach((dot, i) => {
                const isActive = i === idx;
                const isDone = i < idx;
                dot.classList.toggle('is-active', isActive);
                dot.classList.toggle('is-completed', isDone);
                dot.setAttribute('aria-selected', String(isActive));
                const fill = dot.querySelector('.dinee-hero-dot-fill');
                if (fill) {
                    if (gsap) gsap.killTweensOf(fill);
                    fill.style.transform = isDone || (isActive && reduced) ? 'scaleX(1)' : 'scaleX(0)';
                }
            });
        }

        function startAutoplayTimer() {
            if (progressTween) {
                progressTween.kill();
                progressTween = null;
            }
            if (fallbackTimer) {
                clearTimeout(fallbackTimer);
                fallbackTimer = null;
            }
            if (reduced) return;

            const activeDot = dots[currentIdx];
            const activeFill = activeDot ? activeDot.querySelector('.dinee-hero-dot-fill') : null;
            const pausedNow = userPaused || hoverPaused || focusPaused || document.hidden;

            if (gsap && activeFill) {
                progressTween = gsap.fromTo(
                    activeFill,
                    { scaleX: 0 },
                    {
                        scaleX: 1,
                        duration: AUTOPLAY_SECONDS,
                        ease: 'none',
                        paused: pausedNow,
                        onComplete: () => {
                            if (!userPaused && !hoverPaused && !focusPaused && !document.hidden) {
                                goTo(currentIdx + 1, 1);
                            }
                        }
                    }
                );
            } else if (!pausedNow) {
                fallbackTimer = setTimeout(() => goTo(currentIdx + 1, 1), AUTOPLAY_SECONDS * 1000);
            }
        }

        function startKenBurns(slide) {
            if (kbTween) {
                kbTween.kill();
                kbTween = null;
            }
            if (reduced || !gsap || !slide) return;
            const img = slide.querySelector('.dinee-hero-img');
            if (!img) return;
            const mode = slide.getAttribute('data-kb') || 'in';
            const maxScale = mobile ? 1.045 : 1.075;
            const fromScale = mode === 'out' ? maxScale : 1.0;
            const toScale = mode === 'out' ? 1.0 : maxScale;
            const pausedNow = userPaused || hoverPaused || focusPaused || document.hidden;
            kbTween = gsap.fromTo(
                img,
                { scale: fromScale },
                { scale: toScale, duration: 6.2, ease: 'sine.out', paused: pausedNow, overwrite: true }
            );
        }

        function animateSlideCopy(slide, isInitialLoad) {
            if (!slide) return;
            const eyebrow = slide.querySelector('.dinee-hero-eyebrow');
            const titleEl = slide.querySelector('.dinee-hero-title');
            const subtitle = slide.querySelector('.dinee-hero-subtitle');
            const actions = slide.querySelector('.dinee-hero-actions');

            if (reduced || !gsap) {
                [eyebrow, titleEl, subtitle, actions].forEach((el) => {
                    if (el) { el.style.opacity = '1'; el.style.transform = 'none'; }
                });
                return;
            }

            const words = titleEl ? splitHeadingWords(titleEl) : [];
            const tl = gsap.timeline({ defaults: { ease: 'power3.out' } });
            const offset = isInitialLoad ? 0.16 : 0.12;

            if (eyebrow) {
                tl.fromTo(eyebrow, { y: 14, opacity: 0 }, { y: 0, opacity: 1, duration: 0.58, overwrite: true, clearProps: 'transform,opacity' }, offset);
            }
            if (words.length) {
                tl.fromTo(
                    words,
                    { yPercent: 108, opacity: 0 },
                    { yPercent: 0, opacity: 1, duration: mobile ? 0.68 : 0.85, stagger: mobile ? 0.045 : 0.065, overwrite: true, clearProps: 'transform,opacity' },
                    offset + 0.06
                );
            } else if (titleEl) {
                tl.fromTo(titleEl, { y: 22, opacity: 0 }, { y: 0, opacity: 1, duration: 0.72, overwrite: true, clearProps: 'transform,opacity' }, offset + 0.06);
            }
            if (subtitle) {
                tl.fromTo(subtitle, { y: 14, opacity: 0 }, { y: 0, opacity: 1, duration: 0.62, overwrite: true, clearProps: 'transform,opacity' }, offset + 0.22);
            }
            if (actions) {
                tl.fromTo(actions, { y: 14, opacity: 0 }, { y: 0, opacity: 1, duration: 0.58, overwrite: true, clearProps: 'transform,opacity' }, offset + 0.3);
            }
        }

        function goTo(rawIndex, forcedDir) {
            const total = slides.length;
            const targetIdx = ((rawIndex % total) + total) % total;
            if (targetIdx === currentIdx || isTransitioning) return;

            const dir = typeof forcedDir === 'number' && forcedDir !== 0
                ? (forcedDir > 0 ? 1 : -1)
                : (targetIdx > currentIdx ? 1 : -1);

            const outgoing = slides[currentIdx];
            const incoming = slides[targetIdx];

            isTransitioning = true;
            currentIdx = targetIdx;

            outgoing.setAttribute('aria-hidden', 'true');
            incoming.setAttribute('aria-hidden', 'false');

            if (reduced || !gsap) {
                outgoing.classList.remove('is-active', 'is-exiting');
                outgoing.style.opacity = '';
                outgoing.style.transform = '';
                incoming.classList.add('is-active');
                incoming.style.opacity = '1';
                incoming.style.transform = 'none';
                syncIndicators(currentIdx);
                animateSlideCopy(incoming, false);
                isTransitioning = false;
                startAutoplayTimer();
                return;
            }

            outgoing.classList.remove('is-active');
            outgoing.classList.add('is-exiting');
            incoming.classList.remove('is-exiting');
            incoming.classList.add('is-active');

            const enterX = dir > 0 ? 100 : -100;
            const exitX = dir > 0 ? -28 : 28;
            const innerOffset = dir > 0 ? -20 : 20;
            const incomingParallax = incoming.querySelector('.dinee-hero-parallax');

            gsap.killTweensOf([outgoing, incoming, incomingParallax]);
            gsap.set(incoming, { xPercent: enterX, opacity: 1, zIndex: 3, visibility: 'visible' });
            gsap.set(outgoing, { xPercent: 0, opacity: 1, zIndex: 2, visibility: 'visible' });
            if (incomingParallax && !mobile) {
                gsap.set(incomingParallax, { xPercent: innerOffset });
            }

            const transTl = gsap.timeline({
                onComplete: () => {
                    outgoing.classList.remove('is-exiting');
                    gsap.set(outgoing, { clearProps: 'transform,opacity,zIndex,visibility' });
                    gsap.set(incoming, { clearProps: 'transform,zIndex' });
                    if (incomingParallax) gsap.set(incomingParallax, { clearProps: 'transform' });
                    isTransitioning = false;
                }
            });

            transTl.to(outgoing, { xPercent: exitX, opacity: 0.32, duration: 1.06, ease: 'power3.inOut' }, 0);
            transTl.to(incoming, { xPercent: 0, opacity: 1, duration: 1.06, ease: 'power3.inOut' }, 0);
            if (incomingParallax && !mobile) {
                transTl.to(incomingParallax, { xPercent: 0, duration: 1.06, ease: 'power3.inOut' }, 0);
            }

            syncIndicators(currentIdx);
            startKenBurns(incoming);
            animateSlideCopy(incoming, false);
            startAutoplayTimer();
        }

        // Initial reveal for Slide 0 (zero flicker, immediate display)
        const firstSlide = slides[0];
        slides.forEach((s, i) => {
            s.classList.toggle('is-active', i === 0);
            s.classList.remove('is-exiting');
            s.setAttribute('aria-hidden', String(i !== 0));
        });
        syncIndicators(0);

        if (!reduced && gsap) {
            const curtain = stage.querySelector('.dinee-hero-curtain');
            if (curtain && !mobile) {
                gsap.fromTo(curtain, { scaleY: 1, transformOrigin: 'top center' }, { scaleY: 0, duration: 0.88, ease: 'power4.inOut' });
            }
            startKenBurns(firstSlide);
            animateSlideCopy(firstSlide, true);

            // Desktop-only subtle scroll parallax on the slider container (zero mobile jank)
            if (ScrollTrigger && !mobile) {
                gsap.to(slidesWrap, {
                    yPercent: 7.5,
                    ease: 'none',
                    scrollTrigger: {
                        trigger: sliderRoot,
                        start: 'top top',
                        end: 'bottom top',
                        scrub: 0.85
                    }
                });
            }
        } else {
            animateSlideCopy(firstSlide, true);
        }

        syncPauseUI();
        startAutoplayTimer();

        // Arrow & Indicator clicks
        if (prevBtn) prevBtn.addEventListener('click', () => goTo(currentIdx - 1, -1));
        if (nextBtn) nextBtn.addEventListener('click', () => goTo(currentIdx + 1, 1));
        dots.forEach((dot, idx) => {
            dot.addEventListener('click', () => {
                const dir = idx >= currentIdx ? 1 : -1;
                goTo(idx, dir);
            });
        });

        // Explicit Pause / Play Toggle
        if (pauseBtn) {
            pauseBtn.addEventListener('click', () => {
                userPaused = !userPaused;
                syncPauseUI();
                if (!userPaused && !progressTween && !reduced) {
                    startAutoplayTimer();
                }
            });
        }

        // Pause on Hover / Focus / Tab Hidden
        sliderRoot.addEventListener('mouseenter', () => { hoverPaused = true; syncPauseUI(); });
        sliderRoot.addEventListener('mouseleave', () => { hoverPaused = false; syncPauseUI(); });
        sliderRoot.addEventListener('focusin', () => { focusPaused = true; syncPauseUI(); });
        sliderRoot.addEventListener('focusout', (e) => {
            if (!sliderRoot.contains(e.relatedTarget)) {
                focusPaused = false;
                syncPauseUI();
            }
        });
        document.addEventListener('visibilitychange', () => syncPauseUI());

        // Keyboard Left / Right Navigation
        document.addEventListener('keydown', (e) => {
            if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') return;
            const tag = document.activeElement && document.activeElement.tagName;
            if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return;
            // Only respond when hero is focused OR currently visible in upper viewport
            const rect = sliderRoot.getBoundingClientRect();
            const heroInView = rect.bottom > 120 && rect.top < (window.innerHeight || 800) * 0.65;
            if (!heroInView && !sliderRoot.contains(document.activeElement)) return;

            if (e.key === 'ArrowRight') goTo(currentIdx + 1, 1);
            else if (e.key === 'ArrowLeft') goTo(currentIdx - 1, -1);
        });

        // Mobile Touch Swipe Support (never hijacks vertical page scrolling)
        let touchStartX = 0;
        let touchStartY = 0;
        let touchTracking = false;

        stage.addEventListener('touchstart', (e) => {
            if (!e.touches || e.touches.length !== 1) return;
            touchStartX = e.touches[0].clientX;
            touchStartY = e.touches[0].clientY;
            touchTracking = true;
            hoverPaused = true;
            syncPauseUI();
        }, { passive: true });

        stage.addEventListener('touchend', (e) => {
            if (!touchTracking) return;
            touchTracking = false;
            const changed = e.changedTouches && e.changedTouches[0];
            if (changed) {
                const dx = changed.clientX - touchStartX;
                const dy = changed.clientY - touchStartY;
                if (Math.abs(dx) > 42 && Math.abs(dx) > Math.abs(dy) * 1.15) {
                    if (dx < 0) goTo(currentIdx + 1, 1);
                    else goTo(currentIdx - 1, -1);
                }
            }
            setTimeout(() => { hoverPaused = false; syncPauseUI(); }, 800);
        }, { passive: true });

        window.DineeHeroSlider = {
            next: () => goTo(currentIdx + 1, 1),
            prev: () => goTo(currentIdx - 1, -1),
            goTo: (idx) => goTo(idx, idx >= currentIdx ? 1 : -1),
            pause: () => { userPaused = true; syncPauseUI(); },
            resume: () => { userPaused = false; syncPauseUI(); if (!progressTween && !reduced) startAutoplayTimer(); },
            getState: () => ({
                currentIndex: currentIdx,
                slideCount: slides.length,
                paused: userPaused || hoverPaused || focusPaused,
                reducedMotion: reduced,
                autoplaySeconds: AUTOPLAY_SECONDS
            })
        };
        return true;
    }

    /**
     * GSAP + ScrollTrigger editorial motion choreography
     */
    function initGsapAnimations() {
        const gsap = window.gsap;
        const ScrollTrigger = window.ScrollTrigger;
        if (!gsap) return false;

        if (ScrollTrigger) {
            gsap.registerPlugin(ScrollTrigger);
            ScrollTrigger.config({ ignoreMobileResize: true });
        }

        const mobile = isCompactViewport();
        const triggerConfig = (el, startPos) =>
            ScrollTrigger
                ? { scrollTrigger: { trigger: el, start: startPos || 'top 90%', once: true, fastScrollEnd: true } }
                : {};

        // ------------------------------------------------------------------
        // 1. CINEMATIC EDITORIAL HERO (Multi-Slide Slider OR Single-Image Hero)
        // ------------------------------------------------------------------
        const hasMultiSlideHero = initCinematicHeroSlider(false);
        const heroSection = !hasMultiSlideHero ? document.querySelector('.dinee-editorial-hero, .dinee-hero-split') : null;
        if (heroSection) {
            const curtains = heroSection.querySelectorAll('.dinee-hero-curtain');
            const imgs = heroSection.querySelectorAll('.dinee-hero-img');
            const eyebrows = heroSection.querySelectorAll('.dinee-hero-eyebrow');
            const titles = heroSection.querySelectorAll('.dinee-hero-title');
            const subtitles = heroSection.querySelectorAll('.dinee-hero-subtitle');
            const actions = heroSection.querySelectorAll('.dinee-hero-actions, .dinee-hero-cta');

            const tl = gsap.timeline({ defaults: { ease: 'power3.out' } });

            if (curtains.length && !mobile) {
                tl.fromTo(
                    curtains,
                    { scaleY: 1, transformOrigin: 'top center' },
                    { scaleY: 0, duration: 0.92, stagger: 0.08, ease: 'power4.inOut' },
                    0
                );
            }
            if (imgs.length) {
                tl.fromTo(
                    imgs,
                    { scale: mobile ? 1.04 : 1.09, opacity: 0.84 },
                    { scale: 1.0, opacity: 1, duration: mobile ? 0.9 : 1.35, clearProps: 'transform,opacity' },
                    0.04
                );
            }
            if (eyebrows.length) {
                tl.fromTo(
                    eyebrows,
                    { y: 14, opacity: 0 },
                    { y: 0, opacity: 1, duration: 0.65, clearProps: 'transform,opacity' },
                    0.24
                );
            }
            if (titles.length) {
                titles.forEach((titleEl) => {
                    const words = splitHeadingWords(titleEl);
                    if (words.length) {
                        tl.fromTo(
                            words,
                            { yPercent: 108, opacity: 0 },
                            {
                                yPercent: 0,
                                opacity: 1,
                                duration: mobile ? 0.72 : 0.92,
                                stagger: mobile ? 0.05 : 0.075,
                                ease: 'power3.out',
                                clearProps: 'transform,opacity'
                            },
                            0.32
                        );
                    } else {
                        tl.fromTo(
                            titleEl,
                            { y: 24, opacity: 0 },
                            { y: 0, opacity: 1, duration: 0.8, clearProps: 'transform,opacity' },
                            0.32
                        );
                    }
                });
            }
            if (subtitles.length) {
                tl.fromTo(
                    subtitles,
                    { y: 16, opacity: 0 },
                    { y: 0, opacity: 1, duration: 0.7, clearProps: 'transform,opacity' },
                    0.52
                );
            }
            if (actions.length) {
                tl.fromTo(
                    actions,
                    { y: 14, opacity: 0 },
                    { y: 0, opacity: 1, duration: 0.65, clearProps: 'transform,opacity' },
                    0.6
                );
            }

            // Subtle scroll parallax strictly on desktop (>= 768px) for 60fps mobile performance
            if (ScrollTrigger && !mobile) {
                const parallaxWraps = heroSection.querySelectorAll('.dinee-hero-parallax');
                if (parallaxWraps.length) {
                    gsap.to(parallaxWraps, {
                        yPercent: 8.5,
                        scale: 1.07,
                        ease: 'none',
                        scrollTrigger: {
                            trigger: heroSection,
                            start: 'top top',
                            end: 'bottom top',
                            scrub: 0.85
                        }
                    });
                }

                const heroCopy = heroSection.querySelectorAll('.dinee-hero-copy');
                if (heroCopy.length) {
                    gsap.to(heroCopy, {
                        y: -26,
                        opacity: 0.42,
                        ease: 'none',
                        scrollTrigger: {
                            trigger: heroSection,
                            start: 'top top',
                            end: 'bottom top',
                            scrub: 0.7
                        }
                    });
                }
            }
        }

        // Smooth glide into section beneath hero
        const heroNext = document.querySelector('[data-anim="hero-next"]');
        if (heroNext && ScrollTrigger) {
            gsap.fromTo(
                heroNext,
                { y: mobile ? 12 : 22 },
                {
                    y: 0,
                    duration: 0.75,
                    ease: 'power3.out',
                    clearProps: 'transform',
                    scrollTrigger: { trigger: heroNext, start: 'top 96%', once: true, fastScrollEnd: true }
                }
            );
        }

        // ------------------------------------------------------------------
        // 1B. COLLECTION EDITORIAL HERO (/events Category Header & Banner)
        // ------------------------------------------------------------------
        const collectionHero = document.querySelector('[data-anim="collection-hero"]');
        if (collectionHero) {
            const cTl = gsap.timeline({ defaults: { ease: 'power3.out' } });
            const cCrumb = collectionHero.querySelector('[data-anim="collection-crumb"]');
            const cEyebrow = collectionHero.querySelector('[data-anim="collection-eyebrow"]');
            const cTitle = collectionHero.querySelector('[data-anim="collection-title"]');
            const cSub = collectionHero.querySelector('[data-anim="collection-subtitle"]');
            const cMeta = collectionHero.querySelector('[data-anim="collection-meta"]');
            const cBannerImg = collectionHero.querySelector('.dinee-collection-banner img');

            if (cCrumb) cTl.fromTo(cCrumb, { y: 10, opacity: 0 }, { y: 0, opacity: 1, duration: 0.45, clearProps: 'transform,opacity' }, 0);
            if (cEyebrow) cTl.fromTo(cEyebrow, { y: 12, opacity: 0 }, { y: 0, opacity: 1, duration: 0.5, clearProps: 'transform,opacity' }, 0.06);
            if (cTitle) {
                const words = splitHeadingWords(cTitle);
                if (words.length) {
                    cTl.fromTo(
                        words,
                        { yPercent: 108, opacity: 0 },
                        { yPercent: 0, opacity: 1, duration: 0.72, stagger: 0.06, clearProps: 'transform,opacity' },
                        0.1
                    );
                }
            }
            if (cSub) cTl.fromTo(cSub, { y: 14, opacity: 0 }, { y: 0, opacity: 1, duration: 0.55, clearProps: 'transform,opacity' }, 0.22);
            if (cMeta) cTl.fromTo(cMeta, { y: 10, opacity: 0 }, { y: 0, opacity: 1, duration: 0.5, clearProps: 'transform,opacity' }, 0.3);
            if (cBannerImg) {
                cTl.fromTo(
                    cBannerImg,
                    { scale: 1.07, opacity: 0.75 },
                    { scale: 1.0, opacity: 1, duration: 0.95, clearProps: 'transform,opacity' },
                    0.05
                );
            }
        }

        // ------------------------------------------------------------------
        // 1C. PRODUCT DETAIL PAGE ENTRANCE (/events/{id})
        // ------------------------------------------------------------------
        const pdpGallery = document.querySelector('[data-anim="pdp-gallery"]');
        const pdpInfo = document.querySelector('[data-anim="pdp-info"]');
        if (pdpGallery || pdpInfo) {
            const pTl = gsap.timeline({ defaults: { ease: 'power3.out' } });
            if (pdpGallery) {
                pTl.fromTo(
                    pdpGallery,
                    { y: 16, opacity: 0 },
                    { y: 0, opacity: 1, duration: 0.7, clearProps: 'transform,opacity' },
                    0
                );
            }
            if (pdpInfo) {
                const infoBlocks = pdpInfo.querySelectorAll(':scope > div');
                if (infoBlocks.length) {
                    pTl.fromTo(
                        infoBlocks,
                        { y: 16, opacity: 0 },
                        { y: 0, opacity: 1, duration: 0.56, stagger: 0.06, clearProps: 'transform,opacity' },
                        0.08
                    );
                } else {
                    pTl.fromTo(pdpInfo, { y: 16, opacity: 0 }, { y: 0, opacity: 1, duration: 0.6, clearProps: 'transform,opacity' }, 0.08);
                }
            }
        }

        // ------------------------------------------------------------------
        // 2. SECTION HEADINGS & EDITORIAL HAIRLINES
        // ------------------------------------------------------------------
        document.querySelectorAll('[data-anim="divider-line"]').forEach((line) => {
            gsap.fromTo(
                line,
                { scaleX: 0 },
                Object.assign(
                    { scaleX: 1, duration: 0.85, ease: 'power3.out', clearProps: 'transform' },
                    triggerConfig(line, 'top 92%')
                )
            );
        });

        document.querySelectorAll('[data-anim="section-header"]').forEach((hdr) => {
            const headingEl = hdr.querySelector('[data-anim="split-heading"]');
            const eyebrow = hdr.querySelector('[data-anim="eyebrow"]');
            const cta = hdr.querySelector('[data-anim="section-cta"]');

            if (headingEl) {
                const words = splitHeadingWords(headingEl);
                const hdrTl = gsap.timeline(triggerConfig(hdr, 'top 90%'));
                if (eyebrow) {
                    hdrTl.fromTo(eyebrow, { y: 12, opacity: 0 }, { y: 0, opacity: 1, duration: 0.55, ease: 'power3.out', clearProps: 'transform,opacity' }, 0);
                }
                if (words.length) {
                    hdrTl.fromTo(
                        words,
                        { yPercent: 108, opacity: 0 },
                        { yPercent: 0, opacity: 1, duration: 0.72, stagger: 0.07, ease: 'power3.out', clearProps: 'transform,opacity' },
                        0.06
                    );
                }
                if (cta) {
                    hdrTl.fromTo(cta, { y: 12, opacity: 0 }, { y: 0, opacity: 1, duration: 0.55, ease: 'power3.out', clearProps: 'transform,opacity' }, 0.16);
                }
            } else {
                gsap.fromTo(
                    hdr,
                    { y: 18, opacity: 0 },
                    Object.assign({ y: 0, opacity: 1, duration: 0.62, ease: 'power3.out', clearProps: 'transform,opacity' }, triggerConfig(hdr, 'top 90%'))
                );
            }
        });

        // ------------------------------------------------------------------
        // 3. SHOP BY CATEGORY: Staggered Reveal + Inner Zoom Settle (GPU Only on Mobile)
        // ------------------------------------------------------------------
        const catGrid = document.querySelector('[data-anim="category-grid"]');
        if (catGrid) {
            const catCards = catGrid.querySelectorAll('.dinee-cat-card');
            const catMedias = catGrid.querySelectorAll('.dinee-cat-media');
            if (catCards.length) {
                const catTl = gsap.timeline(triggerConfig(catGrid, 'top 88%'));
                const fromVars = mobile ? { y: 20, opacity: 0 } : { y: 28, opacity: 0, scale: 0.985 };
                const toVars = {
                    y: 0,
                    opacity: 1,
                    scale: 1,
                    duration: mobile ? 0.55 : 0.78,
                    stagger: mobile ? 0.045 : 0.07,
                    ease: 'power3.out',
                    clearProps: 'transform,opacity'
                };
                catTl.fromTo(catCards, fromVars, toVars, 0);

                if (catMedias.length && !mobile) {
                    catTl.fromTo(
                        catMedias,
                        { scale: 1.08 },
                        {
                            scale: 1.0,
                            duration: 0.85,
                            stagger: 0.07,
                            ease: 'power3.out',
                            clearProps: 'transform'
                        },
                        0.04
                    );
                }
            }
        }

        // ------------------------------------------------------------------
        // 4. PRODUCT GRIDS (New Arrivals & Collections): Batched Fade-Up
        // ------------------------------------------------------------------
        document.querySelectorAll('[data-anim="product-grid"]').forEach((grid) => {
            const cards = Array.from(grid.querySelectorAll('.dinee-card'));
            if (!cards.length) return;

            if (ScrollTrigger && typeof ScrollTrigger.batch === 'function') {
                gsap.set(cards, { y: mobile ? 18 : 26, opacity: 0 });
                ScrollTrigger.batch(cards, {
                    start: 'top 92%',
                    once: true,
                    onEnter: (batch) => {
                        gsap.to(batch, {
                            y: 0,
                            opacity: 1,
                            duration: mobile ? 0.48 : 0.62,
                            stagger: mobile ? 0.045 : 0.07,
                            ease: 'power3.out',
                            overwrite: true,
                            clearProps: 'transform,opacity'
                        });
                    }
                });
            } else {
                gsap.fromTo(
                    cards,
                    { y: 24, opacity: 0 },
                    Object.assign({ y: 0, opacity: 1, duration: 0.6, stagger: 0.07, ease: 'power3.out', clearProps: 'transform,opacity' }, triggerConfig(grid, 'top 88%'))
                );
            }
        });

        // ------------------------------------------------------------------
        // 5. BEST SELLERS: Editorial Image Settle + Sequential Card Stagger
        // ------------------------------------------------------------------
        document.querySelectorAll('[data-anim="product-grid-editorial"]').forEach((grid) => {
            const cards = Array.from(grid.querySelectorAll('.dinee-card'));
            if (!cards.length) return;

            const animateBatch = (batch) => {
                gsap.to(batch, {
                    y: 0,
                    opacity: 1,
                    duration: mobile ? 0.48 : 0.65,
                    stagger: mobile ? 0.045 : 0.075,
                    ease: 'power3.out',
                    overwrite: true,
                    clearProps: 'transform,opacity'
                });
                if (!mobile) {
                    const links = batch.map((c) => c.querySelector('.dinee-card-media > a')).filter(Boolean);
                    if (links.length) {
                        gsap.fromTo(
                            links,
                            { scale: 1.06 },
                            { scale: 1.0, duration: 0.82, stagger: 0.075, ease: 'power3.out', clearProps: 'transform' }
                        );
                    }
                }
            };

            if (ScrollTrigger && typeof ScrollTrigger.batch === 'function') {
                gsap.set(cards, { y: mobile ? 18 : 26, opacity: 0 });
                ScrollTrigger.batch(cards, { start: 'top 92%', once: true, onEnter: animateBatch });
            } else {
                gsap.set(cards, { y: 24, opacity: 0 });
                animateBatch(cards);
            }
        });

        // ------------------------------------------------------------------
        // 6. FASHION CAMPAIGN BANNERS, EDITORIAL GALLERY & BRAND STORY
        // ------------------------------------------------------------------
        document.querySelectorAll('[data-anim="fashion-banner"], [data-anim="editorial-gallery"]').forEach((section) => {
            const curtains = section.querySelectorAll('.dinee-banner-curtain');
            const masks = section.querySelectorAll('.dinee-banner-mask');
            const parallaxEls = section.querySelectorAll('.dinee-parallax-media');
            const copyItems = section.querySelectorAll('[data-anim="banner-copy"]');
            const splitHead = section.querySelector(':scope > div [data-anim="split-heading"], .dinee-campaign-full [data-anim="split-heading"]');

            const sTl = gsap.timeline(triggerConfig(section, 'top 87%'));
            if (curtains.length && !mobile) {
                sTl.fromTo(curtains, { scaleY: 1, transformOrigin: 'top center' }, { scaleY: 0, duration: 0.82, stagger: 0.1, ease: 'power4.inOut' }, 0);
            }
            if (masks.length) {
                if (mobile) {
                    sTl.fromTo(masks, { y: 18, opacity: 0 }, { y: 0, opacity: 1, duration: 0.55, stagger: 0.08, ease: 'power3.out', clearProps: 'transform,opacity' }, 0);
                } else {
                    sTl.fromTo(
                        masks,
                        { opacity: 0.82, scale: 0.985 },
                        { opacity: 1, scale: 1, duration: 0.82, stagger: 0.09, ease: 'power3.out', clearProps: 'transform,opacity' },
                        0.04
                    );
                }
            }
            if (splitHead && !splitHead.closest('[data-anim="section-header"]')) {
                const words = splitHeadingWords(splitHead);
                if (words.length) {
                    sTl.fromTo(
                        words,
                        { yPercent: 108, opacity: 0 },
                        { yPercent: 0, opacity: 1, duration: 0.78, stagger: 0.07, ease: 'power3.out', clearProps: 'transform,opacity' },
                        0.1
                    );
                }
            }
            if (copyItems.length) {
                sTl.fromTo(
                    copyItems,
                    { y: 18, opacity: 0 },
                    { y: 0, opacity: 1, duration: 0.65, stagger: 0.075, ease: 'power3.out', clearProps: 'transform,opacity' },
                    0.16
                );
            }

            // Desktop-only scroll parallax on editorial banners for smooth mobile scrolling
            if (ScrollTrigger && !mobile && parallaxEls.length) {
                const offset = 6.5;
                parallaxEls.forEach((mediaEl) => {
                    gsap.fromTo(
                        mediaEl,
                        { yPercent: -offset },
                        {
                            yPercent: offset,
                            ease: 'none',
                            scrollTrigger: {
                                trigger: mediaEl.closest('.dinee-banner-mask') || section,
                                start: 'top bottom',
                                end: 'bottom top',
                                scrub: 0.85
                            }
                        }
                    );
                });
            }
        });

        // ------------------------------------------------------------------
        // 7. SUBTLE PAGE ENTRANCE, NEWSLETTER & GENERIC FADE-UP BLOCKS
        // ------------------------------------------------------------------
        const pageEnterBlocks = document.querySelectorAll('[data-anim="page-enter"]');
        if (pageEnterBlocks.length) {
            gsap.fromTo(
                pageEnterBlocks,
                { y: 16, opacity: 0 },
                {
                    y: 0,
                    opacity: 1,
                    duration: 0.56,
                    stagger: 0.07,
                    ease: 'power3.out',
                    clearProps: 'transform,opacity'
                }
            );
        }

        document.querySelectorAll('[data-anim="fade-up"]').forEach((block) => {
            gsap.fromTo(
                block,
                { y: 20, opacity: 0 },
                Object.assign({ y: 0, opacity: 1, duration: 0.65, ease: 'power2.out', clearProps: 'transform,opacity' }, triggerConfig(block, 'top 92%'))
            );
        });

        // ------------------------------------------------------------------
        // 8. FOOTER FADE-IN
        // ------------------------------------------------------------------
        const footer = document.querySelector('[data-anim="footer"]');
        if (footer) {
            const cols = footer.querySelectorAll('.dinee-footer-col');
            const bottom = footer.querySelector('.dinee-footer-bottom');
            const fTl = gsap.timeline(triggerConfig(footer, 'top 95%'));
            if (cols.length) {
                fTl.fromTo(
                    cols,
                    { y: 18, opacity: 0 },
                    { y: 0, opacity: 1, duration: 0.65, stagger: 0.075, ease: 'power2.out', clearProps: 'transform,opacity' },
                    0
                );
            }
            if (bottom) {
                fTl.fromTo(bottom, { y: 10, opacity: 0 }, { y: 0, opacity: 1, duration: 0.55, ease: 'power2.out', clearProps: 'transform,opacity' }, 0.16);
            }
        }

        // ------------------------------------------------------------------
        // 9. LAYOUT REFRESH & FAIL-SAFE VIEWPORT VISIBILITY GUARD
        // ------------------------------------------------------------------
        if (ScrollTrigger) {
            window.addEventListener('load', () => ScrollTrigger.refresh(), { once: true });
            if (document.fonts && document.fonts.ready) {
                document.fonts.ready.then(() => ScrollTrigger.refresh()).catch(() => {});
            }

            const revealVisibleSafety = () => {
                const vh = window.innerHeight || 800;
                const selectors = [
                    '[data-anim="section-header"]',
                    '[data-anim="eyebrow"]',
                    '[data-anim="section-cta"]',
                    '[data-anim="collection-hero"] *',
                    '[data-anim="pdp-gallery"]',
                    '[data-anim="pdp-info"] > div',
                    '.dinee-word-inner',
                    '[data-anim="category-grid"] .dinee-cat-card',
                    '[data-anim="product-grid"] .dinee-card',
                    '[data-anim="product-grid-editorial"] .dinee-card',
                    '[data-anim="banner-copy"]',
                    '[data-anim="fade-up"]',
                    '.dinee-footer-col',
                    '.dinee-footer-bottom'
                ].join(', ');

                document.querySelectorAll(selectors).forEach((el) => {
                    if (el.closest && el.closest('.dinee-hero-slide:not(.is-active)')) return;
                    const rect = el.getBoundingClientRect();
                    if (rect.top < vh * 0.98 && rect.bottom > -40 && parseFloat(getComputedStyle(el).opacity) < 0.15) {
                        gsap.to(el, {
                            opacity: 1,
                            y: 0,
                            yPercent: 0,
                            scale: 1,
                            duration: 0.42,
                            overwrite: true,
                            clearProps: 'transform,opacity'
                        });
                    }
                });

                document.querySelectorAll('.dinee-banner-curtain, .dinee-hero-curtain').forEach((curtain) => {
                    const rect = curtain.getBoundingClientRect();
                    if (rect.top < vh * 0.95) {
                        const m = getComputedStyle(curtain).transform;
                        if (m && m !== 'none' && !m.includes(', 0,')) {
                            gsap.to(curtain, { scaleY: 0, duration: 0.4, ease: 'power3.out' });
                        }
                    }
                });
            };

            let safetyTick = false;
            window.addEventListener('scroll', () => {
                if (!safetyTick) {
                    safetyTick = true;
                    requestAnimationFrame(() => {
                        safetyTick = false;
                        revealVisibleSafety();
                    });
                }
            }, { passive: true });
            setTimeout(revealVisibleSafety, 1100);
        }

        document.documentElement.setAttribute('data-dinee-anim', 'gsap');
        return true;
    }

    /**
     * Native IntersectionObserver + CSS fallback if GSAP CDN is unavailable
     */
    function initFallbackObserverAnimations() {
        document.documentElement.classList.add('dinee-io-ready');
        document.documentElement.setAttribute('data-dinee-anim', 'css-io');

        const targets = document.querySelectorAll(
            [
                '[data-anim="section-header"]',
                '[data-anim="category-grid"] .dinee-cat-card',
                '[data-anim="product-grid"] .dinee-card',
                '[data-anim="product-grid-editorial"] .dinee-card',
                '[data-anim="fashion-banner"]',
                '[data-anim="editorial-gallery"]',
                '[data-anim="fade-up"]',
                '.dinee-footer-col',
                '.dinee-footer-bottom'
            ].join(', ')
        );

        if (!('IntersectionObserver' in window)) {
            targets.forEach((el) => el.classList.add('dinee-inview'));
            return;
        }

        const observer = new IntersectionObserver(
            (entries, obs) => {
                entries.forEach((entry) => {
                    if (entry.isIntersecting) {
                        entry.target.classList.add('dinee-inview');
                        obs.unobserve(entry.target);
                    }
                });
            },
            { threshold: 0.06, rootMargin: '0px 0px -24px 0px' }
        );

        targets.forEach((el, idx) => {
            el.classList.add('dinee-io-item');
            el.style.transitionDelay = `${(idx % 4) * 60}ms`;
            observer.observe(el);
        });
    }

    /**
     * Smooth staggered entrance for slide-out drawers & modals
     */
    function animateDrawerItems(drawerEl, itemSelector) {
        if (!drawerEl || prefersReducedMotion()) return;
        const items = drawerEl.querySelectorAll(itemSelector);
        if (!items.length) return;
        if (window.gsap) {
            window.gsap.fromTo(
                items,
                { y: 11, opacity: 0 },
                { y: 0, opacity: 1, duration: 0.34, stagger: 0.032, ease: 'power3.out', overwrite: true, clearProps: 'transform,opacity' }
            );
        }
    }

    function revealPanel(panelEl) {
        if (!panelEl || prefersReducedMotion()) return;
        if (window.gsap) {
            window.gsap.fromTo(
                panelEl,
                { y: 12, opacity: 0 },
                { y: 0, opacity: 1, duration: 0.36, ease: 'power3.out', overwrite: true, clearProps: 'transform,opacity' }
            );
        }
    }

    function initDrawerAndModalObservers() {
        if (typeof MutationObserver === 'undefined' || prefersReducedMotion()) return;

        const watchDrawer = (id, selector) => {
            const el = document.getElementById(id);
            if (!el) return;
            let wasClosed = el.className.includes('translate-x-');
            const obs = new MutationObserver(() => {
                const isClosed = el.className.includes('translate-x-');
                if (wasClosed && !isClosed) {
                    animateDrawerItems(el, selector);
                }
                wasClosed = isClosed;
            });
            obs.observe(el, { attributes: true, attributeFilter: ['class'] });
        };

        const watchModal = (id) => {
            const el = document.getElementById(id);
            if (!el) return;
            let wasOpen = el.classList.contains('opacity-100');
            const obs = new MutationObserver(() => {
                const isOpen = el.classList.contains('opacity-100');
                if (!wasOpen && isOpen) {
                    animateModalOpen(el);
                }
                wasOpen = isOpen;
            });
            obs.observe(el, { attributes: true, attributeFilter: ['class'] });
        };

        watchDrawer('bagDrawer', '.dinee-cart-item-row, #freeShippingBanner, #bagSuggestionsSection');
        watchDrawer('mobileDrawer', 'a, .dinee-mobile-nav-group');
        watchDrawer('filterDrawer', '#filterForm > div');
        watchDrawer('wishlistDrawer', '#wishlistDrawerItems > div');
        watchModal('quickViewModal');
        watchModal('searchModal');
    }

    function boot() {
        initStickyHeader();
        initMegaMenu();
        initAnnouncementRotator();
        initActiveCategoryTabScroll();
        initProductCardMedia();
        initDrawerAndModalObservers();
        initKeyboardDismiss();

        if (prefersReducedMotion()) {
            document.documentElement.setAttribute('data-dinee-anim', 'reduced-motion');
            document.querySelectorAll('.dinee-hero-curtain, .dinee-banner-curtain').forEach((c) => {
                c.style.display = 'none';
            });
            initCinematicHeroSlider(true);
            return;
        }

        let usedGsap = false;
        try {
            usedGsap = initGsapAnimations();
        } catch (err) {
            console.warn('LUNVA animation fallback engaged:', err);
            usedGsap = false;
        }

        if (!usedGsap) {
            initCinematicHeroSlider(false);
            initFallbackObserverAnimations();
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', boot);
    } else {
        boot();
    }

    window.DineeAnim = {
        popWishlist,
        feedbackAddToBag,
        initProductCardMedia,
        animateDrawerItems,
        animateGridReflow,
        animateModalOpen,
        revealPanel
    };
})(window, document);
