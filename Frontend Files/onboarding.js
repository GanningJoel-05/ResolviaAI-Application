// ======================================================
// onboarding.js — ResolviaAI Guided Tour
// Works for both USER (dashboard.html) and ADMIN (admin-dashboard.html)
// Triggers on first 2 logins per user. Pure CSS + JS, no external library.
// ======================================================

(function () {

    // ── CSS injected once ──────────────────────────────────────────────────
    const style = document.createElement('style');
    style.textContent = `
        .ob-overlay {
            position: fixed; inset: 0; z-index: 99990;
            background: rgba(0,0,0,0.58);
            animation: obFadeIn 0.25s ease;
        }
        .ob-spotlight {
            position: fixed; z-index: 99991;
            border-radius: 12px;
            box-shadow: 0 0 0 9999px rgba(0,0,0,0.58);
            transition: all 0.35s cubic-bezier(0.4,0,0.2,1);
            pointer-events: none;
        }
        .ob-tooltip {
            position: fixed; z-index: 99999;
            background: #fff;
            border-radius: 16px;
            padding: 1.2rem 1.3rem 1rem;
            max-width: 340px; min-width: 270px;
            box-shadow: 0 20px 60px rgba(0,0,0,0.24), 0 0 0 1px rgba(0,0,0,0.06);
            font-family: 'Inter', sans-serif;
            animation: obSlideIn 0.25s ease;
        }
        [data-theme="dark"] .ob-tooltip {
            background: #1e293b;
            box-shadow: 0 20px 60px rgba(0,0,0,0.45), 0 0 0 1px rgba(255,255,255,0.08);
        }
        .ob-step-badge {
            display: inline-block;
            background: #ede9fe; color: #5b21b6;
            font-size: 0.7rem; font-weight: 700;
            padding: 2px 10px; border-radius: 999px;
            margin-bottom: 0.5rem;
            text-transform: uppercase; letter-spacing: 0.04em;
        }
        .ob-title {
            font-size: 1rem; font-weight: 700;
            color: #111827; margin: 0 0 0.45rem;
        }
        [data-theme="dark"] .ob-title { color: #f1f5f9; }
        .ob-body {
            font-size: 0.875rem; color: #6b7280;
            line-height: 1.6; margin: 0 0 0.95rem;
        }
        [data-theme="dark"] .ob-body { color: #94a3b8; }
        .ob-footer {
            display: flex; align-items: center; justify-content: space-between; gap: 0.5rem;
        }
        .ob-dots {
            display: flex; gap: 5px; align-items: center;
        }
        .ob-dot {
            width: 7px; height: 7px; border-radius: 50%;
            background: #e2e8f0; transition: background 0.2s;
        }
        [data-theme="dark"] .ob-dot { background: #334155; }
        .ob-dot.active { background: #4f46e5; }
        .ob-nav {
            display: flex; align-items: center; gap: 0.5rem;
        }
        .ob-btn-skip {
            font-size: 0.8rem; color: #9ca3af; background: none;
            border: none; cursor: pointer; font-family: inherit;
            padding: 0.3rem 0.5rem; border-radius: 6px;
        }
        .ob-btn-skip:hover { color: #6b7280; }
        .ob-btn-prev, .ob-btn-next {
            border: none; border-radius: 8px;
            padding: 0.45rem 0.95rem; font-size: 0.82rem;
            font-weight: 600; cursor: pointer; font-family: inherit;
            transition: opacity 0.2s;
        }
        .ob-btn-prev {
            background: #f3f4f6; color: #374151;
        }
        [data-theme="dark"] .ob-btn-prev {
            background: #334155; color: #e2e8f0;
        }
        .ob-btn-next {
            background: linear-gradient(135deg, #4f46e5, #6366f1);
            color: #fff;
        }
        .ob-btn-next:hover, .ob-btn-prev:hover { opacity: 0.9; }
        @keyframes obFadeIn  { from { opacity:0 } to { opacity:1 } }
        @keyframes obSlideIn { from { opacity:0; transform:translateY(10px) } to { opacity:1; transform:translateY(0) } }
    `;
    document.head.appendChild(style);

    const USER_STEPS = [
        {
            selector: '.user-greeting, .user-greeting h1',
            title: 'Welcome to ResolviaAI 👋',
            body: 'After signing up, you must verify your email before logging in. Once verified, this dashboard becomes your main support hub.',
            position: 'bottom'
        },
        {
            selector: '.summary-container',
            title: 'Your ticket overview',
            body: 'The summary cards show your total, open, and resolved tickets. Use them to quickly see what needs attention.',
            position: 'bottom'
        },
        {
            selector: '.create-ticket-action a, a[href="create-ticket.html"]',
            title: 'Create a ticket',
            body: 'Use this button to report an IT issue. The AI reviews your request and can resolve it automatically or escalate it to an admin.',
            position: 'bottom'
        },
        {
            selector: '#ticketTable, .ticket-list-card',
            title: 'Track your ticket history',
            body: 'Every ticket you create appears here with its status. If a ticket is resolved, you can open it to view the solution and summary.',
            position: 'top'
        },
        {
            selector: '#ntWarningBanner',
            title: 'Important: punishment system',
            body: 'If you submit too many non-technical requests, the platform shows warnings and may temporarily block new ticket creation. Only genuine IT issues should be submitted.',
            position: 'top'
        },
        {
            selector: '.user-profile, .nav-right .user-profile',
            title: 'Profile and account tools',
            body: 'Open your profile to update your details, upload a photo, and review your account status and activity.',
            position: 'bottom'
        },
        {
            selector: '.theme-toggle-btn',
            title: 'Choose your view',
            body: 'Switch between light and dark mode anytime. Your preference is saved automatically for a better experience.',
            position: 'bottom'
        }
    ];

    const ADMIN_STEPS = [
        {
            selector: '.admin-greeting, .admin-greeting h1',
            title: 'Welcome, Admin 👋',
            body: 'This is your control center. You review tickets, monitor AI decisions, and help resolve issues that need human action.',
            position: 'bottom'
        },
        {
            selector: '.summary-container, .summary-card:first-child',
            title: 'System overview',
            body: 'These cards show total tickets, open items, AI-resolved tickets, and this month’s activity so you can act fast.',
            position: 'bottom'
        },
        {
            selector: 'a[href="ticket-management.html"]',
            title: 'Ticket management',
            body: 'Review and resolve tickets here. This is where you handle requests that the AI cannot confidently solve on its own.',
            position: 'right'
        },
        {
            selector: 'a[href="ai-decision-panel.html"]',
            title: 'AI decision panel',
            body: 'Monitor AI confidence, resolution methods, and ticket categories from this panel to understand how the platform is performing.',
            position: 'right'
        },
        {
            selector: 'a[href="admin-activity-log.html"]',
            title: 'Activity log',
            body: 'Track the system’s recent actions, admin decisions, and AI resolutions from this audit trail.',
            position: 'right'
        },
        {
            selector: 'a[href="admin-profile.html"]',
            title: 'Profile and moderation tools',
            body: 'Manage your profile, check moderation actions, and review account restrictions or user interactions from here.',
            position: 'right'
        }
    ];

    window.startOnboarding = function (role) {
        const steps = role === 'ADMIN' ? ADMIN_STEPS : USER_STEPS;
        runTour(steps);
    };

    document.addEventListener('DOMContentLoaded', function () {
        const role = localStorage.getItem('role');
        if (role === 'ADMIN') return;

        const userId = localStorage.getItem('currentUserId');
        if (!userId) return;

        const key = 'onboardingCount_' + userId;
        const count = parseInt(localStorage.getItem(key) || '0');

        if (count < 2) {
            localStorage.setItem(key, count + 1);
            setTimeout(function () {
                runTour(USER_STEPS);
            }, 800);
        }
    });

    window.runAdminTour = function () {
        runTour(ADMIN_STEPS);
    };

    function runTour(steps) {
        let currentStep = 0;

        const overlay = document.createElement('div');
        overlay.className = 'ob-overlay';
        overlay.onclick = function (e) {
            if (e.target === overlay) goToStep(currentStep + 1);
        };
        document.body.appendChild(overlay);

        const spotlight = document.createElement('div');
        spotlight.className = 'ob-spotlight';
        document.body.appendChild(spotlight);

        const tooltip = document.createElement('div');
        tooltip.className = 'ob-tooltip';
        document.body.appendChild(tooltip);

        function getValidSteps() {
            return steps.filter(function (s) {
                return !!document.querySelector(s.selector);
            });
        }

        function showStep(idx) {
            const validSteps = getValidSteps();
            if (!validSteps.length) { destroy(); return; }
            if (idx >= validSteps.length) { destroy(); return; }

            const step = validSteps[idx];
            const el = document.querySelector(step.selector);
            if (!el) {
                showStep(idx + 1);
                return;
            }

            currentStep = idx;
            el.scrollIntoView({ behavior: 'smooth', block: 'center' });

            setTimeout(function () {
                const rect = el.getBoundingClientRect();
                const pad = 8;

                spotlight.style.left = (rect.left - pad) + 'px';
                spotlight.style.top = (rect.top - pad) + 'px';
                spotlight.style.width = (rect.width + pad * 2) + 'px';
                spotlight.style.height = (rect.height + pad * 2) + 'px';

                const total = validSteps.length;
                tooltip.innerHTML =
                    '<div class="ob-step-badge">Step ' + (idx + 1) + ' of ' + total + '</div>' +
                    '<h3 class="ob-title">' + step.title + '</h3>' +
                    '<p class="ob-body">' + step.body + '</p>' +
                    '<div class="ob-footer">' +
                        '<div class="ob-dots">' +
                            validSteps.map(function (_, i) {
                                return '<div class="ob-dot' + (i === idx ? ' active' : '') + '"></div>';
                            }).join('') +
                        '</div>' +
                        '<div class="ob-nav">' +
                            (idx > 0 ? '<button class="ob-btn-prev" id="obPrev">← Back</button>' : '') +
                            '<button class="ob-btn-skip" id="obSkip">Skip</button>' +
                            '<button class="ob-btn-next" id="obNext">' +
                                (idx === total - 1 ? 'Finish 🎉' : 'Next →') +
                            '</button>' +
                        '</div>' +
                    '</div>';

                const prevBtn = document.getElementById('obPrev');
                const skipBtn = document.getElementById('obSkip');
                const nextBtn = document.getElementById('obNext');

                if (prevBtn) prevBtn.onclick = function () { goToStep(idx - 1); };
                if (skipBtn) skipBtn.onclick = destroy;
                if (nextBtn) nextBtn.onclick = function () { goToStep(idx + 1); };

                positionTooltip(rect, step.position || 'bottom');
            }, 350);
        }

        function goToStep(idx) {
            const validSteps = getValidSteps();
            if (!validSteps.length) { destroy(); return; }
            if (idx >= validSteps.length) { destroy(); return; }
            if (idx < 0) { return; }
            showStep(idx);
        }

        function positionTooltip(rect, position) {
            const tw = tooltip.offsetWidth || 300;
            const th = tooltip.offsetHeight || 180;
            const vw = window.innerWidth;
            const vh = window.innerHeight;
            const pad = 16;
            let top, left;

            if (position === 'bottom') {
                top = rect.bottom + 16;
                left = rect.left + rect.width / 2 - tw / 2;
            } else if (position === 'top') {
                top = rect.top - th - 16;
                left = rect.left + rect.width / 2 - tw / 2;
            } else if (position === 'right') {
                top = rect.top + rect.height / 2 - th / 2;
                left = rect.right + 16;
            } else {
                top = rect.top + rect.height / 2 - th / 2;
                left = rect.left - tw - 16;
            }

            left = Math.max(pad, Math.min(left, vw - tw - pad));
            top = Math.max(pad, Math.min(top, vh - th - pad));

            tooltip.style.left = left + 'px';
            tooltip.style.top = top + 'px';
        }

        function destroy() {
            [overlay, spotlight, tooltip].forEach(function (el) {
                if (el && el.parentNode) el.parentNode.removeChild(el);
            });
        }

        showStep(0);
    }

})();