/**
 * Main Application Orchestrator & View Router
 */
const App = (() => {
    const views = ['quizzes', 'taking-quiz', 'quiz-result', 'my-attempts', 'leaderboard', 'admin'];
    let publicSettings = {
        platformName: 'QuizMaster Online Quiz Platform',
        defaultTimeLimitMinutes: 15,
        defaultPassingScore: 50,
        allowRegistrations: true,
        maintenanceMode: false,
        announcement: ''
    };

    const init = async () => {
        Auth.init();
        Student.init();
        Admin.init();
        setupNavigation();

        await applyPublicSettings();
        loadView('quizzes');
    };

    const applyPublicSettings = async () => {
        try {
            const settings = await API.getPublicSettings();
            if (!settings) return;
            publicSettings = settings;

            const heroHeading = document.getElementById('heroBrandHeading');
            if (heroHeading && settings.platformName) {
                heroHeading.textContent = settings.platformName;
            }

            const banner = document.getElementById('platformAnnouncementBanner');
            const bannerText = document.getElementById('platformAnnouncementText');
            const maintBadge = document.getElementById('maintenanceBadge');

            if (banner && bannerText) {
                const hasAnnouncement = settings.announcement && settings.announcement.trim().length > 0;
                const inMaint = !!settings.maintenanceMode;
                if (inMaint) {
                    banner.className = 'alert alert-warning d-flex align-items-center justify-content-between shadow-sm border-0 mb-3';
                    bannerText.textContent = hasAnnouncement
                        ? settings.announcement
                        : 'Platform is under scheduled maintenance. Quiz attempts are temporarily paused.';
                    if (maintBadge) maintBadge.classList.remove('d-none');
                } else if (hasAnnouncement) {
                    banner.className = 'alert alert-primary d-flex align-items-center justify-content-between shadow-sm border-0 mb-3';
                    bannerText.textContent = settings.announcement;
                    if (maintBadge) maintBadge.classList.add('d-none');
                } else {
                    banner.className = 'alert alert-primary d-none';
                }
            }

            if (typeof Auth.setPublicSettings === 'function') {
                Auth.setPublicSettings(settings);
            }
        } catch (err) {
            console.warn('Could not load public platform settings:', err.message);
        }
    };

    const setupNavigation = () => {
        document.getElementById('navQuizzesTab')?.addEventListener('click', (e) => {
            e.preventDefault();
            loadView('quizzes');
        });

        document.getElementById('navLeaderboardTab')?.addEventListener('click', (e) => {
            e.preventDefault();
            loadView('leaderboard');
        });

        document.getElementById('navAttemptsTab')?.addEventListener('click', (e) => {
            e.preventDefault();
            if (!Auth.isLoggedIn()) {
                openAuthModal();
                return;
            }
            loadView('my-attempts');
        });

        document.getElementById('navAdminTab')?.addEventListener('click', (e) => {
            e.preventDefault();
            if (!Auth.isAdminOrTeacher()) {
                showToast('Access restricted to Admins and Quiz Creators.', 'warning');
                return;
            }
            loadView('admin');
        });

        document.getElementById('navLoginBtn')?.addEventListener('click', (e) => {
            e.preventDefault();
            openAuthModal();
        });
    };

    const loadView = (viewName) => {
        views.forEach(v => {
            const el = document.getElementById(`view-${v}`);
            if (el) el.classList.add('d-none');
        });

        document.querySelectorAll('.navbar-nav .nav-link').forEach(l => l.classList.remove('active'));
        if (viewName === 'quizzes') document.getElementById('navQuizzesTab')?.classList.add('active');
        if (viewName === 'leaderboard') document.getElementById('navLeaderboardTab')?.classList.add('active');
        if (viewName === 'my-attempts') document.getElementById('navAttemptsTab')?.classList.add('active');
        if (viewName === 'admin') document.getElementById('navAdminTab')?.classList.add('active');

        const target = document.getElementById(`view-${viewName}`);
        if (target) {
            target.classList.remove('d-none');
            window.scrollTo({ top: 0, behavior: 'smooth' });
        }

        if (viewName === 'quizzes') {
            Student.loadQuizCatalog();
        } else if (viewName === 'leaderboard') {
            Student.loadLeaderboard(document.getElementById('leaderboardQuizSelect')?.value || 'global');
        } else if (viewName === 'my-attempts') {
            Student.loadMyAttempts();
        } else if (viewName === 'admin') {
            Admin.loadAdminData();
        }
    };

    const openAuthModal = () => {
        const modal = new bootstrap.Modal(document.getElementById('authModal'));
        modal.show();
    };

    const showToast = (message, type = 'info') => {
        const toastContainer = document.getElementById('toastContainer');
        if (!toastContainer) return;

        const toastId = 'toast_' + Date.now();
        const bgClass = type === 'success' ? 'bg-success' :
                        type === 'danger' ? 'bg-danger' :
                        type === 'warning' ? 'bg-warning text-dark' : 'bg-primary';
        const closeBtnClass = type === 'warning' ? 'btn-close me-2 m-auto' : 'btn-close btn-close-white me-2 m-auto';

        const toastEl = document.createElement('div');
        toastEl.className = `toast align-items-center ${type === 'warning' ? 'text-dark' : 'text-white'} ${bgClass} border-0 mb-2`;
        toastEl.id = toastId;
        toastEl.setAttribute('role', 'alert');
        toastEl.setAttribute('aria-live', 'assertive');
        toastEl.setAttribute('aria-atomic', 'true');

        const wrapper = document.createElement('div');
        wrapper.className = 'd-flex';
        const body = document.createElement('div');
        body.className = 'toast-body fw-semibold';
        body.textContent = message;
        const closeBtn = document.createElement('button');
        closeBtn.type = 'button';
        closeBtn.className = closeBtnClass;
        closeBtn.setAttribute('data-bs-dismiss', 'toast');
        closeBtn.setAttribute('aria-label', 'Close');

        wrapper.appendChild(body);
        wrapper.appendChild(closeBtn);
        toastEl.appendChild(wrapper);

        toastContainer.appendChild(toastEl);
        const toast = new bootstrap.Toast(toastEl, { delay: 4000 });
        toast.show();

        toastEl.addEventListener('hidden.bs.toast', () => {
            toastEl.remove();
        });
    };

    return {
        init,
        loadView,
        openAuthModal,
        showToast,
        applyPublicSettings,
        getPublicSettings: () => publicSettings
    };
})();

document.addEventListener('DOMContentLoaded', () => {
    App.init();
});
