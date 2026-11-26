/**
 * LUNVA — Modern Editorial Luxury Commerce Engine
 * Powers Advanced Search, Stock-Validated Slide-Out Shopping Bag,
 * Multi-Angle Quick View, Header Mini-Cart, and Personalized Recommendations.
 * Strictly grounded in real Spring Boot + MySQL inventory data.
 */
(function (window, document) {
    'use strict';

    const RECENT_KEY = 'dinee_recently_viewed';
    const SEARCH_HISTORY_KEY = 'dinee_recent_searches';
    const FALLBACK_IMG = '/images/lunva-image-required.svg';

    function formatLkr(amount) {
        return 'LKR ' + Number(amount || 0).toLocaleString('en-US', {
            minimumFractionDigits: 2,
            maximumFractionDigits: 2
        });
    }

    function escapeHtml(str) {
        return String(str || '')
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function readCart() {
        try {
            const raw = JSON.parse(localStorage.getItem('dinee_cart') || '[]');
            return Array.isArray(raw) ? raw : [];
        } catch (e) {
            return [];
        }
    }

    function saveCart(nextCart) {
        localStorage.setItem('dinee_cart', JSON.stringify(nextCart));
        if (Array.isArray(window.cart)) {
            window.cart.length = 0;
            nextCart.forEach(c => window.cart.push(c));
        }
    }

    /* =========================================================================
       1. RECENTLY VIEWED & PERSONALIZED TRACKING
       ========================================================================= */
    function getRecentlyViewedIds() {
        try {
            const raw = JSON.parse(localStorage.getItem(RECENT_KEY) || '[]');
            return Array.isArray(raw) ? raw.map(x => Number(x.id || x)).filter(Boolean) : [];
        } catch (e) {
            return [];
        }
    }

    function recordRecentlyViewed(product) {
        if (!product || !product.id) return;
        const pid = Number(product.id);
        if (!pid) return;
        try {
            let list = JSON.parse(localStorage.getItem(RECENT_KEY) || '[]');
            if (!Array.isArray(list)) list = [];
            list = list.filter(item => Number(item.id || item) !== pid);
            list.unshift({
                id: pid,
                name: product.name || '',
                price: Number(product.price) || 0,
                image: product.image || FALLBACK_IMG,
                category: product.category || 'Collection',
                viewedAt: Date.now()
            });
            if (list.length > 12) list = list.slice(0, 12);
            localStorage.setItem(RECENT_KEY, JSON.stringify(list));
        } catch (ignored) {}
    }

    function getWishlistIds() {
        try {
            const w = JSON.parse(localStorage.getItem('dinee_wishlist') || '[]');
            return Array.isArray(w) ? w.map(i => Number(i.id)).filter(Boolean) : [];
        } catch (e) {
            return [];
        }
    }

    /* =========================================================================
       2. ADVANCED PRODUCT SEARCH (AUTOCOMPLETE + IMAGE RESULTS + CATEGORIES)
       ========================================================================= */
    function getRecentSearches() {
        try {
            const arr = JSON.parse(localStorage.getItem(SEARCH_HISTORY_KEY) || '[]');
            return Array.isArray(arr) ? arr.slice(0, 5) : [];
        } catch (e) {
            return [];
        }
    }

    function saveRecentSearch(term) {
        const clean = (term || '').trim();
        if (clean.length < 2) return;
        let list = getRecentSearches().filter(t => t.toLowerCase() !== clean.toLowerCase());
        list.unshift(clean);
        localStorage.setItem(SEARCH_HISTORY_KEY, JSON.stringify(list.slice(0, 6)));
    }

    function renderAdvancedSearch(query) {
        const container = document.getElementById('searchSuggestionsContainer');
        if (!container) return;

        fetch(`/api/search/advanced?q=${encodeURIComponent(query || '')}`)
            .then(res => res.json())
            .then(data => {
                const products = data.products || [];
                const categories = data.categories || [];
                const popular = data.popularTerms || [];
                const recent = getRecentSearches();
                const qTrim = (query || '').trim();

                let html = '';

                if (categories.length > 0) {
                    html += `
                        <div class="pb-3.5 mb-3 border-b border-[#E8E5E0]">
                            <span class="block text-[0.58rem] uppercase tracking-[0.22em] text-gold-dark font-semibold mb-2">
                                ${qTrim ? 'Matching Departments' : 'Recommended Collections'}
                            </span>
                            <div class="flex flex-wrap gap-1.5">
                                ${categories.map(c => `
                                    <a href="${escapeHtml(c.url)}" class="px-3 py-1 bg-ivory hover:bg-noir hover:text-white border border-[#E8E5E0] text-[0.64rem] uppercase tracking-[0.14em] font-medium text-noir transition-colors inline-flex items-center gap-1.5">
                                        <span>${escapeHtml(c.name)}</span>
                                        <span class="opacity-60 text-[0.58rem]">${c.count}</span>
                                    </a>
                                `).join('')}
                            </div>
                        </div>
                    `;
                }

                if (!qTrim && (recent.length > 0 || popular.length > 0)) {
                    html += `
                        <div class="pb-3.5 mb-3 border-b border-[#E8E5E0] flex flex-wrap items-center gap-1.5">
                            <span class="text-[0.58rem] uppercase tracking-[0.2em] text-muted font-semibold mr-1">${recent.length ? 'Recent:' : 'Trending:'}</span>
                            ${(recent.length ? recent : popular).map(term => `
                                <button type="button" onclick="window.DineeCommerce.applySearchTerm('${escapeHtml(term)}')"
                                        class="px-2.5 py-0.5 text-[0.65rem] bg-white hover:bg-ivory border border-[#E8E5E0] text-charcoal transition-colors">
                                    ${escapeHtml(term)}
                                </button>
                            `).join('')}
                        </div>
                    `;
                }

                if (products.length === 0) {
                    html += `<div class="py-8 text-center text-xs text-muted">No garments match "<strong>${escapeHtml(qTrim)}</strong>". Try "Silk", "Dresses", "Linen", or "Denim".</div>`;
                } else {
                    html += `
                        <div class="text-[0.58rem] uppercase tracking-[0.2em] text-muted font-semibold mb-2">
                            ${qTrim ? `Top Matches (${data.totalMatches})` : 'Featured Pieces'}
                        </div>
                        <div class="divide-y divide-[#F0EDE8]">
                            ${products.map(p => {
                                const swatches = (p.variants || []).map(v => `
                                    <span class="inline-block w-2.5 h-2.5 rounded-full border border-[#CFCAC2]" style="background:${escapeHtml(v.colorHex || '#171717')}" title="${escapeHtml(v.colorName)}"></span>
                                `).join('');
                                return `
                                    <a href="/events/${p.id}" onclick="window.DineeCommerce.saveRecentSearch('${escapeHtml(qTrim || p.name)}')"
                                       class="flex items-center gap-3.5 py-2.5 px-2 hover:bg-ivory transition-colors group">
                                        <img src="${escapeHtml(p.image || FALLBACK_IMG)}" alt="${escapeHtml(p.name)}" class="w-12 aspect-[3/4] object-cover object-top border border-[#E8E5E0] shrink-0 bg-ivory"/>
                                        <div class="flex-1 min-w-0">
                                            <div class="flex items-center gap-2">
                                                <span class="text-[0.58rem] uppercase tracking-[0.16em] text-gold-dark font-semibold">${escapeHtml(p.category || 'Collection')}</span>
                                                ${p.draft ? '<span class="text-[0.54rem] text-gold-dark font-semibold">• Draft Preview</span>' : (p.isAvailable ? '<span class="text-[0.54rem] text-emerald-700 font-semibold">• In Stock</span>' : '<span class="text-[0.54rem] text-red-600 font-semibold">• Sold Out</span>')}
                                            </div>
                                            <h4 class="font-sans text-xs font-medium text-noir group-hover:text-gold-dark truncate m-0">${escapeHtml(p.name)}</h4>
                                            <div class="flex items-center gap-3 mt-1">
                                                <span class="text-xs font-semibold text-noir">${formatLkr(p.price)}</span>
                                                ${swatches ? `<span class="flex items-center gap-1">${swatches}</span>` : ''}
                                            </div>
                                        </div>
                                        <i class="fa-solid fa-arrow-right text-[0.62rem] text-muted group-hover:text-noir group-hover:translate-x-0.5 transition-all"></i>
                                    </a>
                                `;
                            }).join('')}
                        </div>
                    `;

                    if (qTrim && data.totalMatches > 0) {
                        html += `
                            <div class="pt-3 mt-2 border-t border-[#E8E5E0] text-center">
                                <a href="/events?searchTerm=${encodeURIComponent(qTrim)}" onclick="window.DineeCommerce.saveRecentSearch('${escapeHtml(qTrim)}')"
                                   class="dinee-btn dinee-btn-noir w-full py-2.5 text-[0.66rem]">
                                    View All ${data.totalMatches} Results for "${escapeHtml(qTrim)}"
                                </a>
                            </div>
                        `;
                    }
                }

                container.innerHTML = html;
                if (window.DineeAnim && typeof window.DineeAnim.animateDrawerItems === 'function') {
                    window.DineeAnim.animateDrawerItems(container, 'a');
                }
            })
            .catch(() => {});
    }

    function applySearchTerm(term) {
        const input = document.getElementById('searchInputField');
        if (input) {
            input.value = term;
            input.focus();
            renderAdvancedSearch(term);
        }
    }

    function initAdvancedSearch() {
        const input = document.getElementById('searchInputField');
        if (!input || input.dataset.advBound === 'true') return;
        input.dataset.advBound = 'true';

        window.fetchSearchResults = renderAdvancedSearch;

        input.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                const q = input.value.trim();
                if (q) {
                    saveRecentSearch(q);
                    window.location.href = `/events?searchTerm=${encodeURIComponent(q)}`;
                }
            } else if (e.key === 'Escape' && typeof window.closeSearchModal === 'function') {
                window.closeSearchModal();
            }
        });
    }

    /* =========================================================================
       3. PREMIUM SLIDE-OUT EDITORIAL SHOPPING BAG DRAWER
       ========================================================================= */
    let bagValidationTimer = null;

    function syncDrawerTotalsAndProgress(currentCart, targetThreshold) {
        const target = Number(targetThreshold || 15000);
        const totalItems = currentCart.reduce((acc, i) => acc + (i.quantity || 1), 0);
        const subtotal = currentCart.reduce((acc, i) => acc + (Number(i.price || 0) * (i.quantity || 1)), 0);
        const pct = Math.min(100, Math.round((subtotal / target) * 100));

        const totalDisplay = document.getElementById('bagTotalDisplay');
        if (totalDisplay) totalDisplay.textContent = formatLkr(subtotal);

        ['bagCountBadge', 'mobileBagBadge', 'accountBagBadge'].forEach((id) => {
            const el = document.getElementById(id);
            if (el) el.textContent = String(totalItems);
        });

        const noticeText = document.getElementById('shippingNoticeText');
        const noticePct = document.getElementById('shippingNoticePercent');
        const bar = document.getElementById('shippingProgressBar');
        if (noticeText) {
            noticeText.textContent = subtotal >= target
                ? 'Complimentary islandwide courier unlocked'
                : `Add ${formatLkr(target - subtotal)} for complimentary courier`;
        }
        if (noticePct) noticePct.textContent = subtotal >= target ? 'FREE' : `${pct}%`;
        if (bar) bar.style.width = `${pct}%`;
    }

    function enhanceEditorialBagDrawer() {
        const bagDrawer = document.getElementById('bagDrawer');
        const container = document.getElementById('bagItemsContainer');
        if (!bagDrawer || !container) return;

        bagDrawer.classList.add('dinee-editorial-bag-drawer');

        const currentCart = readCart();
        const subtotal = currentCart.reduce((acc, i) => acc + (Number(i.price || 0) * (i.quantity || 1)), 0);
        const target = 15000;
        const pct = Math.min(100, Math.round((subtotal / target) * 100));

        // Free courier progress indicator above items
        let banner = document.getElementById('freeShippingBanner');
        if (!banner && container.parentElement) {
            banner = document.createElement('div');
            banner.id = 'freeShippingBanner';
            banner.className = 'bg-ivory border border-[#E8E5E0] px-3.5 py-3 mb-4 text-xs shrink-0';
            banner.innerHTML = `
                <div class="flex justify-between items-center gap-2 text-[0.6rem] uppercase tracking-[0.14em] text-muted mb-2">
                    <span id="shippingNoticeText" class="text-noir font-medium truncate"></span>
                    <span id="shippingNoticePercent" class="font-semibold text-gold-dark shrink-0"></span>
                </div>
                <div class="w-full bg-[#E8E5E0] h-1 overflow-hidden">
                    <div id="shippingProgressBar" class="bg-noir h-full transition-all duration-500" style="width:${pct}%"></div>
                </div>
            `;
            container.parentElement.insertBefore(banner, container);
        }

        if (currentCart.length === 0) {
            if (banner) banner.classList.add('hidden');
            container.innerHTML = `
                <div class="my-auto py-12 px-4 text-center">
                    <div class="w-14 h-14 border border-[#E8E5E0] bg-ivory flex items-center justify-center mx-auto mb-5 text-noir/45">
                        <i class="fa-solid fa-bag-shopping text-xl"></i>
                    </div>
                    <span class="text-[0.58rem] uppercase tracking-[0.26em] text-gold-dark font-semibold block mb-1.5">LUNVA Bag</span>
                    <h3 class="font-editorial text-2xl font-normal text-noir mb-2">Your Bag is Empty</h3>
                    <p class="text-xs text-muted font-light leading-relaxed max-w-xs mx-auto mb-6">
                        Discover refined silhouettes in Mulberry silk, breathable linen, and tailored separates.
                    </p>
                    <div class="flex flex-col gap-2 max-w-[220px] mx-auto">
                        <a href="/events?category=New+Arrivals" onclick="if(typeof closeBag==='function') closeBag();" class="dinee-btn dinee-btn-noir w-full py-2.5 text-[0.62rem]">Shop New Arrivals</a>
                        <a href="/events" onclick="if(typeof closeBag==='function') closeBag();" class="dinee-btn dinee-btn-outline w-full py-2.5 text-[0.62rem]">Explore Collections</a>
                    </div>
                </div>
            `;
        } else {
            if (banner) banner.classList.remove('hidden');
            container.innerHTML = currentCart.map((item, idx) => {
                const qty = item.quantity || 1;
                const price = Number(item.price || 0);
                const isPending = String(item.image || '').includes('lunva-image-required') || String(item.image || '').includes('dinee-image-pending');
                return `
                    <div class="dinee-cart-item-row bg-white border border-[#E8E5E0] hover:border-[#D4CFC7] p-3.5" data-cart-row="${idx}">
                        <div class="flex items-start gap-3.5">
                            <a href="/events/${item.id}" class="w-20 aspect-[3/4] shrink-0 bg-ivory border border-[#E8E5E0] overflow-hidden block group">
                                <img src="${escapeHtml(item.image || FALLBACK_IMG)}"
                                     alt="${escapeHtml(item.name)}"
                                     onerror="this.src='${FALLBACK_IMG}'; this.classList.add('dinee-img-pending');"
                                     class="w-full h-full object-cover object-top group-hover:scale-105 transition-transform duration-500 ${isPending ? 'dinee-img-pending' : ''}"/>
                            </a>
                            <div class="flex-1 min-w-0 flex flex-col justify-between min-h-[106px]">
                                <div>
                                    <div class="flex items-start justify-between gap-2 pb-1.5">
                                        <a href="/events/${item.id}" class="font-sans text-[0.76rem] font-medium text-noir hover:text-gold-dark line-clamp-2 leading-snug">
                                            ${escapeHtml(item.name)}
                                        </a>
                                        <button type="button" onclick="window.DineeCommerce.animatedRemoveCartItem(${idx}, this)"
                                                class="text-muted hover:text-noir text-xs p-0.5 shrink-0 transition-colors"
                                                title="Remove item" aria-label="Remove ${escapeHtml(item.name)}">
                                            <i class="fa-solid fa-xmark"></i>
                                        </button>
                                    </div>
                                    <div class="flex flex-wrap items-center gap-1.5 mb-2.5">
                                        <span class="px-2 py-0.5 bg-ivory border border-[#E8E5E0] text-[0.58rem] uppercase tracking-[0.14em] text-noir font-medium">Size ${escapeHtml(item.size || 'M')}</span>
                                        <span class="px-2 py-0.5 bg-ivory border border-[#E8E5E0] text-[0.58rem] uppercase tracking-[0.14em] text-muted">${escapeHtml(item.color || 'Signature')}</span>
                                    </div>
                                </div>

                                <div class="pt-2 border-t border-[#F0EDE8] space-y-2">
                                    <div class="flex items-center justify-between gap-2">
                                        <div class="inline-flex items-center border border-[#E8E5E0] bg-white">
                                            <button type="button" onclick="window.DineeCommerce.stepDrawerQty(${idx}, -1)"
                                                    class="w-6 h-6 text-noir hover:bg-noir hover:text-white transition-colors flex items-center justify-center text-xs"
                                                    aria-label="Decrease quantity">&minus;</button>
                                            <span class="dinee-qty-val font-medium text-[0.72rem] min-w-[24px] text-center text-noir" data-qty-idx="${idx}">${qty}</span>
                                            <button type="button" onclick="window.DineeCommerce.stepDrawerQty(${idx}, 1)"
                                                    class="w-6 h-6 text-noir hover:bg-noir hover:text-white transition-colors flex items-center justify-center text-xs"
                                                    aria-label="Increase quantity">+</button>
                                        </div>
                                        <span class="font-sans font-semibold text-noir text-[0.78rem] shrink-0">${formatLkr(price * qty)}</span>
                                    </div>
                                    <div class="flex items-center justify-between">
                                        <button type="button" onclick="window.DineeCommerce.moveCartItemToWishlist(${idx})"
                                                class="text-[0.58rem] uppercase tracking-[0.14em] text-muted hover:text-gold-dark font-medium inline-flex items-center gap-1 transition-colors">
                                            <i class="fa-regular fa-heart text-[0.6rem]"></i> Save to Wishlist
                                        </button>
                                        <button type="button" onclick="window.DineeCommerce.animatedRemoveCartItem(${idx}, this)"
                                                class="text-[0.58rem] uppercase tracking-[0.14em] text-muted hover:text-red-700 font-medium transition-colors">
                                            Remove
                                        </button>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                `;
            }).join('');
        }

        syncDrawerTotalsAndProgress(currentCart, target);

        // Add subtle secondary links only on legacy drawers that don't already link to /cart
        const checkoutLink = bagDrawer.querySelector('a[href="/checkout"], a[href="/book"]');
        const hasFullCartLink = Boolean(bagDrawer.querySelector('a[href="/cart"]'));
        if (checkoutLink && !hasFullCartLink && !bagDrawer.querySelector('#bagEditorialSubActions')) {
            const subRow = document.createElement('div');
            subRow.id = 'bagEditorialSubActions';
            subRow.className = 'grid grid-cols-2 gap-2 mt-2';
            subRow.innerHTML = `
                <a href="/cart" class="py-2.5 border border-noir text-noir hover:bg-noir hover:text-white text-center text-[0.62rem] font-semibold uppercase tracking-[0.16em] transition-colors">
                    View Full Bag
                </a>
                <button type="button" onclick="if(typeof closeBag==='function') closeBag();" class="py-2.5 border border-[#E8E5E0] hover:border-noir text-muted hover:text-noir text-center text-[0.62rem] font-medium uppercase tracking-[0.14em] transition-colors">
                    Continue
                </button>
            `;
            checkoutLink.insertAdjacentElement('afterend', subRow);
        }
    }

    function stepDrawerQty(idx, delta) {
        if (typeof window.changeBagQty === 'function') {
            window.changeBagQty(idx, delta);
        } else {
            const c = readCart();
            if (!c[idx]) return;
            c[idx].quantity = (c[idx].quantity || 1) + delta;
            if (c[idx].quantity <= 0) c.splice(idx, 1);
            saveCart(c);
            if (typeof window.updateCartUI === 'function') window.updateCartUI();
            else enhanceEditorialBagDrawer();
        }
        const qtyEl = document.querySelector(`[data-qty-idx="${idx}"]`);
        if (qtyEl) {
            qtyEl.classList.remove('dinee-qty-bump');
            void qtyEl.offsetWidth;
            qtyEl.classList.add('dinee-qty-bump');
        }
    }

    function animatedRemoveCartItem(idx, btn) {
        const row = btn ? btn.closest('.dinee-cart-item-row') : null;
        const doRemove = () => {
            if (typeof window.removeFromBag === 'function') {
                window.removeFromBag(idx);
            } else {
                const c = readCart();
                c.splice(idx, 1);
                saveCart(c);
                enhanceEditorialBagDrawer();
                renderHeaderDropdownCart();
            }
        };
        if (row) {
            row.classList.add('removing');
            setTimeout(doRemove, 220);
        } else {
            doRemove();
        }
    }

    function moveCartItemToWishlist(idx) {
        const currentCart = readCart();
        const item = currentCart[idx];
        if (!item) return;

        let wishlist = [];
        try { wishlist = JSON.parse(localStorage.getItem('dinee_wishlist') || '[]'); } catch (e) { wishlist = []; }
        if (!wishlist.some(w => String(w.id) === String(item.id))) {
            wishlist.push({
                id: item.id,
                name: item.name,
                price: Number(item.price || 0),
                image: item.image || FALLBACK_IMG
            });
            localStorage.setItem('dinee_wishlist', JSON.stringify(wishlist));
        }

        if (typeof window.removeFromBag === 'function') {
            window.removeFromBag(idx);
        } else {
            currentCart.splice(idx, 1);
            saveCart(currentCart);
            enhanceEditorialBagDrawer();
            renderHeaderDropdownCart();
        }
        if (typeof window.syncWishlistUI === 'function') window.syncWishlistUI();
        if (typeof window.syncDetailWishlist === 'function') window.syncDetailWishlist();
        if (typeof window.showDineeToast === 'function') {
            window.showDineeToast(`Saved '${item.name}' to your Wishlist`);
        }
    }

    function syncCartValidationAndSuggestions() {
        const bagDrawer = document.getElementById('bagDrawer');
        if (!bagDrawer) return;

        enhanceEditorialBagDrawer();

        const itemsHost = document.getElementById('bagItemsContainer');
        let warnBox = document.getElementById('bagStockWarnings');
        if (!warnBox && itemsHost && itemsHost.parentElement) {
            warnBox = document.createElement('div');
            warnBox.id = 'bagStockWarnings';
            warnBox.className = 'hidden mb-3 p-2.5 bg-amber-50 border border-amber-200 text-amber-900 text-[0.66rem] leading-snug shrink-0';
            itemsHost.parentElement.insertBefore(warnBox, itemsHost);
        }

        let suggestHost = document.getElementById('bagSuggestionsSection');
        if (!suggestHost && itemsHost && itemsHost.parentElement) {
            suggestHost = document.createElement('div');
            suggestHost.id = 'bagSuggestionsSection';
            suggestHost.className = 'mt-3 pt-3 border-t border-[#E8E5E0] hidden shrink-0';
            itemsHost.parentElement.appendChild(suggestHost);
        }

        clearTimeout(bagValidationTimer);
        bagValidationTimer = setTimeout(() => {
            const currentCart = readCart();
            fetch('/api/cart/validate-and-suggest', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ items: currentCart })
            })
            .then(res => res.json())
            .then(data => {
                if (warnBox) {
                    if (data.warnings && data.warnings.length > 0) {
                        warnBox.innerHTML = `<div class="font-semibold uppercase tracking-[0.14em] text-[0.58rem] mb-1"><i class="fa-solid fa-triangle-exclamation mr-1"></i>Stock Notice</div>` +
                            data.warnings.map(w => `<div>• ${escapeHtml(w)}</div>`).join('');
                        warnBox.classList.remove('hidden');
                    } else {
                        warnBox.classList.add('hidden');
                    }
                }

                // Sync authoritative catalog prices, stock caps, and verified product images
                const validated = Array.isArray(data.items) ? data.items : (Array.isArray(data.hydratedItems) ? data.hydratedItems : []);
                if (validated.length > 0 && validated.length === currentCart.length) {
                    let changed = false;
                    validated.forEach((vItem, idx) => {
                        if (typeof vItem.maxQuantity === 'number' && vItem.maxQuantity > 0 && currentCart[idx].quantity > vItem.maxQuantity) {
                            currentCart[idx].quantity = vItem.maxQuantity;
                            changed = true;
                        }
                        const livePrice = Number(vItem.price != null ? vItem.price : currentCart[idx].price);
                        if (!Number.isNaN(livePrice) && livePrice > 0 && Number(currentCart[idx].price) !== livePrice) {
                            currentCart[idx].price = livePrice;
                            changed = true;
                        }
                        if (vItem.image && currentCart[idx].image !== vItem.image) {
                            currentCart[idx].image = vItem.image;
                            changed = true;
                        }
                        if (vItem.variantId && currentCart[idx].variantId !== vItem.variantId) {
                            currentCart[idx].variantId = vItem.variantId;
                            changed = true;
                        }
                    });
                    if (changed) {
                        saveCart(currentCart);
                        enhanceEditorialBagDrawer();
                        renderHeaderDropdownCart();
                    }
                }

                syncDrawerTotalsAndProgress(currentCart, data.freeDeliveryThreshold || 15000);

                if (suggestHost && Array.isArray(data.suggestedProducts) && data.suggestedProducts.length > 0) {
                    suggestHost.classList.remove('hidden');
                    suggestHost.innerHTML = `
                        <div class="flex items-center justify-between mb-2">
                            <span class="text-[0.58rem] uppercase tracking-[0.2em] text-gold-dark font-semibold">Complete the Look</span>
                            <span class="text-[0.58rem] text-muted">Curated Pairings</span>
                        </div>
                        <div class="flex gap-2.5 overflow-x-auto pb-1 scrollbar-none">
                            ${data.suggestedProducts.map(p => `
                                <div class="w-44 shrink-0 border border-[#E8E5E0] bg-ivory p-2 flex items-center gap-2.5">
                                    <a href="/events/${p.id}" class="shrink-0 w-10 aspect-[3/4] overflow-hidden bg-white border border-[#E8E5E0] block">
                                        <img src="${escapeHtml(p.image || FALLBACK_IMG)}" alt="${escapeHtml(p.name)}" class="w-full h-full object-cover object-top"/>
                                    </a>
                                    <div class="min-w-0 flex-1">
                                        <a href="/events/${p.id}" class="text-[0.64rem] font-medium text-noir hover:text-gold-dark block truncate">${escapeHtml(p.name)}</a>
                                        <div class="text-[0.62rem] font-semibold text-noir mt-0.5">${formatLkr(p.price)}</div>
                                        <button type="button"
                                                onclick="window.DineeCommerce.quickAddSuggestion(${p.id}, '${escapeHtml(p.name)}', ${Number(p.price || 0)}, '${escapeHtml(p.image || FALLBACK_IMG)}', '${escapeHtml(p.defaultColor || 'Signature')}')"
                                                class="mt-1 text-[0.56rem] uppercase tracking-[0.16em] font-semibold text-gold-dark hover:text-noir transition-colors">
                                            + Add
                                        </button>
                                    </div>
                                </div>
                            `).join('')}
                        </div>
                    `;
                }
            })
            .catch(() => {});
        }, 140);
    }

    function quickAddSuggestion(id, name, price, image, color) {
        if (typeof window.addToCart === 'function') {
            window.addToCart(id, name, price, image, 'M', color || 'Signature');
        } else {
            const c = readCart();
            const col = color || 'Signature';
            const existing = c.find(i => String(i.id) === String(id) && (i.size || 'M') === 'M' && (i.color || 'Signature') === col);
            if (existing) existing.quantity = Math.min(10, (existing.quantity || 1) + 1);
            else c.push({ id, name, price: Number(price) || 0, image: image || FALLBACK_IMG, size: 'M', color: col, quantity: 1 });
            saveCart(c);
            enhanceEditorialBagDrawer();
            renderHeaderDropdownCart();
        }
    }

    function hookCartAndQuickView() {
        if (typeof window.updateCartUI === 'function' && !window.updateCartUI._dinee7Hooked) {
            const origUpdate = window.updateCartUI;
            const wrapped = function () {
                origUpdate.apply(this, arguments);
                renderHeaderDropdownCart();
                syncCartValidationAndSuggestions();
            };
            wrapped._dinee7Hooked = true;
            window.updateCartUI = wrapped;
        }

        if (typeof window.openQuickView === 'function' && !window.openQuickView._dinee7Hooked) {
            const origQv = window.openQuickView;
            const wrappedQv = function (btn) {
                origQv.apply(this, arguments);
                if (btn) {
                    const id = btn.getAttribute('data-id');
                    recordRecentlyViewed({
                        id,
                        name: btn.getAttribute('data-name'),
                        price: btn.getAttribute('data-price'),
                        image: btn.getAttribute('data-image'),
                        category: btn.getAttribute('data-type')
                    });
                    injectQuickViewMultiAngle(id);
                }
            };
            wrappedQv._dinee7Hooked = true;
            window.openQuickView = wrappedQv;
        }
    }

    function injectQuickViewMultiAngle(productId) {
        const qvImg = document.getElementById('qvImage');
        if (!qvImg || !qvImg.parentElement) return;
        let strip = document.getElementById('qvAngleStrip');
        if (!strip) {
            strip = document.createElement('div');
            strip.id = 'qvAngleStrip';
            strip.className = 'absolute bottom-3 left-3 right-3 z-10 flex items-center justify-center gap-1.5';
            qvImg.parentElement.appendChild(strip);
        }

        const allVariants = (window.VARIANTS_BY_EVENT && window.VARIANTS_BY_EVENT[productId]) ? window.VARIANTS_BY_EVENT[productId] : [];
        const activeVar = allVariants.find(v => v.hasMatchingImages) || null;
        if (!activeVar) {
            strip.innerHTML = '';
            return;
        }
        const angles = [
            { label: 'Front', url: activeVar.frontImageUrl },
            { label: 'Back', url: activeVar.backImageUrl },
            { label: 'Detail', url: activeVar.sideImageUrl }
        ].filter(a => a.url && a.url.trim().length > 0);

        if (angles.length <= 1) {
            strip.innerHTML = '';
            return;
        }

        strip.innerHTML = angles.map((a, i) => `
            <button type="button"
                    onclick="window.DineeCommerce.switchQvAngle('${escapeHtml(a.url)}', this)"
                    class="qv-angle-pill px-2.5 py-1 text-[0.58rem] uppercase tracking-[0.16em] font-semibold backdrop-blur-sm border transition-colors ${i === 0 ? 'bg-noir text-white border-noir' : 'bg-white/95 text-noir border-[#E8E5E0] hover:border-noir'}">
                ${a.label}
            </button>
        `).join('');
    }

    function switchQvAngle(url, btn) {
        const qvImg = document.getElementById('qvImage');
        if (qvImg && url) {
            if (window.crossfadeImage) window.crossfadeImage(qvImg, url);
            else qvImg.src = url;
        }
        if (btn && btn.parentElement) {
            btn.parentElement.querySelectorAll('.qv-angle-pill').forEach(b => {
                b.className = 'qv-angle-pill px-2.5 py-1 text-[0.58rem] uppercase tracking-[0.16em] font-semibold backdrop-blur-sm border transition-colors bg-white/95 text-noir border-[#E8E5E0] hover:border-noir';
            });
            btn.className = 'qv-angle-pill px-2.5 py-1 text-[0.58rem] uppercase tracking-[0.16em] font-semibold backdrop-blur-sm border transition-colors bg-noir text-white border-noir';
        }
    }

    /* =========================================================================
       4. PERSONALIZED SHOPPING SECTION (RECENTLY VIEWED, WISHLIST, FOR YOU)
       ========================================================================= */
    let personalizedCache = null;

    function initPersonalizedSection(containerId, excludeId) {
        const root = document.getElementById(containerId || 'personalizedShoppingApp');
        if (!root) return;

        const recentCsv = getRecentlyViewedIds().join(',');
        const wishlistCsv = getWishlistIds().join(',');
        const exParam = excludeId ? `&excludeId=${encodeURIComponent(excludeId)}` : '';

        fetch(`/api/recommendations?recentIds=${encodeURIComponent(recentCsv)}&wishlistIds=${encodeURIComponent(wishlistCsv)}${exParam}`)
            .then(res => res.json())
            .then(data => {
                personalizedCache = data;
                const defaultTab = (data.recentlyViewed && data.recentlyViewed.length > 0)
                    ? 'recent'
                    : ((data.wishlistItems && data.wishlistItems.length > 0) ? 'wishlist' : 'recommended');
                renderPersonalizedTab(root, defaultTab);
            })
            .catch(() => {});
    }

    function renderPersonalizedTab(root, tab) {
        if (!root || !personalizedCache) return;
        const recent = personalizedCache.recentlyViewed || [];
        const wish = personalizedCache.wishlistItems || [];
        const rec = personalizedCache.recommended || [];

        const list = tab === 'recent' ? recent : (tab === 'wishlist' ? wish : rec);

        const cardsHtml = list.length === 0
            ? `<div class="col-span-full py-10 text-center bg-ivory border border-[#E8E5E0] text-xs text-muted">
                   ${tab === 'recent' ? 'Pieces you inspect will appear here for effortless return.' : 'Save pieces with the heart icon to curate your private wishlist.'}
               </div>`
            : list.slice(0, 4).map(p => `
                <div class="dinee-card group flex flex-col justify-between">
                    <div>
                        <div class="dinee-card-media img-loaded relative">
                            <a href="/events/${p.id}">
                                <img src="${escapeHtml(p.image || FALLBACK_IMG)}" alt="${escapeHtml(p.name)}" loading="lazy" class="dinee-card-img-primary w-full h-full object-cover object-top"/>
                            </a>
                            <span class="dinee-badge absolute top-2.5 left-2.5 z-10 pointer-events-none">${escapeHtml(p.category || 'Collection')}</span>
                        </div>
                        <div class="p-3 sm:p-3.5">
                            <h4 class="font-sans text-xs sm:text-[0.82rem] font-medium text-noir hover:text-gold-dark line-clamp-1 m-0">
                                <a href="/events/${p.id}">${escapeHtml(p.name)}</a>
                            </h4>
                            <div class="text-xs sm:text-[0.82rem] font-semibold text-noir mt-1">${formatLkr(p.price)}</div>
                        </div>
                    </div>
                    <div class="p-3 sm:p-3.5 pt-0 flex gap-1.5">
                        <a href="/events/${p.id}" class="flex-1 py-2 border border-noir text-noir hover:bg-noir hover:text-white text-center text-[0.6rem] uppercase tracking-[0.14em] font-semibold transition-colors">Inspect</a>
                        <button type="button"
                                onclick="window.DineeCommerce.quickAddSuggestion(${p.id}, '${escapeHtml(p.name)}', ${Number(p.price || 0)}, '${escapeHtml(p.image || FALLBACK_IMG)}', '${escapeHtml(p.defaultColor || 'Signature')}')"
                                class="px-3 py-2 bg-noir text-white hover:bg-gold-dark text-[0.6rem] uppercase tracking-[0.14em] font-semibold transition-colors">
                            + Bag
                        </button>
                    </div>
                </div>
            `).join('');

        root.innerHTML = `
            <div class="flex flex-wrap items-end justify-between gap-4 mb-8 pb-4 border-b border-[#E8E5E0]">
                <div>
                    <span class="dinee-eyebrow mb-1">Curated Selection</span>
                    <h2 class="font-editorial text-2xl sm:text-3xl font-normal tracking-[0.04em] text-noir mb-0">Recently Viewed &amp; Saved</h2>
                </div>
                <div class="flex flex-wrap gap-2">
                    <button type="button" onclick="window.DineeCommerce.switchPersonalizedTab('recent')" class="dinee-showcase-tab ${tab === 'recent' ? 'active' : ''}">
                        Recently Viewed (${recent.length})
                    </button>
                    <button type="button" onclick="window.DineeCommerce.switchPersonalizedTab('wishlist')" class="dinee-showcase-tab ${tab === 'wishlist' ? 'active' : ''}">
                        Wishlist (${wish.length})
                    </button>
                    <button type="button" onclick="window.DineeCommerce.switchPersonalizedTab('recommended')" class="dinee-showcase-tab ${tab === 'recommended' ? 'active' : ''}">
                        Curated For You
                    </button>
                </div>
            </div>
            <div class="grid grid-cols-2 md:grid-cols-4 gap-3.5 sm:gap-5 lg:gap-6">${cardsHtml}</div>
        `;
    }

    function switchPersonalizedTab(tab) {
        const root = document.getElementById('personalizedShoppingApp');
        if (root) renderPersonalizedTab(root, tab);
    }

    /* =========================================================================
       5. HEADER HOVER DROPDOWN MINI-CART
       ========================================================================= */
    function initHeaderDropdownCart() {
        const bagBtn = document.getElementById('bagToggleBtn');
        if (!bagBtn || document.getElementById('dineeDropdownCart')) return;

        const wrapper = document.createElement('div');
        wrapper.className = 'dinee-bag-wrap';
        bagBtn.parentNode.insertBefore(wrapper, bagBtn);
        wrapper.appendChild(bagBtn);

        const dropdown = document.createElement('div');
        dropdown.id = 'dineeDropdownCart';
        dropdown.className = 'dinee-dropdown-cart';
        dropdown.setAttribute('aria-label', 'Shopping Bag Preview');
        wrapper.appendChild(dropdown);

        renderHeaderDropdownCart();
    }

    function renderHeaderDropdownCart() {
        const dropdown = document.getElementById('dineeDropdownCart');
        if (!dropdown) return;
        const currentCart = readCart();

        if (currentCart.length === 0) {
            dropdown.innerHTML = `
                <div class="py-6 text-center text-xs text-muted">
                    <i class="fa-solid fa-bag-shopping text-xl text-muted/40 mb-2 block"></i>
                    <p class="uppercase tracking-[0.14em] text-[0.65rem] m-0">Your bag is empty</p>
                    <a href="/events" class="inline-block mt-3 text-[0.64rem] uppercase tracking-[0.16em] font-semibold text-noir border-b border-noir pb-0.5 hover:text-gold-dark hover:border-gold-dark">Explore Collections</a>
                </div>
            `;
            return;
        }

        let subtotal = 0;
        const rows = currentCart.slice(0, 4).map((item, idx) => {
            const qty = item.quantity || 1;
            const price = Number(item.price || 0);
            subtotal += price * qty;
            return `
                <div class="flex items-start gap-3 py-2.5 border-b border-[#F0EDE8] last:border-b-0">
                    <a href="/events/${item.id}" class="shrink-0 w-12 aspect-[3/4] bg-ivory border border-[#E8E5E0] overflow-hidden block">
                        <img src="${escapeHtml(item.image || FALLBACK_IMG)}" alt="${escapeHtml(item.name)}" class="w-full h-full object-cover object-top"/>
                    </a>
                    <div class="flex-1 min-w-0 text-left">
                        <a href="/events/${item.id}" class="block text-[0.72rem] font-medium text-noir hover:text-gold-dark truncate">${escapeHtml(item.name)}</a>
                        <div class="text-[0.66rem] text-muted mt-0.5">${qty} &times; ${formatLkr(price)}</div>
                        <div class="text-[0.58rem] text-muted uppercase tracking-[0.14em] mt-0.5">${escapeHtml(item.size || 'M')} • ${escapeHtml(item.color || 'Signature')}</div>
                    </div>
                    <button type="button" onclick="window.DineeCommerce.removeDropdownCartItem(${idx})" class="text-muted hover:text-noir text-xs p-0.5" aria-label="Remove item">&times;</button>
                </div>
            `;
        }).join('');

        for (let i = 4; i < currentCart.length; i++) {
            subtotal += Number(currentCart[i].price || 0) * (currentCart[i].quantity || 1);
        }

        dropdown.innerHTML = `
            <div class="max-h-64 overflow-y-auto pr-1">${rows}</div>
            ${currentCart.length > 4 ? `<div class="text-[0.6rem] text-center text-muted pt-1.5">+ ${currentCart.length - 4} more item(s) in bag</div>` : ''}
            <div class="flex items-center justify-between pt-3.5 mt-2 border-t border-[#E8E5E0] text-xs">
                <span class="text-muted uppercase tracking-[0.14em] text-[0.62rem]">Subtotal</span>
                <strong class="text-noir font-semibold text-sm">${formatLkr(subtotal)}</strong>
            </div>
            <div class="grid grid-cols-2 gap-2.5 mt-4">
                <a href="/checkout" class="py-2.5 bg-noir hover:bg-charcoal text-white text-center text-[0.62rem] font-semibold uppercase tracking-[0.16em] transition-colors">
                    Checkout
                </a>
                <a href="/cart" class="py-2.5 border border-noir bg-white hover:bg-noir text-noir hover:text-white text-center text-[0.62rem] font-semibold uppercase tracking-[0.16em] transition-colors">
                    View Bag
                </a>
            </div>
        `;
    }

    function removeDropdownCartItem(idx) {
        if (typeof window.removeFromBag === 'function') {
            window.removeFromBag(idx);
        } else {
            const c = readCart();
            c.splice(idx, 1);
            saveCart(c);
            enhanceEditorialBagDrawer();
        }
        renderHeaderDropdownCart();
    }

    /* =========================================================================
       INIT
       ========================================================================= */
    document.addEventListener('DOMContentLoaded', () => {
        if (typeof window.productData === 'object' && window.productData && window.productData.id) {
            recordRecentlyViewed(window.productData);
        }

        initAdvancedSearch();
        initHeaderDropdownCart();
        hookCartAndQuickView();
        syncCartValidationAndSuggestions();

        const excludeId = (typeof window.productData === 'object' && window.productData) ? window.productData.id : null;
        initPersonalizedSection('personalizedShoppingApp', excludeId);
    });

    window.DineeCommerce = {
        recordRecentlyViewed,
        getRecentlyViewedIds,
        renderAdvancedSearch,
        applySearchTerm,
        saveRecentSearch,
        enhanceEditorialBagDrawer,
        syncCartValidationAndSuggestions,
        quickAddSuggestion,
        switchQvAngle,
        switchPersonalizedTab,
        renderHeaderDropdownCart,
        removeDropdownCartItem,
        stepDrawerQty,
        animatedRemoveCartItem,
        moveCartItemToWishlist
    };
})(window, document);
