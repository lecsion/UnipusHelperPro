(() => {
    "use strict";

    const $ = (selector) => document.querySelector(selector);
    const $$ = (selector) => Array.from(document.querySelectorAll(selector));
    const tokenKey = "unipus.web.token";
    const themeKey = "unipus.web.theme";

    const icons = {
        task: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M7 4.5h10a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-11a2 2 0 0 1 2-2Z"/><path d="M8.5 9h7M8.5 12.5h7M8.5 16h4.5"/></svg>',
        play: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="m8 5 11 7-11 7V5Z"/></svg>',
        pause: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M8 5v14M16 5v14"/></svg>',
        stop: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M7 7h10v10H7z"/></svg>',
        settings: '<svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="3"/><path d="M19 12a7 7 0 0 0-.1-1.2l2-1.5-2-3.4-2.4 1a7.5 7.5 0 0 0-2-1.2L14.1 3H9.9l-.4 2.7a7.5 7.5 0 0 0-2 1.2l-2.4-1-2 3.4 2 1.5A7 7 0 0 0 5 12c0 .4 0 .8.1 1.2l-2 1.5 2 3.4 2.4-1a7.5 7.5 0 0 0 2 1.2l.4 2.7h4.2l.4-2.7a7.5 7.5 0 0 0 2-1.2l2.4 1 2-3.4-2-1.5c.1-.4.1-.8.1-1.2Z"/></svg>',
        chevron: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="m9 6 6 6-6 6"/></svg>',
        book: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H20v16H6.5A2.5 2.5 0 0 0 4 21.5v-16Z"/><path d="M4 18.5A2.5 2.5 0 0 1 6.5 16H20"/></svg>',
        add: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 5v14M5 12h14"/></svg>',
        user: '<svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="8" r="3.5"/><path d="M5 20c.7-3.5 3.4-5.5 7-5.5s6.3 2 7 5.5"/></svg>',
        lock: '<svg viewBox="0 0 24 24" aria-hidden="true"><rect x="5" y="10" width="14" height="10" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3"/></svg>',
        folder: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3.5 7.5h6l2 2h9v9h-17v-11Z"/></svg>',
        copy: '<svg viewBox="0 0 24 24" aria-hidden="true"><rect x="8" y="8" width="11" height="11" rx="2"/><path d="M16 8V6a2 2 0 0 0-2-2H6a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h2"/></svg>'
    };

    const statusClass = {
        INITIALIZING: "status-initializing",
        READY: "status-ready",
        NEED_OPERATION: "status-need_operation",
        WAITING: "status-waiting",
        RUNNING: "status-running",
        PAUSED: "status-paused",
        COMPLETED: "status-completed",
        ERROR: "status-error"
    };

    let token = "";
    let tasks = [];
    let logs = [];
    let lastLogId = 0;
    let lastNoticeId = 0;
    let networkRecords = [];
    let stateTimer = null;
    let networkTimer = null;
    let refreshing = false;
    let connection = "connecting";
    let detailTaskId = null;
    let courseState = null;
    let autoOpenedCourseTasks = new Set();
    let modalDismiss = null;
    let lastRenderedVersion = "";

    function boot() {
        readToken();
        initTheme();
        bindEvents();
        if (!token) {
            showFatal("本地访问令牌缺失。请关闭程序后重新启动 Unipus Helper Pro。");
            return;
        }
        refreshState();
        stateTimer = window.setInterval(() => {
            if (!document.hidden) refreshState();
        }, 1100);
        document.addEventListener("visibilitychange", () => {
            if (!document.hidden) refreshState();
        });
    }

    function readToken() {
        const url = new URL(window.location.href);
        const fromUrl = url.searchParams.get("token");
        if (fromUrl) {
            sessionStorage.setItem(tokenKey, fromUrl);
            url.searchParams.delete("token");
            history.replaceState(null, "", url.pathname + url.hash);
        }
        token = sessionStorage.getItem(tokenKey) || "";
    }

    function initTheme() {
        const saved = localStorage.getItem(themeKey) || "dark";
        document.documentElement.dataset.theme = saved;
    }

    function bindEvents() {
        $("#addTaskButton").addEventListener("click", openLoginModal);
        $("#logsButton").addEventListener("click", () => openDrawer("logs"));
        $("#networkButton").addEventListener("click", () => openDrawer("network"));
        $("#reportButton").addEventListener("click", generateReport);
        $("#clearButton").addEventListener("click", clearAllTasks);
        $("#reloadButton").addEventListener("click", () => window.location.reload());
        $("#themeButton").addEventListener("click", toggleTheme);
        $("#drawerClose").addEventListener("click", closeDrawer);
        $("#logSearch").addEventListener("input", renderLogs);
        $("#logLevel").addEventListener("change", renderLogs);
        $("#clearLogsButton").addEventListener("click", clearLogs);
        $("#networkSearch").addEventListener("input", renderNetwork);
        $("#refreshNetworkButton").addEventListener("click", loadNetwork);
        $("#clearNetworkButton").addEventListener("click", clearNetwork);

        $$(".drawer-tab").forEach((button) => {
            button.addEventListener("click", () => switchDrawerTab(button.dataset.drawerTab));
        });

        document.addEventListener("click", handleDocumentClick);
        document.addEventListener("keydown", (event) => {
            if (event.key !== "Escape") return;
            if (modalRootHasContent()) closeModal();
            else closeDrawer();
        });
    }

    function handleDocumentClick(event) {
        const closeTrigger = event.target.closest("[data-close-modal]");
        if (closeTrigger) {
            closeModal();
            return;
        }

        const openLogin = event.target.closest("[data-open-login]");
        if (openLogin) {
            openLogin.preventDefault();
            openLoginModal();
            return;
        }

        const manage = event.target.closest("[data-open-details]");
        if (manage) {
            openDetails(manage.dataset.taskId);
            return;
        }

        const courseButton = event.target.closest("[data-open-course]");
        if (courseButton) {
            openCourseSelection(courseButton.dataset.taskId);
            return;
        }

        const actionButton = event.target.closest("[data-task-action]");
        if (actionButton) {
            performTaskAction(actionButton.dataset.taskId, actionButton.dataset.taskAction, actionButton);
            return;
        }

        const removeButton = event.target.closest("[data-task-remove]");
        if (removeButton) {
            removeTask(removeButton.dataset.taskRemove);
            return;
        }

        const resource = event.target.closest("[data-resource-index]");
        if (resource && courseState) {
            courseState.resourceIndex = Number(resource.dataset.resourceIndex);
            updateCourseSelectionUi();
            return;
        }

        const reveal = event.target.closest("[data-reveal-path]");
        if (reveal) {
            postHostMessage({ type: "reveal", path: reveal.dataset.revealPath });
            return;
        }

        const copy = event.target.closest("[data-copy-path]");
        if (copy) {
            copyText(copy.dataset.copyPath, copy);
            return;
        }

        const backdrop = event.target.closest(".modal-backdrop");
        if (backdrop && event.target === backdrop) closeModal();
    }

    async function api(path, options = {}) {
        const headers = { "X-Unipus-Token": token };
        const init = { method: options.method || "GET", headers };
        if (options.body !== undefined) {
            headers["Content-Type"] = "application/json";
            init.body = JSON.stringify(options.body);
        }

        let response;
        try {
            response = await fetch(path, init);
        } catch (error) {
            setConnection("offline");
            throw new Error("无法连接本地引擎，请确认程序仍在运行");
        }

        let data = null;
        try {
            data = await response.json();
        } catch (ignored) {
            data = null;
        }

        if (response.status === 401) {
            showFatal((data && data.message) || "本地会话已失效，请重新启动程序。");
            throw new Error((data && data.message) || "未授权");
        }

        if (!response.ok) {
            const error = new Error((data && data.message) || `请求失败 (${response.status})`);
            error.code = data && data.error;
            throw error;
        }
        return data;
    }

    async function refreshState() {
        if (refreshing || !token) return;
        refreshing = true;
        try {
            const data = await api(`/api/state?logAfter=${lastLogId}&noticeAfter=${lastNoticeId}`);
            setConnection("online");
            tasks = Array.isArray(data.tasks) ? data.tasks : [];
            appendLogs(Array.isArray(data.logs) ? data.logs : []);
            consumeNotices(Array.isArray(data.notices) ? data.notices : []);
            if (data.version && data.version !== lastRenderedVersion) {
                lastRenderedVersion = data.version;
                $("#versionText").textContent = data.version;
            }
            renderDashboard();
        } catch (error) {
            setConnection("offline");
        } finally {
            refreshing = false;
        }
    }

    function setConnection(mode) {
        if (connection === mode) return;
        connection = mode;
        const pill = $("#connectionPill");
        pill.classList.remove("is-online", "is-offline", "is-connecting");
        pill.classList.add(mode === "online" ? "is-online" : mode === "offline" ? "is-offline" : "is-connecting");
        $("#connectionText").textContent = mode === "online" ? "已连接" : mode === "offline" ? "连接中断" : "连接中";
    }

    function renderDashboard() {
        const total = tasks.length;
        const running = tasks.filter((task) => task.status === "RUNNING" || task.status === "WAITING").length;
        const completed = tasks.filter((task) => task.status === "COMPLETED").length;
        let completedPoints = 0;
        let totalPoints = 0;
        tasks.forEach((task) => {
            completedPoints += Number(task.completed) || 0;
            totalPoints += Number(task.total) || 0;
        });
        const aggregate = totalPoints > 0 ? Math.round((completedPoints * 100) / totalPoints) : 0;

        $("#statTotal").textContent = total;
        $("#statRunning").textContent = running;
        $("#statCompleted").textContent = completed;
        $("#statProgress").textContent = `${aggregate}%`;

        const grid = $("#taskGrid");
        if (!tasks.length) {
            grid.innerHTML = `
                <div class="empty-state">
                    <div class="empty-art">${icons.task}</div>
                    <h3>还没有学习任务</h3>
                    <p>添加一个 U校园账号，登录成功后即可选择课程并启动自动学习。账号密码只会发送到 U校园，不会写入项目文件。</p>
                    <button class="primary-button" type="button" data-open-login>${icons.add}添加第一个账号</button>
                </div>`;
        } else {
            grid.innerHTML = tasks.map(taskCard).join("");
        }

        refreshOpenDetails();
        maybeOpenCoursePrompt();
    }

    function taskCard(task) {
        const status = statusClass[task.status] || "status-ready";
        const user = task.user || {};
        const subtitle = [user.school, user.name || user.username].filter(Boolean).join(" · ") || "U校园账号";
        const actions = taskActions(task, false);
        const classes = ["task-card"];
        if (task.status === "RUNNING" || task.status === "WAITING") classes.push("is-running");
        if (task.status === "ERROR") classes.push("is-error");

        return `
            <article class="${classes.join(" ")}">
                <div class="task-top">
                    <div class="task-mark">${icons.book}</div>
                    <div class="task-heading">
                        <h3 title="${escapeHtml(task.name)}">${escapeHtml(task.name || "未命名任务")}</h3>
                        <p title="${escapeHtml(subtitle)}">${escapeHtml(subtitle)}</p>
                    </div>
                    <span class="status-badge ${status}">${escapeHtml(task.statusText || task.status)}</span>
                </div>
                <p class="task-description">${escapeHtml(task.description || "等待下一步操作")}</p>
                <div class="progress-block">
                    <div class="progress-meta">
                        <span>必修知识点</span>
                        <strong>${Number(task.completed) || 0} / ${Number(task.total) || 0} · ${Number(task.percent) || 0}%</strong>
                    </div>
                    <progress max="100" value="${clamp(Number(task.percent) || 0, 0, 100)}"></progress>
                </div>
                <div class="task-actions">${actions}</div>
            </article>`;
    }

    function taskActions(task, detailed) {
        const buttons = [];
        const disabled = task.busy ? " disabled" : "";
        if (task.needsCourseSelection) {
            buttons.push(`<button class="task-action primary" type="button" data-open-course data-task-id="${escapeHtml(task.id)}">${icons.chevron}选择教程</button>`);
        } else if (task.canStart) {
            const label = task.status === "ERROR" ? "重试" : "启动";
            buttons.push(`<button class="task-action primary" type="button" data-task-action="start" data-task-id="${escapeHtml(task.id)}"${disabled}>${icons.play}${label}</button>`);
        }

        if (task.canResume && task.status !== "NEED_OPERATION" && task.status !== "RUNNING") {
            const label = task.status === "WAITING" ? "跳过等待" : "继续";
            buttons.push(`<button class="task-action" type="button" data-task-action="resume" data-task-id="${escapeHtml(task.id)}"${disabled}>${icons.play}${label}</button>`);
        }

        if (task.canPause && task.status !== "NEED_OPERATION") {
            buttons.push(`<button class="task-action warn" type="button" data-task-action="pause" data-task-id="${escapeHtml(task.id)}"${disabled}>${icons.pause}暂停</button>`);
        }

        if (task.canStop) {
            buttons.push(`<button class="task-action danger" type="button" data-task-action="stop" data-task-id="${escapeHtml(task.id)}"${disabled}>${icons.stop}停止</button>`);
        }

        buttons.push(`<button class="task-action ghost" type="button" data-open-details data-task-id="${escapeHtml(task.id)}">${icons.settings}管理</button>`);
        return buttons.join("");
    }

    function maybeOpenCoursePrompt() {
        if (modalRootHasContent()) return;
        const waiting = tasks.find((task) => task.needsCourseSelection && !autoOpenedCourseTasks.has(task.id));
        if (!waiting) return;
        autoOpenedCourseTasks.add(waiting.id);
        openCourseSelection(waiting.id, true);
    }

    function openLoginModal() {
        closeModal();
        const remembered = localStorage.getItem("unipus.web.username") || "";
        openModal(`
            <div class="modal-backdrop">
                <form class="modal" id="loginForm">
                    <div class="modal-header">
                        <div>
                            <span class="section-kicker">SIGN IN</span>
                            <h2>添加 U校园账号</h2>
                            <p>登录信息由原项目 Java 引擎直接提交到 U校园，不会保存到本地。</p>
                        </div>
                        <button class="icon-button" type="button" data-close-modal aria-label="关闭">✕</button>
                    </div>
                    <div class="modal-body form-stack">
                        <label class="field">
                            <span>用户名 / 手机号 / 邮箱</span>
                            <div class="input-wrap">${icons.user}<input id="usernameInput" name="username" value="${escapeHtml(remembered)}" autocomplete="username" required></div>
                        </label>
                        <label class="field">
                            <span>密码</span>
                            <div class="input-wrap">${icons.lock}<input id="passwordInput" name="password" type="password" autocomplete="current-password" required></div>
                        </label>
                        <div class="form-row">
                            <label class="check-label"><input id="rememberUsername" type="checkbox" ${remembered ? "checked" : ""}>记住用户名</label>
                            <label class="check-label"><input id="showPassword" type="checkbox">显示密码</label>
                        </div>
                        <div class="form-error" id="loginError"></div>
                    </div>
                    <div class="modal-footer">
                        <button class="ghost-button" type="button" data-close-modal>取消</button>
                        <button class="primary-button" id="loginSubmit" type="submit">${icons.chevron}登录并添加</button>
                    </div>
                </form>
            </div>`);

        const form = $("#loginForm");
        const errorBox = $("#loginError");
        const submit = $("#loginSubmit");
        const username = $("#usernameInput");
        const password = $("#passwordInput");

        $("#showPassword").addEventListener("change", (event) => {
            password.type = event.target.checked ? "text" : "password";
        });

        form.addEventListener("submit", async (event) => {
            event.preventDefault();
            errorBox.classList.remove("is-visible");
            submit.disabled = true;
            const original = submit.innerHTML;
            submit.innerHTML = '<span class="spinner"></span>正在登录…';

            try {
                await api("/api/tasks", {
                    method: "POST",
                    body: { username: username.value.trim(), password: password.value }
                });
                if ($("#rememberUsername").checked) localStorage.setItem("unipus.web.username", username.value.trim());
                else localStorage.removeItem("unipus.web.username");
                closeModal();
                showToast("success", "账号已添加", "登录成功，任务已进入队列。");
                await refreshState();
            } catch (error) {
                errorBox.textContent = error.message || "登录失败，请检查账号密码";
                errorBox.classList.add("is-visible");
                submit.disabled = false;
                submit.innerHTML = original;
            }
        });

        window.setTimeout(() => {
            (username.value ? password : username).focus();
        }, 40);
    }

    function openDetails(taskId) {
        const task = findTask(taskId);
        if (!task) return;
        detailTaskId = taskId;
        openModal(`
            <div class="modal-backdrop">
                <div class="modal modal-wide" data-detail-id="${escapeHtml(taskId)}">
                    <div class="modal-header">
                        <div>
                            <span class="section-kicker">TASK DETAILS</span>
                            <h2>任务详情</h2>
                            <p>状态、账号信息与运行控制。</p>
                        </div>
                        <button class="icon-button" type="button" data-close-modal aria-label="关闭">✕</button>
                    </div>
                    <div class="modal-body" id="detailContent">${detailBody(task)}</div>
                    <div class="modal-footer">
                        <button class="ghost-button" type="button" data-close-modal>关闭</button>
                    </div>
                </div>
            </div>`);
    }

    function detailBody(task) {
        const user = task.user || {};
        const status = statusClass[task.status] || "status-ready";
        return `
            <div class="detail-grid">
                <div class="detail-item"><span>任务名称</span><strong>${escapeHtml(task.name || "未命名任务")}</strong></div>
                <div class="detail-item"><span>状态</span><div class="status-badge ${status}">${escapeHtml(task.statusText || task.status)}</div></div>
                <div class="detail-item"><span>账号</span><strong>${escapeHtml(user.username || "未知")}</strong></div>
                <div class="detail-item"><span>学校 / 姓名</span><strong>${escapeHtml([user.school, user.name].filter(Boolean).join(" / ") || "未获取")}</strong></div>
                <div class="detail-item"><span>进度</span><strong>${Number(task.completed) || 0} / ${Number(task.total) || 0} (${Number(task.percent) || 0}%)</strong></div>
                <div class="detail-item"><span>任务 ID</span><code title="${escapeHtml(task.id)}">${escapeHtml(task.id)}</code></div>
            </div>
            <div class="detail-note">${escapeHtml(task.description || "暂无状态描述")}</div>
            <div class="detail-actions">${taskActions(task, true)}
                <button class="task-action danger" type="button" data-task-remove="${escapeHtml(task.id)}">${icons.stop}移除任务</button>
            </div>`;
    }

    function refreshOpenDetails() {
        if (!detailTaskId) return;
        const container = $("#detailContent");
        if (!container) {
            detailTaskId = null;
            return;
        }
        const task = findTask(detailTaskId);
        if (!task) {
            closeModal();
            detailTaskId = null;
            return;
        }
        container.innerHTML = detailBody(task);
    }

    function openCourseSelection(taskId, automatic = false) {
        const task = findTask(taskId);
        if (!task) return;
        if (!task.courseList || !task.courseList.length) {
            showToast("warning", "暂未获取课程", "请稍等片刻后再试，或查看运行日志。");
            return;
        }
        const firstCourse = task.courseList[0];
        let resourceIndex = 0;
        if (firstCourse.resources && firstCourse.resources.length === 1) resourceIndex = 0;
        courseState = { taskId, courseIndex: 0, resourceIndex, automatic };

        const options = task.courseList.map((course, index) =>
            `<option value="${index}">${escapeHtml(course.name)}${course.className ? ` · ${escapeHtml(course.className)}` : ""}</option>`
        ).join("");

        openModal(`
            <div class="modal-backdrop">
                <div class="modal modal-wide" data-course-task-id="${escapeHtml(taskId)}">
                    <div class="modal-header">
                        <div>
                            <span class="section-kicker">COURSE PICKER</span>
                            <h2>选择课程与教程</h2>
                            <p>任务正在等待选择。确认后会自动继续运行。</p>
                        </div>
                        <button class="icon-button" type="button" data-close-modal aria-label="关闭">✕</button>
                    </div>
                    <div class="modal-body">
                        <div class="course-layout">
                            <div class="course-sidebar">
                                <h3>课程</h3>
                                <select class="course-select" id="courseSelect">${options}</select>
                                <div class="course-meta" id="courseMeta"></div>
                            </div>
                            <div class="resource-panel">
                                <h3>教程</h3>
                                <div class="resource-list" id="resourceList"></div>
                            </div>
                        </div>
                    </div>
                    <div class="modal-footer">
                        <button class="ghost-button" type="button" data-close-modal>稍后再说</button>
                        <button class="primary-button" id="courseConfirm" type="button">${icons.chevron}确认并继续</button>
                    </div>
                </div>
            </div>`);

        $("#courseSelect").addEventListener("change", (event) => {
            courseState.courseIndex = Number(event.target.value);
            courseState.resourceIndex = 0;
            updateCourseSelectionUi();
        });
        $("#courseConfirm").addEventListener("click", confirmCourseSelection);
        updateCourseSelectionUi();
    }

    function updateCourseSelectionUi() {
        if (!courseState) return;
        const task = findTask(courseState.taskId);
        if (!task || !task.courseList) return;
        const course = task.courseList[courseState.courseIndex];
        if (!course) return;
        const resources = course.resources || [];
        if (courseState.resourceIndex >= resources.length) courseState.resourceIndex = Math.max(0, resources.length - 1);

        $("#courseMeta").innerHTML = `${icons.book}<div class="course-meta-copy">${escapeHtml(course.gradeName || "课程")}<br>${resources.length} 个教程</div>`;
        $("#resourceList").innerHTML = resources.length ? resources.map((resource, index) => `
            <button class="resource-option ${index === courseState.resourceIndex ? "is-selected" : ""}" type="button" data-resource-index="${index}">
                <span><strong>${escapeHtml(resource.name || "未命名教程")}</strong><small>必修知识点 ${Number(resource.completed) || 0} / ${Number(resource.total) || 0}</small></span>
                <span class="resource-badge">${resource.total ? Math.round(((Number(resource.completed) || 0) * 100) / Number(resource.total)) : 0}%</span>
            </button>`).join("") : '<div class="drawer-empty">该课程没有可用教程</div>';
        $("#courseConfirm").disabled = resources.length === 0;
    }

    async function confirmCourseSelection() {
        if (!courseState) return;
        const button = $("#courseConfirm");
        button.disabled = true;
        const original = button.innerHTML;
        button.innerHTML = '<span class="spinner"></span>正在继续…';
        try {
            await api(`/api/tasks/${encodeURIComponent(courseState.taskId)}/course`, {
                method: "POST",
                body: { courseIndex: courseState.courseIndex, resourceIndex: courseState.resourceIndex }
            });
            const taskId = courseState.taskId;
            courseState = null;
            closeModal();
            autoOpenedCourseTasks.delete(taskId);
            showToast("success", "教程已选择", "任务将继续运行。");
            await refreshState();
        } catch (error) {
            button.disabled = false;
            button.innerHTML = original;
            showToast("error", "选择失败", error.message);
        }
    }

    async function performTaskAction(taskId, action, button) {
        if (action === "stop") {
            const ok = await askConfirm("停止任务", "停止后会保留任务，你可以稍后重新启动。", "停止任务", true);
            if (!ok) return;
        }

        if (button) button.disabled = true;
        try {
            await api(`/api/tasks/${encodeURIComponent(taskId)}/${action}`, { method: "POST" });
            const labels = { start: "任务已启动", pause: "任务已暂停", resume: "任务已继续", stop: "任务已停止" };
            showToast("success", labels[action] || "操作成功", "");
            await refreshState();
        } catch (error) {
            if (button) button.disabled = false;
            showToast("error", "操作失败", error.message);
        }
    }

    async function removeTask(taskId) {
        const ok = await askConfirm("移除任务", "该任务会停止并从列表中移除，确定继续吗？", "移除任务", true);
        if (!ok) return;
        try {
            await api(`/api/tasks/${encodeURIComponent(taskId)}`, { method: "DELETE" });
            if (detailTaskId === taskId) closeModal();
            showToast("success", "任务已移除", "");
            await refreshState();
        } catch (error) {
            showToast("error", "移除失败", error.message);
        }
    }

    async function clearAllTasks() {
        if (!tasks.length) return;
        const ok = await askConfirm("清空所有任务", "所有正在运行的任务都会停止并从列表中移除。", "全部清空", true);
        if (!ok) return;
        try {
            await api("/api/tasks/clear", { method: "POST" });
            closeModal();
            showToast("success", "任务已清空", "");
            await refreshState();
        } catch (error) {
            showToast("error", "清空失败", error.message);
        }
    }

    async function generateReport() {
        const button = $("#reportButton");
        button.disabled = true;
        try {
            const result = await api("/api/report", { method: "POST" });
            openModal(`
                <div class="modal-backdrop">
                    <div class="modal">
                        <div class="modal-header">
                            <div><span class="section-kicker">DIAGNOSTIC REPORT</span><h2>诊断报告已生成</h2><p>报告已过滤部分敏感信息，仍请谨慎分享。</p></div>
                            <button class="icon-button" type="button" data-close-modal aria-label="关闭">✕</button>
                        </div>
                        <div class="modal-body"><div class="detail-note">${escapeHtml(result.path || "")}</div></div>
                        <div class="modal-footer">
                            <button class="ghost-button" type="button" data-close-modal>关闭</button>
                            <button class="ghost-button" type="button" data-copy-path="${escapeHtml(result.path || "")}">${icons.copy}复制路径</button>
                            <button class="primary-button" type="button" data-reveal-path="${escapeHtml(result.path || "")}">${icons.folder}在文件夹中显示</button>
                        </div>
                    </div>
                </div>`);
        } catch (error) {
            showToast("error", "生成报告失败", error.message);
        } finally {
            button.disabled = false;
        }
    }

    function appendLogs(items) {
        let changed = false;
        items.forEach((item) => {
            if (Number(item.id) <= lastLogId) return;
            logs.push(item);
            lastLogId = Number(item.id);
            changed = true;
        });
        if (logs.length > 2500) logs.splice(0, logs.length - 2500);
        if (changed && $("#drawer").classList.contains("is-open") && !$("#logsPanel").hidden) renderLogs();
    }

    function renderLogs() {
        const list = $("#logList");
        const query = $("#logSearch").value.trim().toLowerCase();
        const minimum = levelValue($("#logLevel").value);
        const filtered = logs.filter((entry) => {
            if (levelValue(entry.level) < minimum) return false;
            if (!query) return true;
            return `${entry.message || ""} ${entry.logger || ""} ${entry.thread || ""}`.toLowerCase().includes(query);
        });

        if (!filtered.length) {
            list.innerHTML = '<div class="drawer-empty">暂无日志</div>';
            return;
        }

        const nearBottom = list.scrollHeight - list.scrollTop - list.clientHeight < 80;
        list.innerHTML = filtered.map((entry) => {
            const level = String(entry.level || "INFO").toLowerCase();
            return `<div class="log-row">
                <span class="log-time">${escapeHtml(entry.timeText || "")}</span>
                <span class="log-level ${escapeHtml(level)}">${escapeHtml(entry.level || "")}</span>
                <div class="log-message"><span class="log-logger">${escapeHtml(entry.logger || "")}${entry.thread ? ` · ${escapeHtml(entry.thread)}` : ""}</span>${escapeHtml(entry.message || "")}</div>
            </div>`;
        }).join("");
        if (nearBottom) list.scrollTop = list.scrollHeight;
    }

    async function clearLogs() {
        try {
            await api("/api/logs/clear", { method: "POST" });
            logs = [];
            renderLogs();
        } catch (error) {
            showToast("error", "清空日志失败", error.message);
        }
    }

    async function loadNetwork() {
        try {
            const data = await api("/api/network");
            networkRecords = Array.isArray(data.records) ? data.records : [];
            renderNetwork();
        } catch (error) {
            showToast("error", "读取网络记录失败", error.message);
        }
    }

    function renderNetwork() {
        const list = $("#networkList");
        const query = $("#networkSearch").value.trim().toLowerCase();
        const filtered = networkRecords.filter((record) => !query || String(record.url || "").toLowerCase().includes(query));
        if (!filtered.length) {
            list.innerHTML = '<div class="drawer-empty">暂无网络请求记录</div>';
            return;
        }
        list.innerHTML = filtered.map((record) => {
            const status = record.status == null ? "--" : record.status;
            const bad = record.error || Number(record.status) >= 400;
            return `<div class="network-row">
                <span>${escapeHtml(record.timeText || "")}</span>
                <span class="net-method">${escapeHtml(record.method || "")}</span>
                <span class="net-url" title="${escapeHtml(record.url || "")}">${escapeHtml(record.url || "")}</span>
                <span class="net-status ${bad ? "bad" : ""}">${escapeHtml(String(status))}</span>
                <span class="net-time">${Number(record.duration) || 0} ms</span>
            </div>`;
        }).join("");
    }

    async function clearNetwork() {
        try {
            await api("/api/network/clear", { method: "POST" });
            networkRecords = [];
            renderNetwork();
        } catch (error) {
            showToast("error", "清空网络记录失败", error.message);
        }
    }

    function openDrawer(tab) {
        $("#drawer").classList.add("is-open");
        $("#drawer").setAttribute("aria-hidden", "false");
        switchDrawerTab(tab);
    }

    function closeDrawer() {
        $("#drawer").classList.remove("is-open");
        $("#drawer").setAttribute("aria-hidden", "true");
        stopNetworkRefresh();
    }

    function switchDrawerTab(tab) {
        const isLogs = tab !== "network";
        $("#logsPanel").hidden = !isLogs;
        $("#networkPanel").hidden = isLogs;
        $("#drawerTitle").textContent = isLogs ? "运行日志" : "网络请求";
        $$(".drawer-tab").forEach((button) => button.classList.toggle("is-active", button.dataset.drawerTab === tab));
        if (isLogs) {
            stopNetworkRefresh();
            renderLogs();
        } else {
            loadNetwork();
            startNetworkRefresh();
        }
    }

    function startNetworkRefresh() {
        stopNetworkRefresh();
        networkTimer = window.setInterval(loadNetwork, 3000);
    }

    function stopNetworkRefresh() {
        if (networkTimer) {
            window.clearInterval(networkTimer);
            networkTimer = null;
        }
    }

    function consumeNotices(items) {
        items.forEach((notice) => {
            const id = Number(notice.id) || 0;
            if (id <= lastNoticeId) return;
            lastNoticeId = id;
            showToast(notice.type || "info", notice.title || "提示", notice.message || "");
        });
    }

    function showToast(type, title, message, timeout) {
        if (!title && !message) return;
        const root = $("#toastRoot");
        while (root.children.length >= 4) root.firstElementChild.remove();
        const toast = document.createElement("div");
        toast.className = `toast ${type || "info"}`;
        toast.innerHTML = `<span class="toast-dot"></span><div class="toast-copy"><strong>${escapeHtml(title || "提示")}</strong>${message ? `<p>${escapeHtml(truncate(message, 420))}</p>` : ""}</div>`;
        root.appendChild(toast);
        const delay = timeout || (type === "error" || type === "warning" ? 7200 : 4200);
        window.setTimeout(() => {
            toast.classList.add("is-leaving");
            window.setTimeout(() => toast.remove(), 220);
        }, delay);
    }

    function openModal(html) {
        modalDismiss = null;
        $("#modalRoot").innerHTML = html;
    }

    function closeModal() {
        const dismiss = modalDismiss;
        modalDismiss = null;
        $("#modalRoot").innerHTML = "";
        detailTaskId = null;
        courseState = null;
        if (dismiss) dismiss(false);
    }

    function modalRootHasContent() {
        return $("#modalRoot").children.length > 0;
    }

    function askConfirm(title, message, confirmLabel = "确定", danger = false) {
        return new Promise((resolve) => {
            openModal(`
                <div class="modal-backdrop">
                    <div class="modal">
                        <div class="modal-header">
                            <div><span class="section-kicker">CONFIRM</span><h2>${escapeHtml(title)}</h2><p>${escapeHtml(message)}</p></div>
                            <button class="icon-button" type="button" data-close-modal aria-label="关闭">✕</button>
                        </div>
                        <div class="modal-footer">
                            <button class="ghost-button" type="button" data-close-modal>取消</button>
                            <button class="primary-button ${danger ? "danger-button" : ""}" id="confirmAction" type="button">${escapeHtml(confirmLabel)}</button>
                        </div>
                    </div>
                </div>`);
            modalDismiss = (result) => resolve(Boolean(result));
            const confirm = $("#confirmAction");
            confirm.addEventListener("click", () => {
                modalDismiss = null;
                $("#modalRoot").innerHTML = "";
                resolve(true);
            });
        });
    }

    function toggleTheme() {
        const next = document.documentElement.dataset.theme === "light" ? "dark" : "light";
        document.documentElement.dataset.theme = next;
        localStorage.setItem(themeKey, next);
    }

    function findTask(taskId) {
        return tasks.find((task) => task.id === taskId) || null;
    }

    function levelValue(level) {
        return { DEBUG: 10, TRACE: 5, INFO: 20, WARN: 30, ERROR: 40, FATAL: 50 }[String(level || "INFO").toUpperCase()] || 20;
    }

    function clamp(value, min, max) {
        return Math.max(min, Math.min(max, value));
    }

    function truncate(value, length) {
        const text = String(value || "");
        return text.length > length ? `${text.slice(0, length)}…` : text;
    }

    function escapeHtml(value) {
        return String(value == null ? "" : value).replace(/[&<>"']/g, (character) => ({
            "&": "&amp;",
            "<": "&lt;",
            ">": "&gt;",
            '"': "&quot;",
            "'": "&#39;"
        }[character]));
    }

    async function copyText(text, button) {
        try {
            await navigator.clipboard.writeText(text);
            const original = button.innerHTML;
            button.textContent = "已复制";
            window.setTimeout(() => { button.innerHTML = original; }, 1400);
        } catch (error) {
            showToast("error", "复制失败", "请手动选择路径复制。");
        }
    }

    function postHostMessage(message) {
        if (window.chrome && window.chrome.webview) {
            window.chrome.webview.postMessage(message);
        } else {
            showToast("info", "路径", message.path || "");
        }
    }

    function showFatal(message) {
        if (stateTimer) window.clearInterval(stateTimer);
        stopNetworkRefresh();
        $("#fatalMessage").textContent = message;
        $("#fatal").hidden = false;
    }

    boot();
})();
