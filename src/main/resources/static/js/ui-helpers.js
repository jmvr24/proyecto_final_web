(function () {
    'use strict';

    let announceTimer = null;

    /**
     * Formats a numeric amount deterministically as Colombian Pesos without fractional cents
     * (e.g., 0 -> "$0", 58500 -> "$58.500", -5000 -> "-$5.000").
     */
    function formatCop(amount) {
        const numeric = Number(amount);
        if (!Number.isFinite(numeric)) {
            return '$0';
        }
        const rounded = Math.round(numeric);
        const sign = rounded < 0 ? '-' : '';
        const grouped = Math.abs(rounded)
            .toString()
            .replace(/\B(?=(\d{3})+(?!\d))/g, '.');
        return sign + '$' + grouped;
    }

    function ensureToastContainer() {
        let container = document.getElementById('av-toast-container');
        if (!container) {
            container = document.createElement('div');
            container.id = 'av-toast-container';
            container.className = 'toast-container position-fixed bottom-0 end-0 p-3 av-toast-container';
            container.setAttribute('role', 'region');
            container.setAttribute('aria-label', 'Notificaciones');
            document.body.appendChild(container);
        }
        return container;
    }

    function ensureAnnouncer() {
        let announcer = document.getElementById('av-live-announcer');
        if (!announcer) {
            announcer = document.createElement('div');
            announcer.id = 'av-live-announcer';
            announcer.className = 'visually-hidden';
            announcer.setAttribute('aria-live', 'polite');
            announcer.setAttribute('aria-atomic', 'true');
            document.body.appendChild(announcer);
        }
        return announcer;
    }

    function announcePolitely(message) {
        const announcer = ensureAnnouncer();
        window.clearTimeout(announceTimer);
        announcer.textContent = '';
        announceTimer = window.setTimeout(function () {
            announcer.textContent = message;
        }, 120);
    }

    /**
     * Displays a non-blocking, keyboard-dismissible notification without stealing focus.
     */
    function notify(message, variant) {
        const text = String(message ?? '').trim();
        if (!text) {
            return;
        }
        const resolvedVariant = variant === 'danger' || variant === 'success' ? variant : 'info';
        const container = ensureToastContainer();

        const toastEl = document.createElement('div');
        toastEl.className = 'toast show av-toast d-flex align-items-center justify-content-between gap-2 p-3 mb-2'
            + (resolvedVariant === 'danger' ? ' av-toast--danger' : '')
            + (resolvedVariant === 'success' ? ' av-toast--success' : '');
        toastEl.setAttribute('role', 'status');

        const content = document.createElement('div');
        content.className = 'd-flex align-items-center gap-2';

        const icon = document.createElement('i');
        icon.setAttribute('aria-hidden', 'true');
        if (resolvedVariant === 'danger') {
            icon.className = 'bi bi-exclamation-triangle-fill flex-shrink-0';
        } else if (resolvedVariant === 'success') {
            icon.className = 'bi bi-check-circle-fill flex-shrink-0';
        } else {
            icon.className = 'bi bi-info-circle-fill flex-shrink-0';
        }

        const msgSpan = document.createElement('span');
        msgSpan.textContent = text;

        content.append(icon, msgSpan);

        const closeBtn = document.createElement('button');
        closeBtn.type = 'button';
        closeBtn.className = 'btn-close flex-shrink-0';
        closeBtn.setAttribute('aria-label', 'Cerrar notificación');

        let dismissTimer = null;
        let isPinned = false;

        function dismissToast() {
            window.clearTimeout(dismissTimer);
            const nextToast = toastEl.nextElementSibling || toastEl.previousElementSibling;
            const hadFocus = toastEl.contains(document.activeElement);
            toastEl.remove();
            if (hadFocus && nextToast) {
                const nextBtn = nextToast.querySelector('button');
                if (nextBtn) {
                    nextBtn.focus();
                }
            }
        }

        function scheduleDismiss() {
            window.clearTimeout(dismissTimer);
            dismissTimer = window.setTimeout(function () {
                if (!isPinned) {
                    dismissToast();
                }
            }, 5000);
        }

        closeBtn.addEventListener('click', dismissToast);
        toastEl.addEventListener('mouseenter', function () {
            isPinned = true;
            window.clearTimeout(dismissTimer);
        });
        toastEl.addEventListener('mouseleave', function () {
            isPinned = false;
            scheduleDismiss();
        });
        toastEl.addEventListener('focusin', function () {
            isPinned = true;
            window.clearTimeout(dismissTimer);
        });
        toastEl.addEventListener('focusout', function () {
            if (!toastEl.contains(document.activeElement)) {
                isPinned = false;
                scheduleDismiss();
            }
        });

        toastEl.append(content, closeBtn);
        container.appendChild(toastEl);
        announcePolitely(text);
        scheduleDismiss();
    }

    document.addEventListener('submit', function (event) {
        const form = event.target;
        if (!(form instanceof HTMLFormElement)) {
            return;
        }
        const confirmMessage = form.dataset.confirm;
        if (confirmMessage && !window.confirm(confirmMessage)) {
            event.preventDefault();
        }
    });

    window.AvenidaUI = {
        formatCop: formatCop,
        notify: notify
    };
})();
