/**
 * LUNVA Couture — Authentic Colour Variant & Multi-Angle Image Switcher
 * Switches product photography strictly using real, verified database variant
 * photographs (never CSS colour filters, never hardcoded unrelated stock URLs).
 */
(function (window) {
    'use strict';

    const PENDING_IMG = '/images/lunva-image-required.svg';

    /**
     * Smoothly crossfades an image element to a verified URL by preloading first
     */
    function crossfadeImage(imgEl, newSrc, callback) {
        if (!imgEl || !newSrc || imgEl.src === newSrc || imgEl.getAttribute('src') === newSrc) {
            if (callback) callback();
            return;
        }

        const isPending = newSrc.includes('lunva-image-required.svg') || newSrc.includes('dinee-image-pending.svg');
        const applyClasses = () => {
            if (isPending) {
                imgEl.classList.add('dinee-img-pending');
            } else {
                imgEl.classList.remove('dinee-img-pending');
            }
        };

        const preloader = new Image();
        let finished = false;
        const applySwap = () => {
            if (finished) return;
            finished = true;
            imgEl.style.transition = 'opacity 0.24s cubic-bezier(0.16, 1, 0.3, 1)';
            imgEl.style.opacity = '0.28';
            setTimeout(() => {
                imgEl.src = newSrc;
                applyClasses();
                requestAnimationFrame(() => {
                    imgEl.style.opacity = '1';
                    if (callback) callback();
                });
            }, 90);
        };

        preloader.onload = applySwap;
        preloader.onerror = () => {
            if (finished) return;
            finished = true;
            imgEl.src = PENDING_IMG;
            imgEl.classList.add('dinee-img-pending');
            imgEl.style.opacity = '1';
            if (callback) callback();
        };
        preloader.src = newSrc;
        setTimeout(applySwap, 650);
    }

    /**
     * Checks if a hex color is perceptually light (for swatch checkmark contrast)
     */
    function isLightHexColor(hex) {
        if (!hex) return false;
        const clean = hex.replace('#', '').trim();
        if (clean.length !== 6) return false;
        const r = parseInt(clean.substring(0, 2), 16);
        const g = parseInt(clean.substring(2, 4), 16);
        const b = parseInt(clean.substring(4, 6), 16);
        const luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255;
        return luminance > 0.72;
    }

    /**
     * Updates a product card strictly using real database colour variant images
     */
    function applyCardVariantSelection(btn, colorName) {
        const card = btn ? btn.closest('.dinee-card') : null;
        if (!card) return null;

        const media = card.querySelector('.dinee-card-media');
        const primaryImg = media ? media.querySelector('img.dinee-card-img-primary, img') : null;
        const secondaryImg = media ? media.querySelector('img.dinee-card-img-secondary') : null;

        const frontUrl = (btn.getAttribute('data-front') || btn.getAttribute('data-img') || '').trim();
        const backUrl = (btn.getAttribute('data-back') || btn.getAttribute('data-side') || '').trim();
        const variantPrice = btn.getAttribute('data-price');
        const variantId = btn.getAttribute('data-variant-id') || '';

        const targetFront = frontUrl || PENDING_IMG;

        if (primaryImg) {
            crossfadeImage(primaryImg, targetFront);
        }

        // Update hover alternate-angle photo ONLY when a verified distinct view of the SAME product exists
        if (media) {
            if (backUrl && backUrl !== targetFront && !backUrl.includes('lunva-image-required.svg') && !backUrl.includes('dinee-image-pending.svg')) {
                media.setAttribute('data-hover-img', backUrl);
                if (secondaryImg) {
                    secondaryImg.src = backUrl;
                    secondaryImg.style.display = '';
                } else if (primaryImg) {
                    const sec = document.createElement('img');
                    sec.src = backUrl;
                    sec.alt = '';
                    sec.loading = 'lazy';
                    sec.decoding = 'async';
                    sec.className = 'dinee-card-img-secondary';
                    sec.setAttribute('aria-hidden', 'true');
                    (primaryImg.closest('a') || media).appendChild(sec);
                }
            } else {
                media.removeAttribute('data-hover-img');
                if (secondaryImg) secondaryImg.style.display = 'none';
            }
        }

        // Update active colour name label if present
        const colorLabel = card.querySelector('.card-active-color');
        if (colorLabel && colorName) {
            colorLabel.textContent = colorName;
        }

        // Update displayed price if variant carries custom pricing
        if (variantPrice && !Number.isNaN(parseFloat(variantPrice))) {
            const numPrice = parseFloat(variantPrice);
            const priceEl = card.querySelector('.card-price-display');
            if (priceEl) {
                priceEl.textContent = 'LKR ' + numPrice.toLocaleString('en-US', {
                    minimumFractionDigits: 2,
                    maximumFractionDigits: 2
                });
            }
        }

        // Sync Add-to-Bag and Quick-View data attributes
        const addBtn = card.querySelector('button[onclick*="addToBagFromCard"]');
        if (addBtn) {
            if (colorName) addBtn.setAttribute('data-color', colorName);
            if (targetFront) addBtn.setAttribute('data-image', targetFront);
            if (variantId) addBtn.setAttribute('data-variant-id', variantId);
            if (variantPrice) addBtn.setAttribute('data-price', variantPrice);
        }
        const qvBtn = card.querySelector('button[onclick*="openQuickView"]');
        if (qvBtn) {
            if (targetFront) qvBtn.setAttribute('data-image', targetFront);
            if (colorName) qvBtn.setAttribute('data-color', colorName);
            if (variantPrice) qvBtn.setAttribute('data-price', variantPrice);
        }

        return {
            colorName,
            frontUrl: targetFront,
            backUrl,
            variantPrice,
            variantId
        };
    }

    window.DINEE_PENDING_IMG = PENDING_IMG;
    window.crossfadeImage = crossfadeImage;
    window.isLightHexColor = isLightHexColor;
    window.applyCardVariantSelection = applyCardVariantSelection;
})(window);
