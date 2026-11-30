/**
 * Admin / Teacher Module: Dashboard, Quiz & Question Management, Approvals, User Admin & System Settings
 */
const Admin = (() => {
    let currentQuizForQuestion = null;

    const init = () => {
        setupEventListeners();
    };

    const setupEventListeners = () => {
        // Create / Edit Quiz form submission
        document.getElementById('formCreateQuiz')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const quizId = document.getElementById('adminQuizId').value;
            const title = document.getElementById('adminQuizTitle').value.trim();
            const description = document.getElementById('adminQuizDesc').value.trim();
            const categoryId = Number(document.getElementById('adminQuizCategory').value);
            const timeLimitMinutes = Number(document.getElementById('adminQuizTime').value);
            const passingScore = Number(document.getElementById('adminQuizPassScore').value);
            const scoringMode = document.getElementById('adminQuizScoringMode')?.value || 'STANDARD';
            const randomizeQuestions = document.getElementById('adminQuizRandomize').checked;

            const payload = { title, description, categoryId, timeLimitMinutes, passingScore, scoringMode, randomizeQuestions };

            try {
                if (quizId) {
                    await API.updateQuiz(quizId, payload);
                    App.showToast('Quiz updated successfully!', 'success');
                } else {
                    const created = await API.createQuiz(payload);
                    const msg = created && created.status === 'PENDING_APPROVAL'
                        ? 'Quiz created and submitted for Admin approval!'
                        : 'Quiz created and published!';
                    App.showToast(msg, 'success');
                }

                const modal = bootstrap.Modal.getInstance(document.getElementById('modalCreateQuiz'));
                if (modal) modal.hide();
                await loadAdminData();
            } catch (err) {
                App.showToast(err.message, 'danger');
            }
        });

        // Create Category form submission
        const formCreateCategory = document.getElementById('formCreateCategory');
        if (formCreateCategory) {
            formCreateCategory.addEventListener('submit', async (e) => {
                e.preventDefault();
                const name = document.getElementById('adminCatName').value.trim();
                const description = document.getElementById('adminCatDesc').value.trim();

                try {
                    await API.createCategory({ name, description });
                    App.showToast('Category created successfully!', 'success');
                    const modal = bootstrap.Modal.getInstance(document.getElementById('modalCreateCategory'));
                    if (modal) modal.hide();
                    formCreateCategory.reset();
                    await loadCategoriesList();
                    await loadAnalytics();
                } catch (err) {
                    App.showToast(err.message, 'danger');
                }
            });
        }

        // Question Type Change Handler
        const qTypeSelect = document.getElementById('builderQuestionType');
        if (qTypeSelect) {
            qTypeSelect.addEventListener('change', () => {
                handleQuestionTypeChange(qTypeSelect.value);
            });
        }

        document.getElementById('btnAddOptionRow')?.addEventListener('click', () => {
            const type = document.getElementById('builderQuestionType')?.value;
            addOptionRow(type === 'MULTIPLE_CHOICE');
        });

        document.getElementById('formSaveQuestion')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            await handleSaveQuestion();
        });

        // Reject Quiz Modal form submission
        document.getElementById('formRejectQuiz')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const quizId = document.getElementById('rejectQuizId').value;
            const reason = document.getElementById('rejectQuizReason').value.trim();
            if (!quizId) return;
            try {
                await API.rejectQuiz(quizId, reason);
                App.showToast('Quiz rejected with feedback.', 'info');
                const modal = bootstrap.Modal.getInstance(document.getElementById('modalRejectQuiz'));
                if (modal) modal.hide();
                await loadPendingQuizzes();
                await loadQuizzesTable();
                await loadSystemAlerts();
            } catch (err) {
                App.showToast(err.message, 'danger');
            }
        });

        // System Settings form submission
        document.getElementById('formSystemSettings')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                platformName: document.getElementById('settingPlatformName').value.trim(),
                defaultTimeLimitMinutes: Number(document.getElementById('settingDefaultTime').value),
                defaultPassingScore: Number(document.getElementById('settingDefaultPass').value),
                announcement: document.getElementById('settingAnnouncement').value.trim(),
                allowRegistrations: document.getElementById('settingAllowRegistration').checked,
                maintenanceMode: document.getElementById('settingMaintenanceMode').checked
            };
            try {
                await API.updateSettings(payload);
                App.showToast('Platform settings saved to database!', 'success');
                await App.applyPublicSettings();
                await loadSystemAlerts();
            } catch (err) {
                App.showToast(err.message, 'danger');
            }
        });
    };

    const toggleAdminOnlyTabs = (isAdmin) => {
        ['tab-approvals', 'tab-users', 'tab-settings'].forEach(tabId => {
            const btn = document.getElementById(tabId);
            if (btn && btn.parentElement) {
                btn.parentElement.classList.toggle('d-none', !isAdmin);
            }
        });
    };

    /**
     * Load All Management Portal Data
     */
    const loadAdminData = async () => {
        if (!Auth.isAdminOrTeacher()) {
            App.showToast('Access denied: Admin or Teacher role required', 'danger');
            App.loadView('quizzes');
            return;
        }

        const isAdmin = Auth.isAdmin();
        toggleAdminOnlyTabs(isAdmin);

        const tasks = [
            loadAnalytics(),
            loadQuizzesTable(),
            loadCategoriesList(),
            loadAllAttemptsTable()
        ];

        if (isAdmin) {
            tasks.push(
                loadPendingQuizzes(),
                loadUsersList(),
                loadSystemAlerts(),
                loadSystemSettings()
            );
        }

        await Promise.allSettled(tasks);
    };

    const loadAnalytics = async () => {
        try {
            const data = await API.getAnalytics();
            const setEl = (id, val) => {
                const el = document.getElementById(id);
                if (el) el.textContent = val;
            };
            setEl('kpiTotalQuizzes', data.totalQuizzes);
            setEl('kpiTotalQuestions', data.totalQuestions);
            setEl('kpiTotalStudents', data.totalStudents);
            setEl('kpiTotalAttempts', data.totalAttempts);
            setEl('kpiPassRate', `${data.passRatePercentage}%`);
        } catch (err) {
            console.error('Failed to load analytics', err);
        }
    };

    const statusBadgeHtml = (status, reason) => {
        if (status === 'APPROVED') {
            return '<span class="badge bg-success-subtle text-success border border-success-subtle">APPROVED</span>';
        }
        if (status === 'PENDING_APPROVAL') {
            return '<span class="badge bg-warning-subtle text-dark border border-warning-subtle">PENDING</span>';
        }
        if (status === 'REJECTED') {
            return `<span class="badge bg-danger-subtle text-danger border border-danger-subtle" title="${escapeHtml(reason || '')}">REJECTED</span>`;
        }
        return `<span class="badge bg-secondary">${escapeHtml(status || 'DRAFT')}</span>`;
    };

    const loadQuizzesTable = async () => {
        const tbody = document.getElementById('adminQuizzesTableBody');
        if (!tbody) return;

        tbody.innerHTML = `<tr><td colspan="9" class="text-center py-3"><div class="spinner-border spinner-border-sm text-primary"></div></td></tr>`;

        try {
            const quizzes = await API.getQuizzes(null, '', true);
            if (!quizzes || quizzes.length === 0) {
                tbody.innerHTML = `<tr><td colspan="9" class="text-center text-muted py-4">No quizzes created yet.</td></tr>`;
                return;
            }

            tbody.innerHTML = quizzes.map(q => {
                const isNeg = q.scoringMode === 'NEGATIVE_MARKING';
                const ratingStr = q.averageRating && q.averageRating > 0 ? `★ ${q.averageRating}` : '—';
                return `
                    <tr>
                        <td class="fw-bold">${q.id}</td>
                        <td>
                            <div class="fw-semibold">${escapeHtml(q.title)}</div>
                            <small class="text-muted">${isNeg ? 'Negative Marking (-1)' : 'Standard Scoring'}</small>
                        </td>
                        <td><span class="badge bg-light text-dark border">${escapeHtml(q.categoryName)}</span></td>
                        <td>${statusBadgeHtml(q.status, q.rejectionReason)}</td>
                        <td class="text-warning fw-semibold">${ratingStr}</td>
                        <td>${q.timeLimitMinutes} min</td>
                        <td>${q.questionCount} (${q.totalMarks} marks)</td>
                        <td>${q.passingScore}%</td>
                        <td class="text-nowrap">
                            <button class="btn btn-sm btn-outline-success me-1" title="Add / Manage Questions" onclick="Admin.openQuestionBuilder(${q.id})">
                                <i class="fas fa-plus-circle me-1"></i> Questions
                            </button>
                            <button class="btn btn-sm btn-outline-primary me-1" title="Edit Quiz" onclick="Admin.openEditQuizModal(${q.id})">
                                <i class="fas fa-edit"></i>
                            </button>
                            <button class="btn btn-sm btn-outline-danger" title="Delete Quiz" onclick="Admin.deleteQuiz(${q.id})">
                                <i class="fas fa-trash"></i>
                            </button>
                        </td>
                    </tr>
                `;
            }).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="9" class="text-danger">Failed to load: ${escapeHtml(err.message)}</td></tr>`;
        }
    };

    const loadPendingQuizzes = async () => {
        const tbody = document.getElementById('adminApprovalsTableBody');
        const badge = document.getElementById('badgePendingCount');
        if (!tbody) return;

        tbody.innerHTML = `<tr><td colspan="7" class="text-center py-3"><div class="spinner-border spinner-border-sm text-warning"></div></td></tr>`;

        try {
            const pending = await API.getPendingQuizzes();
            const count = pending ? pending.length : 0;
            if (badge) {
                badge.textContent = count;
                badge.classList.toggle('d-none', count === 0);
            }

            if (count === 0) {
                tbody.innerHTML = `<tr><td colspan="7" class="text-center text-muted py-4">No quizzes pending approval.</td></tr>`;
                return;
            }

            tbody.innerHTML = pending.map(q => `
                <tr>
                    <td class="fw-bold">${q.id}</td>
                    <td class="fw-semibold">${escapeHtml(q.title)}</td>
                    <td><span class="badge bg-light text-dark border">${escapeHtml(q.categoryName)}</span></td>
                    <td>${escapeHtml(q.createdBy || 'Teacher')}</td>
                    <td>${q.timeLimitMinutes} min</td>
                    <td>${q.questionCount} (${q.totalMarks} marks)</td>
                    <td class="text-nowrap">
                        <button class="btn btn-sm btn-success me-1" onclick="Admin.approveQuiz(${q.id})">
                            <i class="fas fa-check me-1"></i> Approve
                        </button>
                        <button class="btn btn-sm btn-outline-danger" onclick="Admin.openRejectModal(${q.id})">
                            <i class="fas fa-times me-1"></i> Reject
                        </button>
                    </td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="7" class="text-danger">Failed to load pending quizzes: ${escapeHtml(err.message)}</td></tr>`;
        }
    };

    const approveQuiz = async (quizId) => {
        try {
            await API.approveQuiz(quizId);
            App.showToast('Quiz approved and published to catalog!', 'success');
            await loadPendingQuizzes();
            await loadQuizzesTable();
            await loadSystemAlerts();
        } catch (err) {
            App.showToast(err.message, 'danger');
        }
    };

    const openRejectModal = (quizId) => {
        document.getElementById('rejectQuizId').value = quizId;
        document.getElementById('rejectQuizReason').value = '';
        const modal = new bootstrap.Modal(document.getElementById('modalRejectQuiz'));
        modal.show();
    };

    const loadCategoriesList = async () => {
        const container = document.getElementById('adminCategoriesList');
        const selectCat = document.getElementById('adminQuizCategory');
        if (!container) return;

        try {
            const categories = await API.getCategories();
            container.innerHTML = categories.map(c => `
                <div class="list-group-item d-flex justify-content-between align-items-center">
                    <div>
                        <h6 class="mb-0 fw-bold">${escapeHtml(c.name)}</h6>
                        <small class="text-muted">${escapeHtml(c.description || 'No description')}</small>
                    </div>
                    <div>
                        <span class="badge bg-primary rounded-pill me-2">${c.quizCount} Quizzes</span>
                        <button class="btn btn-sm btn-outline-danger" onclick="Admin.deleteCategory(${c.id})">
                            <i class="fas fa-trash"></i>
                        </button>
                    </div>
                </div>
            `).join('');

            if (selectCat) {
                selectCat.innerHTML = categories.map(c => `
                    <option value="${c.id}">${escapeHtml(c.name)}</option>
                `).join('');
            }
        } catch (err) {
            console.error('Failed to load categories', err);
        }
    };

    const loadAllAttemptsTable = async () => {
        const tbody = document.getElementById('adminAttemptsTableBody');
        if (!tbody) return;

        tbody.innerHTML = `<tr><td colspan="7" class="text-center py-3"><div class="spinner-border spinner-border-sm text-primary"></div></td></tr>`;

        try {
            const attempts = await API.getAllAttempts();
            if (!attempts || attempts.length === 0) {
                tbody.innerHTML = `<tr><td colspan="7" class="text-center text-muted py-4">No student attempts recorded yet.</td></tr>`;
                return;
            }

            tbody.innerHTML = attempts.map(a => {
                const date = a.completedAt ? new Date(a.completedAt).toLocaleString() : 'In Progress';
                const mins = Math.floor(a.timeTakenSeconds / 60);
                const secs = a.timeTakenSeconds % 60;
                return `
                    <tr>
                        <td class="fw-semibold">${escapeHtml(a.studentName || a.username)}</td>
                        <td>${escapeHtml(a.quizTitle)}</td>
                        <td>${date}</td>
                        <td>${mins}m ${secs}s</td>
                        <td class="fw-bold">${a.score} / ${a.totalMarks} (${a.percentage}%)</td>
                        <td><span class="badge bg-${a.passed ? 'success' : 'danger'}">${a.passed ? 'PASSED' : 'FAILED'}</span></td>
                        <td>
                            <button class="btn btn-sm btn-outline-primary" onclick="Student.reviewAttempt(${a.attemptId})">
                                <i class="fas fa-eye me-1"></i> Details
                            </button>
                        </td>
                    </tr>
                `;
            }).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="7" class="text-danger">Failed to load: ${escapeHtml(err.message)}</td></tr>`;
        }
    };

    const loadUsersList = async () => {
        const tbody = document.getElementById('adminUsersTableBody');
        if (!tbody) return;

        tbody.innerHTML = `<tr><td colspan="8" class="text-center py-3"><div class="spinner-border spinner-border-sm text-primary"></div></td></tr>`;

        try {
            const users = await API.getUsers();
            if (!users || users.length === 0) {
                tbody.innerHTML = `<tr><td colspan="8" class="text-center text-muted py-4">No users found.</td></tr>`;
                return;
            }

            const currentUser = Auth.getUser();
            tbody.innerHTML = users.map(u => {
                const isSelf = currentUser && currentUser.id === u.id;
                return `
                    <tr>
                        <td class="fw-bold">${u.id}</td>
                        <td class="fw-semibold">${escapeHtml(u.username)}</td>
                        <td>${escapeHtml(u.fullName || '—')}</td>
                        <td class="small text-muted">${escapeHtml(u.email)}</td>
                        <td>
                            <select class="form-select form-select-sm" style="min-width:140px;" onchange="Admin.changeUserRole(${u.id}, this.value)" ${isSelf ? 'disabled' : ''}>
                                <option value="ROLE_STUDENT" ${u.role === 'ROLE_STUDENT' ? 'selected' : ''}>STUDENT</option>
                                <option value="ROLE_TEACHER" ${u.role === 'ROLE_TEACHER' ? 'selected' : ''}>TEACHER</option>
                                <option value="ROLE_ADMIN" ${u.role === 'ROLE_ADMIN' ? 'selected' : ''}>ADMIN</option>
                            </select>
                        </td>
                        <td>${u.totalAttempts}</td>
                        <td>
                            <span class="badge bg-${u.enabled ? 'success' : 'secondary'}">${u.enabled ? 'Active' : 'Disabled'}</span>
                        </td>
                        <td class="text-nowrap">
                            <button class="btn btn-sm btn-outline-${u.enabled ? 'warning' : 'success'} me-1"
                                    onclick="Admin.toggleUserStatus(${u.id}, ${!u.enabled})" ${isSelf ? 'disabled' : ''}>
                                ${u.enabled ? 'Disable' : 'Enable'}
                            </button>
                            <button class="btn btn-sm btn-outline-danger" onclick="Admin.deleteUser(${u.id})" ${isSelf ? 'disabled' : ''}>
                                <i class="fas fa-trash"></i>
                            </button>
                        </td>
                    </tr>
                `;
            }).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="8" class="text-danger">Failed to load users: ${escapeHtml(err.message)}</td></tr>`;
        }
    };

    const changeUserRole = async (userId, newRole) => {
        try {
            await API.updateUserRole(userId, newRole);
            App.showToast(`User role updated to ${newRole.replace('ROLE_', '')}`, 'success');
            await loadUsersList();
        } catch (err) {
            App.showToast(err.message, 'danger');
            await loadUsersList();
        }
    };

    const toggleUserStatus = async (userId, enabled) => {
        try {
            await API.updateUserStatus(userId, enabled);
            App.showToast(`User account ${enabled ? 'enabled' : 'disabled'}`, 'success');
            await loadUsersList();
        } catch (err) {
            App.showToast(err.message, 'danger');
        }
    };

    const deleteUser = async (userId) => {
        if (!confirm('Are you sure you want to delete this user account?')) return;
        try {
            await API.deleteUser(userId);
            App.showToast('User deleted successfully', 'success');
            await loadUsersList();
            await loadAnalytics();
        } catch (err) {
            App.showToast(err.message, 'danger');
        }
    };

    const loadSystemAlerts = async () => {
        const container = document.getElementById('adminAlertsContainer');
        if (!container) return;

        try {
            const alerts = await API.getAlerts();
            if (!alerts || alerts.length === 0) {
                container.innerHTML = '<p class="text-muted small mb-0">No active system alerts.</p>';
                return;
            }
            container.innerHTML = alerts.map(a => {
                const cls = a.severity === 'DANGER' ? 'danger' :
                            a.severity === 'WARNING' ? 'warning' :
                            a.severity === 'SUCCESS' ? 'success' : 'info';
                return `
                    <div class="alert alert-${cls} py-2 px-3 mb-2">
                        <div class="fw-bold small">${escapeHtml(a.title)}</div>
                        <div class="small">${escapeHtml(a.message)}</div>
                    </div>
                `;
            }).join('');
        } catch (err) {
            container.innerHTML = `<div class="alert alert-danger small">${escapeHtml(err.message)}</div>`;
        }
    };

    const loadSystemSettings = async () => {
        try {
            const s = await API.getSettings();
            if (!s) return;
            document.getElementById('settingPlatformName').value = s.platformName || '';
            document.getElementById('settingDefaultTime').value = s.defaultTimeLimitMinutes || 15;
            document.getElementById('settingDefaultPass').value = s.defaultPassingScore || 50;
            document.getElementById('settingAnnouncement').value = s.announcement || '';
            document.getElementById('settingAllowRegistration').checked = s.allowRegistrations !== false;
            document.getElementById('settingMaintenanceMode').checked = !!s.maintenanceMode;
        } catch (err) {
            console.error('Failed to load system settings:', err);
        }
    };

    const openCreateQuizModal = () => {
        document.getElementById('formCreateQuiz').reset();
        document.getElementById('adminQuizId').value = '';
        const defaults = App.getPublicSettings ? App.getPublicSettings() : {};
        document.getElementById('adminQuizTime').value = defaults.defaultTimeLimitMinutes || 15;
        document.getElementById('adminQuizPassScore').value = defaults.defaultPassingScore || 60;
        const scoringSelect = document.getElementById('adminQuizScoringMode');
        if (scoringSelect) scoringSelect.value = 'STANDARD';
        document.getElementById('modalCreateQuizTitle').textContent = 'Create New Quiz';
        const modal = new bootstrap.Modal(document.getElementById('modalCreateQuiz'));
        modal.show();
    };

    const openEditQuizModal = async (quizId) => {
        try {
            const quiz = await API.getQuiz(quizId);
            document.getElementById('adminQuizId').value = quiz.id;
            document.getElementById('adminQuizTitle').value = quiz.title;
            document.getElementById('adminQuizDesc').value = quiz.description || '';
            document.getElementById('adminQuizCategory').value = quiz.categoryId;
            document.getElementById('adminQuizTime').value = quiz.timeLimitMinutes;
            document.getElementById('adminQuizPassScore').value = quiz.passingScore;
            const scoringSelect = document.getElementById('adminQuizScoringMode');
            if (scoringSelect) scoringSelect.value = quiz.scoringMode || 'STANDARD';
            document.getElementById('adminQuizRandomize').checked = !!quiz.randomizeQuestions;

            document.getElementById('modalCreateQuizTitle').textContent = 'Edit Quiz Details';
            const modal = new bootstrap.Modal(document.getElementById('modalCreateQuiz'));
            modal.show();
        } catch (err) {
            App.showToast(err.message, 'danger');
        }
    };

    const deleteQuiz = async (id) => {
        if (!confirm('Are you sure you want to delete this quiz? All associated questions and student attempts will also be deleted.')) return;
        try {
            await API.deleteQuiz(id);
            App.showToast('Quiz deleted successfully', 'success');
            await loadAdminData();
        } catch (err) {
            App.showToast(err.message, 'danger');
        }
    };

    const deleteCategory = async (id) => {
        if (!confirm('Are you sure you want to delete this category?')) return;
        try {
            await API.deleteCategory(id);
            App.showToast('Category deleted successfully', 'success');
            await loadCategoriesList();
            await loadAnalytics();
        } catch (err) {
            App.showToast(err.message, 'danger');
        }
    };

    const openQuestionBuilder = async (quizId) => {
        currentQuizForQuestion = quizId;
        document.getElementById('builderQuizTitle').textContent = 'Loading quiz...';
        document.getElementById('formSaveQuestion').reset();

        try {
            const quiz = await API.getQuiz(quizId);
            document.getElementById('builderQuizTitle').textContent = quiz ? quiz.title : `Quiz #${quizId}`;
        } catch (e) {
            document.getElementById('builderQuizTitle').textContent = `Quiz #${quizId}`;
        }

        await loadExistingQuestions(quizId);
        resetQuestionBuilderForm();

        const modal = new bootstrap.Modal(document.getElementById('modalQuestionBuilder'));
        modal.show();
    };

    const loadExistingQuestions = async (quizId) => {
        const container = document.getElementById('builderQuestionsList');
        if (!container) return;

        try {
            const questions = await API.getQuizQuestions(quizId);
            if (!questions || questions.length === 0) {
                container.innerHTML = `<p class="text-muted small">No questions created yet for this quiz.</p>`;
                return;
            }

            container.innerHTML = questions.map((q, idx) => `
                <div class="card mb-2 border shadow-none">
                    <div class="card-body p-3">
                        <div class="d-flex justify-content-between align-items-start">
                            <span class="badge bg-secondary mb-1">Q${idx + 1} (${q.marks} mark${q.marks > 1 ? 's' : ''})</span>
                            <button class="btn btn-sm text-danger p-0 border-0" onclick="Admin.deleteQuestion(${q.id})" title="Delete question">
                                <i class="fas fa-trash-alt"></i>
                            </button>
                        </div>
                        <p class="mb-1 small fw-semibold text-truncate" title="${escapeHtml(q.questionText)}">${escapeHtml(q.questionText)}</p>
                        <div class="small text-muted">Options: ${q.options.length} | Type: ${q.questionType}</div>
                    </div>
                </div>
            `).join('');
        } catch (err) {
            container.innerHTML = `<p class="text-danger small">Failed to load questions</p>`;
        }
    };

    const resetQuestionBuilderForm = () => {
        document.getElementById('builderQuestionText').value = '';
        document.getElementById('builderQuestionType').value = 'SINGLE_CHOICE';
        document.getElementById('builderQuestionMarks').value = '1';
        document.getElementById('builderQuestionExplanation').value = '';
        handleQuestionTypeChange('SINGLE_CHOICE');
    };

    const handleQuestionTypeChange = (type) => {
        const container = document.getElementById('builderOptionsContainer');
        const btnAdd = document.getElementById('btnAddOptionRow');

        if (type === 'TRUE_FALSE') {
            if (btnAdd) btnAdd.classList.add('d-none');
            container.innerHTML = `
                <div class="input-group mb-2 option-row">
                    <div class="input-group-text">
                        <input class="form-check-input mt-0 opt-correct-check" type="radio" name="optCorrect" value="0" checked>
                    </div>
                    <input type="text" class="form-control opt-text" value="True" readonly>
                </div>
                <div class="input-group mb-2 option-row">
                    <div class="input-group-text">
                        <input class="form-check-input mt-0 opt-correct-check" type="radio" name="optCorrect" value="1">
                    </div>
                    <input type="text" class="form-control opt-text" value="False" readonly>
                </div>
            `;
        } else {
            if (btnAdd) btnAdd.classList.remove('d-none');
            container.innerHTML = '';
            addOptionRow(type === 'MULTIPLE_CHOICE');
            addOptionRow(type === 'MULTIPLE_CHOICE');
            addOptionRow(type === 'MULTIPLE_CHOICE');
            addOptionRow(type === 'MULTIPLE_CHOICE');
        }
    };

    const addOptionRow = (isMulti = false) => {
        const container = document.getElementById('builderOptionsContainer');
        if (!container) return;

        const rowCount = container.querySelectorAll('.option-row').length;
        const inputType = isMulti ? 'checkbox' : 'radio';

        const row = document.createElement('div');
        row.className = 'input-group mb-2 option-row';
        row.innerHTML = `
            <div class="input-group-text" title="Check if this option is correct">
                <input class="form-check-input mt-0 opt-correct-check" type="${inputType}" name="optCorrect" value="${rowCount}" ${rowCount === 0 ? 'checked' : ''}>
            </div>
            <input type="text" class="form-control opt-text" placeholder="Option ${rowCount + 1} text..." required>
            ${rowCount >= 2 ? `
                <button class="btn btn-outline-danger" type="button" onclick="this.closest('.option-row').remove()">
                    <i class="fas fa-times"></i>
                </button>
            ` : ''}
        `;
        container.appendChild(row);
    };

    const handleSaveQuestion = async () => {
        if (!currentQuizForQuestion) return;

        const text = document.getElementById('builderQuestionText').value.trim();
        const type = document.getElementById('builderQuestionType').value;
        const marks = Number(document.getElementById('builderQuestionMarks').value) || 1;
        const explanation = document.getElementById('builderQuestionExplanation').value.trim();

        const optionRows = document.querySelectorAll('#builderOptionsContainer .option-row');
        const options = [];

        optionRows.forEach(row => {
            const optText = row.querySelector('.opt-text').value.trim();
            const isCorrect = row.querySelector('.opt-correct-check').checked;
            if (optText) {
                options.push({ optionText: optText, isCorrect });
            }
        });

        if (options.length < 2) {
            App.showToast('Please provide at least 2 options for the question.', 'warning');
            return;
        }

        const hasCorrect = options.some(o => o.isCorrect);
        if (!hasCorrect) {
            App.showToast('Please select at least one correct option.', 'warning');
            return;
        }

        try {
            await API.addQuestion(currentQuizForQuestion, {
                questionText: text,
                questionType: type,
                marks,
                explanation,
                options
            });

            App.showToast('Question added successfully!', 'success');
            resetQuestionBuilderForm();
            await loadExistingQuestions(currentQuizForQuestion);
            await loadQuizzesTable();
            await loadAnalytics();
        } catch (err) {
            App.showToast(err.message, 'danger');
        }
    };

    const deleteQuestion = async (questionId) => {
        if (!confirm('Are you sure you want to delete this question?')) return;
        try {
            await API.deleteQuestion(questionId);
            App.showToast('Question deleted successfully', 'success');
            await loadExistingQuestions(currentQuizForQuestion);
            await loadQuizzesTable();
            await loadAnalytics();
        } catch (err) {
            App.showToast(err.message, 'danger');
        }
    };

    const escapeHtml = (str) => {
        if (str === null || str === undefined) return '';
        const div = document.createElement('div');
        div.textContent = String(str);
        return div.innerHTML;
    };

    return {
        init,
        loadAdminData,
        loadPendingQuizzes,
        approveQuiz,
        openRejectModal,
        loadUsersList,
        changeUserRole,
        toggleUserStatus,
        deleteUser,
        loadSystemAlerts,
        openCreateQuizModal,
        openEditQuizModal,
        deleteQuiz,
        deleteCategory,
        openQuestionBuilder,
        deleteQuestion
    };
})();
