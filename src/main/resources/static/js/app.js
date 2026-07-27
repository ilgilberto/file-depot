(() => {
    'use strict';

    const state = {
        currentFolderId: null,
        entries: [],
        breadcrumbs: [],
        draggedId: null,
        renameTarget: null,
        users: []
    };

    const rootUser = document.body.dataset.root === 'true';
    const currentUsername = document.body.dataset.username;
    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
    const applicationBaseUrl = (document.querySelector('meta[name="application-base-url"]')?.content || '/')
        .replace(/\/+$/, '');

    function applicationUrl(path) {
        if (!path || /^https?:\/\//i.test(path)) return path;
        const normalizedPath = path.startsWith('/') ? path : `/${path}`;
        return `${applicationBaseUrl}${normalizedPath}`;
    }

    const entriesContainer = document.getElementById('entries');
    const emptyState = document.getElementById('empty-state');
    const loadingState = document.getElementById('loading');
    const breadcrumbsContainer = document.getElementById('breadcrumbs');
    const addDialog = document.getElementById('add-dialog');
    const nameDialog = document.getElementById('name-dialog');
    const nameForm = document.getElementById('name-form');
    const nameInput = document.getElementById('entry-name');
    const fileInput = document.getElementById('file-input');
    const toast = document.getElementById('toast');
    let toastTimer;
    let activeContextMenu = null;

    async function api(url, options = {}) {
        const method = (options.method || 'GET').toUpperCase();
        const headers = new Headers(options.headers || {});
        if (method !== 'GET' && method !== 'HEAD' && csrfToken && csrfHeader) {
            headers.set(csrfHeader, csrfToken);
        }
        if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
            headers.set('Content-Type', 'application/json');
        }

        const response = await fetch(applicationUrl(url), {...options, headers});
        if (!response.ok) {
            let message = `Operazione non riuscita (${response.status})`;
            try {
                const payload = await response.json();
                if (payload.message) message = payload.message;
            } catch (_) {
                // La risposta potrebbe non essere JSON.
            }
            throw new Error(message);
        }
        if (response.status === 204 || response.headers.get('content-length') === '0') {
            return null;
        }
        const contentType = response.headers.get('content-type') || '';
        return contentType.includes('application/json') ? response.json() : response.text();
    }

    function notify(message, error = false) {
        clearTimeout(toastTimer);
        toast.textContent = message;
        toast.classList.toggle('error', error);
        toast.classList.add('show');
        toastTimer = setTimeout(() => toast.classList.remove('show'), 3200);
    }

    function escapeHtml(value) {
        return String(value ?? '')
            .replaceAll('&', '&amp;')
            .replaceAll('<', '&lt;')
            .replaceAll('>', '&gt;')
            .replaceAll('"', '&quot;')
            .replaceAll("'", '&#039;');
    }

    function iconSvg(type) {
        const icons = {
            folder: '<path d="M3 6.5A2.5 2.5 0 0 1 5.5 4H10l2 2h6.5A2.5 2.5 0 0 1 21 8.5v8A2.5 2.5 0 0 1 18.5 19h-13A2.5 2.5 0 0 1 3 16.5z"/>',
            pdf: '<path d="M6 2h8l4 4v16H6z"/><path fill="currentColor" opacity=".35" d="M14 2v5h5"/><path fill="#fff" d="M8 12h2.2c1.5 0 2.4.8 2.4 2s-.9 2-2.4 2H9.5v2H8zm1.5 1.2v1.6h.6c.6 0 .9-.3.9-.8s-.3-.8-.9-.8zm4-1.2h2c2 0 3.2 1.1 3.2 3s-1.2 3-3.2 3h-2zm1.5 1.3v3.4h.4c1.1 0 1.7-.6 1.7-1.7s-.6-1.7-1.7-1.7z"/>',
            image: '<rect x="3" y="4" width="18" height="16" rx="2"/><circle cx="8" cy="9" r="2" fill="white" opacity=".75"/><path d="m5 18 5-5 3 3 2-2 4 4" fill="white" opacity=".72"/>',
            audio: '<path d="M9 18V5l10-2v13"/><circle cx="6.5" cy="18" r="3.5"/><circle cx="16.5" cy="16" r="3.5"/>',
            video: '<rect x="3" y="5" width="14" height="14" rx="2"/><path d="m17 10 4-2v8l-4-2z"/>',
            archive: '<path d="M5 3h14v18H5z"/><path fill="white" opacity=".75" d="M10 3h4v3h-4zm0 4h4v3h-4zm0 4h4v3h-4z"/>',
            sheet: '<path d="M6 2h8l4 4v16H6z"/><path fill="white" opacity=".65" d="M8 10h8v2H8zm0 4h8v2H8zm0 4h8v2H8z"/>',
            document: '<path d="M6 2h8l4 4v16H6z"/><path fill="white" opacity=".65" d="M8 10h8v1.5H8zm0 3.5h8V15H8zM8 17h6v1.5H8z"/>',
            code: '<path d="M8.5 7 3.5 12l5 5 1.5-1.5L6.5 12l3.5-3.5zm7 0L14 8.5l3.5 3.5-3.5 3.5 1.5 1.5 5-5z"/>',
            file: '<path d="M6 2h8l4 4v16H6z"/><path fill="white" opacity=".55" d="M14 2v5h5"/>'
        };
        return `<svg viewBox="0 0 24 24" aria-hidden="true">${icons[type] || icons.file}</svg>`;
    }

    const entryTimeFormatter = new Intl.DateTimeFormat('it-IT', {
        hour: '2-digit',
        minute: '2-digit'
    });
    const entryDateFormatter = new Intl.DateTimeFormat('it-IT', {
        day: '2-digit',
        month: '2-digit',
        year: 'numeric'
    });
    const entryWeekdayFormatter = new Intl.DateTimeFormat('it-IT', {
        weekday: 'long'
    });

    function startOfLocalDay(date) {
        return new Date(date.getFullYear(), date.getMonth(), date.getDate());
    }

    function sameLocalDay(first, second) {
        return first.getFullYear() === second.getFullYear()
            && first.getMonth() === second.getMonth()
            && first.getDate() === second.getDate();
    }

    function capitalize(value) {
        if (!value) return value;
        return value.charAt(0).toLocaleUpperCase('it-IT') + value.slice(1);
    }

    function formatEntryUploadDateTime(instant, now = new Date()) {
        if (!instant) return '';

        const uploadedAt = new Date(instant);
        if (Number.isNaN(uploadedAt.getTime())) return '';

        const time = entryTimeFormatter.format(uploadedAt);
        if (sameLocalDay(uploadedAt, now)) {
            return time;
        }

        const today = startOfLocalDay(now);
        const yesterday = new Date(today);
        yesterday.setDate(today.getDate() - 1);
        if (sameLocalDay(uploadedAt, yesterday)) {
            return `Ieri · ${time}`;
        }

        const startOfWeek = new Date(today);
        const daysSinceMonday = (today.getDay() + 6) % 7;
        startOfWeek.setDate(today.getDate() - daysSinceMonday);

        const startOfNextWeek = new Date(startOfWeek);
        startOfNextWeek.setDate(startOfWeek.getDate() + 7);
        const uploadedDay = startOfLocalDay(uploadedAt);
        if (uploadedDay >= startOfWeek && uploadedDay < startOfNextWeek) {
            return `${capitalize(entryWeekdayFormatter.format(uploadedAt))} · ${time}`;
        }

        return `${entryDateFormatter.format(uploadedAt)} · ${time}`;
    }

    function formatDateTime(instant) {
        if (!instant) return '—';
        return new Intl.DateTimeFormat('it-IT', {
            day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit'
        }).format(new Date(instant));
    }

    async function loadEntries() {
        loadingState.hidden = false;
        emptyState.hidden = true;
        entriesContainer.innerHTML = '';
        try {
            const query = state.currentFolderId ? `?parentId=${encodeURIComponent(state.currentFolderId)}` : '';
            state.entries = await api(`/api/entries${query}`);
            renderEntries();
            await loadBreadcrumbs();
        } catch (error) {
            notify(error.message, true);
        } finally {
            loadingState.hidden = true;
        }
    }

    async function loadBreadcrumbs() {
        const breadcrumbs = state.currentFolderId
            ? await api(`/api/entries/breadcrumbs?folderId=${encodeURIComponent(state.currentFolderId)}`)
            : [];
        state.breadcrumbs = breadcrumbs;
        breadcrumbsContainer.title = state.currentFolderId
            ? 'Trascina qui un elemento per spostarlo nella cartella padre'
            : '';

        breadcrumbsContainer.innerHTML = `
            <button class="breadcrumb home-breadcrumb" type="button" data-folder-id="" title="Home" aria-label="Cartella principale">
                <svg viewBox="0 0 24 24"><path d="m3 10 9-7 9 7v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z"/></svg>
            </button>`;

        for (const breadcrumb of breadcrumbs) {
            const button = document.createElement('button');
            button.className = 'breadcrumb';
            button.type = 'button';
            button.dataset.folderId = breadcrumb.id;
            button.textContent = breadcrumb.name;
            breadcrumbsContainer.append(button);
        }
    }

    function renderEntries() {
        closeContextMenus();
        entriesContainer.innerHTML = '';
        emptyState.hidden = state.entries.length !== 0;
        for (const entry of state.entries) {
            entriesContainer.append(createEntryRow(entry));
        }
    }

    function createEntryRow(entry) {
        const row = document.createElement('article');
        row.className = `entry-row ${entry.styleClass}`;
        row.dataset.id = entry.id;
        row.dataset.owner = entry.owner;
        row.dataset.kind = entry.kind;
        row.draggable = true;
        const isDirectory = entry.kind === 'DIRECTORY';
        const secondary = isDirectory ? 'Cartella' : `${formatEntryUploadDateTime(entry.uploadedAt)} · ${entry.sizeLabel}`;
        const rootOwner = rootUser ? `<span class="owner-pill desktop-owner">${escapeHtml(entry.owner)}</span>` : '';
        const directoryAction = isDirectory
            ? '<button type="button" data-action="open">Entra nella cartella</button>'
            : '<button type="button" data-action="download">Scarica</button>';

        row.innerHTML = `
            <div class="drag-grip" title="Trascina per riordinare o spostare" aria-hidden="true">⠿</div>
            <div class="entry-icon">${iconSvg(entry.icon)}</div>
            <div class="entry-main">
                <span class="entry-name" title="${escapeHtml(entry.name)}">${escapeHtml(entry.name)}</span>
                <span class="entry-subline">${escapeHtml(secondary)}${rootUser ? ` · ${escapeHtml(entry.owner)}` : ''}</span>
            </div>
            ${rootOwner}
            <span class="entry-meta desktop-secondary">${isDirectory ? 'Cartella' : formatEntryUploadDateTime(entry.uploadedAt)}</span>
            <span class="entry-meta">${isDirectory ? '' : escapeHtml(entry.sizeLabel)}</span>
            <div class="entry-actions">
                <button class="more-button" type="button" aria-label="Azioni per ${escapeHtml(entry.name)}">•••</button>
                <div class="context-menu" hidden>
                    ${directoryAction}
                    <button type="button" data-action="rename">Rinomina</button>
                    <button class="danger" type="button" data-action="delete">Elimina</button>
                </div>
            </div>`;

        const entryActions = row.querySelector('.entry-actions');
        const contextMenu = row.querySelector('.context-menu');
        contextMenu.entryActionsOwner = entryActions;
        row.querySelector('.more-button').addEventListener('click', event => toggleContextMenu(event, row));
        contextMenu.addEventListener('click', event => handleEntryAction(event, entry));
        if (isDirectory) {
            row.querySelector('.entry-main').addEventListener('dblclick', () => openFolder(entry.id));
            row.querySelector('.entry-icon').addEventListener('dblclick', () => openFolder(entry.id));
        }
        attachDragEvents(row);
        return row;
    }

    function toggleContextMenu(event, row) {
        event.stopPropagation();
        const anchor = event.currentTarget;
        const menu = row.querySelector('.context-menu');
        const wasOpen = activeContextMenu === menu && !menu.hidden;

        closeContextMenus();
        if (wasOpen) return;

        menu.hidden = false;
        menu.classList.add('context-menu-floating');
        document.body.append(menu);
        activeContextMenu = menu;
        positionContextMenu(menu, anchor);
    }

    function positionContextMenu(menu, anchor) {
        if (!menu || !anchor?.isConnected) return;

        const viewportMargin = 10;
        const menuGap = 7;
        const anchorRect = anchor.getBoundingClientRect();
        const menuRect = menu.getBoundingClientRect();

        const maximumLeft = Math.max(
            viewportMargin,
            window.innerWidth - menuRect.width - viewportMargin
        );
        const left = Math.min(
            maximumLeft,
            Math.max(viewportMargin, anchorRect.right - menuRect.width)
        );

        const spaceBelow = window.innerHeight - anchorRect.bottom;
        const top = spaceBelow >= menuRect.height + menuGap + viewportMargin
            ? anchorRect.bottom + menuGap
            : Math.max(viewportMargin, anchorRect.top - menuRect.height - menuGap);

        menu.style.left = `${left}px`;
        menu.style.top = `${top}px`;
    }

    function closeContextMenus() {
        document.querySelectorAll('.context-menu').forEach(menu => {
            menu.hidden = true;
            menu.classList.remove('context-menu-floating');
            menu.style.removeProperty('left');
            menu.style.removeProperty('top');

            const owner = menu.entryActionsOwner;
            if (owner?.isConnected && menu.parentElement !== owner) {
                owner.append(menu);
            } else if (!owner?.isConnected && menu.parentElement === document.body) {
                menu.remove();
            }
        });
        activeContextMenu = null;
    }

    async function handleEntryAction(event, entry) {
        const action = event.target.closest('button')?.dataset.action;
        if (!action) return;
        closeContextMenus();

        switch (action) {
            case 'open':
                openFolder(entry.id);
                break;
            case 'download':
                window.location.assign(applicationUrl(`/api/entries/${entry.id}/download`));
                break;
            case 'rename':
                openRenameDialog(entry);
                break;
            case 'delete':
                await deleteEntry(entry);
                break;
            default:
                break;
        }
    }

    function openFolder(folderId) {
        state.currentFolderId = folderId || null;
        loadEntries();
    }

    async function deleteEntry(entry) {
        const kind = entry.kind === 'DIRECTORY' ? 'la cartella e tutto il suo contenuto' : 'il file';
        if (!window.confirm(`Eliminare ${kind} “${entry.name}”?`)) return;
        try {
            await api(`/api/entries/${entry.id}`, {method: 'DELETE'});
            notify('Elemento eliminato');
            await loadEntries();
        } catch (error) {
            notify(error.message, true);
        }
    }

    function clearDragTargets() {
        document.querySelectorAll('.entry-row').forEach(item => {
            item.classList.remove('drag-over', 'folder-drop-target');
            delete item.dataset.dropMode;
        });
        breadcrumbsContainer.classList.remove('parent-drop-target');
    }

    function draggedRow() {
        return state.draggedId
            ? entriesContainer.querySelector(`[data-id="${CSS.escape(state.draggedId)}"]`)
            : null;
    }

    function parentFolderId() {
        if (!state.currentFolderId || state.breadcrumbs.length <= 1) {
            return null;
        }
        return state.breadcrumbs[state.breadcrumbs.length - 2].id;
    }

    function isFolderDropZone(row, event) {
        if (row.dataset.kind !== 'DIRECTORY') return false;
        const box = row.getBoundingClientRect();
        const relativeY = (event.clientY - box.top) / box.height;
        return relativeY >= 0.25 && relativeY <= 0.75;
    }

    async function moveEntry(entryId, destinationParentId) {
        try {
            await api(`/api/entries/${entryId}/parent`, {
                method: 'PATCH',
                body: JSON.stringify({destinationParentId})
            });
            notify('Elemento spostato');
            await loadEntries();
        } catch (error) {
            notify(error.message, true);
            await loadEntries();
        }
    }

    function attachDragEvents(row) {
        row.addEventListener('dragstart', event => {
            state.draggedId = row.dataset.id;
            row.classList.add('dragging');
            event.dataTransfer.effectAllowed = 'move';
            event.dataTransfer.setData('text/plain', row.dataset.id);
        });
        row.addEventListener('dragend', () => {
            row.classList.remove('dragging');
            clearDragTargets();
            state.draggedId = null;
        });
        row.addEventListener('dragover', event => {
            if (row.dataset.id === state.draggedId) return;
            const dragged = draggedRow();
            if (!dragged) return;
            if (rootUser && dragged.dataset.owner !== row.dataset.owner) {
                clearDragTargets();
                event.dataTransfer.dropEffect = 'none';
                return;
            }

            event.preventDefault();
            event.stopPropagation();
            clearDragTargets();
            event.dataTransfer.dropEffect = 'move';

            if (isFolderDropZone(row, event)) {
                row.dataset.dropMode = 'move';
                row.classList.add('folder-drop-target');
                return;
            }

            row.dataset.dropMode = 'reorder';
            row.classList.add('drag-over');
            const box = row.getBoundingClientRect();
            const after = event.clientY > box.top + box.height / 2;
            entriesContainer.insertBefore(dragged, after ? row.nextSibling : row);
        });
        row.addEventListener('dragleave', event => {
            if (!row.contains(event.relatedTarget)) {
                row.classList.remove('drag-over', 'folder-drop-target');
            }
        });
        row.addEventListener('drop', async event => {
            event.preventDefault();
            event.stopPropagation();
            const moveIntoFolder = row.dataset.dropMode === 'move';
            clearDragTargets();

            if (moveIntoFolder) {
                await moveEntry(state.draggedId, row.dataset.id);
                return;
            }

            const ids = [...entriesContainer.querySelectorAll('.entry-row')].map(item => item.dataset.id);
            try {
                await api('/api/entries/order', {
                    method: 'PATCH',
                    body: JSON.stringify({parentId: state.currentFolderId, entryIds: ids})
                });
                notify('Ordinamento salvato');
                await loadEntries();
            } catch (error) {
                notify(error.message, true);
                await loadEntries();
            }
        });
    }

    function openCreateFolderDialog() {
        state.renameTarget = null;
        document.getElementById('name-eyebrow').textContent = 'Nuova cartella';
        document.getElementById('name-title').textContent = 'Nome della cartella';
        nameInput.value = '';
        addDialog.close();
        nameDialog.showModal();
        requestAnimationFrame(() => nameInput.focus());
    }

    function openRenameDialog(entry) {
        state.renameTarget = entry;
        document.getElementById('name-eyebrow').textContent = 'Rinomina elemento';
        document.getElementById('name-title').textContent = entry.kind === 'DIRECTORY' ? 'Nuovo nome della cartella' : 'Nuovo nome del file';
        nameInput.value = entry.name;
        nameDialog.showModal();
        requestAnimationFrame(() => {
            nameInput.focus();
            nameInput.select();
        });
    }

    nameForm.addEventListener('submit', async event => {
        event.preventDefault();
        const name = nameInput.value.trim();
        if (!name) return;
        try {
            if (state.renameTarget) {
                await api(`/api/entries/${state.renameTarget.id}/name`, {
                    method: 'PATCH', body: JSON.stringify({name})
                });
                notify('Nome aggiornato');
            } else {
                await api('/api/entries/folders', {
                    method: 'POST', body: JSON.stringify({name, parentId: state.currentFolderId})
                });
                notify('Cartella creata');
            }
            nameDialog.close();
            await loadEntries();
        } catch (error) {
            notify(error.message, true);
        }
    });

    fileInput.addEventListener('change', async () => {
        const files = Array.from(fileInput.files || []);
        if (files.length === 0) return;

        const formData = new FormData();
        files.forEach(file => formData.append('files', file));
        const query = state.currentFolderId ? `?parentId=${encodeURIComponent(state.currentFolderId)}` : '';

        try {
            notify(files.length === 1
                ? `Caricamento di ${files[0].name}…`
                : `Caricamento di ${files.length} file…`);

            const result = await api(`/api/entries/files/batch${query}`, {
                method: 'POST',
                body: formData
            });
            await loadEntries();

            const uploadedCount = result.uploaded?.length || 0;
            const failures = result.failures || [];
            if (failures.length === 0) {
                notify(uploadedCount === 1 ? 'File caricato' : `${uploadedCount} file caricati`);
                return;
            }

            const firstFailure = failures[0];
            const failureDetail = failures.length === 1
                ? `${firstFailure.fileName}: ${firstFailure.message}`
                : `${firstFailure.fileName}: ${firstFailure.message} (+${failures.length - 1} altri)`;
            notify(`${uploadedCount} caricati, ${failures.length} non caricati. ${failureDetail}`, true);
        } catch (error) {
            notify(error.message, true);
        } finally {
            fileInput.value = '';
        }
    });

    document.getElementById('add-entry').addEventListener('click', () => addDialog.showModal());
    document.getElementById('choose-folder').addEventListener('click', openCreateFolderDialog);
    document.getElementById('choose-file').addEventListener('click', () => {
        addDialog.close();
        fileInput.click();
    });
    breadcrumbsContainer.addEventListener('click', event => {
        const button = event.target.closest('[data-folder-id]');
        if (button) openFolder(button.dataset.folderId || null);
    });
    breadcrumbsContainer.addEventListener('dragover', event => {
        if (!state.draggedId || !state.currentFolderId) return;
        event.preventDefault();
        event.stopPropagation();
        clearDragTargets();
        breadcrumbsContainer.classList.add('parent-drop-target');
        event.dataTransfer.dropEffect = 'move';
    });
    breadcrumbsContainer.addEventListener('dragleave', event => {
        if (!breadcrumbsContainer.contains(event.relatedTarget)) {
            breadcrumbsContainer.classList.remove('parent-drop-target');
        }
    });
    breadcrumbsContainer.addEventListener('drop', async event => {
        if (!state.draggedId || !state.currentFolderId) return;
        event.preventDefault();
        event.stopPropagation();
        const entryId = state.draggedId;
        const destinationParentId = parentFolderId();
        clearDragTargets();
        await moveEntry(entryId, destinationParentId);
    });
    document.addEventListener('click', event => {
        if (!event.target.closest('.entry-actions') && !event.target.closest('.context-menu')) {
            closeContextMenus();
        }
    });
    window.addEventListener('resize', closeContextMenus);
    window.addEventListener('scroll', closeContextMenus, true);
    document.querySelectorAll('[data-close-dialog]').forEach(button => {
        button.addEventListener('click', () => document.getElementById(button.dataset.closeDialog).close());
    });

    function initializeTabs() {
        document.querySelectorAll('.tab-button').forEach(button => {
            button.addEventListener('click', async () => {
                document.querySelectorAll('.tab-button').forEach(item => item.classList.toggle('active', item === button));
                document.querySelectorAll('.tab-panel').forEach(panel => panel.classList.toggle('active', panel.id === button.dataset.tab));
                if (button.dataset.tab === 'users-panel') await loadUsers();
            });
        });
    }

    async function loadUsers() {
        if (!rootUser) return;
        try {
            state.users = await api('/api/admin/users');
            renderUsers();
        } catch (error) {
            notify(error.message, true);
        }
    }

    function renderUsers() {
        const body = document.getElementById('users-body');
        const empty = document.getElementById('users-empty');
        body.innerHTML = '';
        empty.hidden = state.users.length !== 0;
        for (const user of state.users) {
            const row = document.createElement('tr');
            row.innerHTML = `
                <td><strong>${escapeHtml(user.username)}</strong></td>
                <td>${escapeHtml(formatDateTime(user.timestamp))}</td>
                <td>
                    <div class="table-actions">
                        <button class="table-button" type="button" data-user-action="edit">Modifica</button>
                        <button class="table-button" type="button" data-user-action="password">Password</button>
                        <button class="table-button danger" type="button" data-user-action="delete">Elimina</button>
                    </div>
                </td>`;
            row.querySelector('[data-user-action="edit"]').addEventListener('click', () => openUserDialog(user));
            row.querySelector('[data-user-action="password"]').addEventListener('click', () => openPasswordDialog(user));
            row.querySelector('[data-user-action="delete"]').addEventListener('click', () => deleteUser(user));
            body.append(row);
        }
    }

    function openUserDialog(user = null) {
        const dialog = document.getElementById('user-dialog');
        document.getElementById('user-dialog-title').textContent = user ? 'Modifica utente' : 'Nuovo utente';
        document.getElementById('user-id').value = user?.id || '';
        document.getElementById('user-username').value = user?.username || '';
        const passwordFields = document.getElementById('user-password-fields');
        const passwordInput = document.getElementById('user-password');
        passwordInput.value = '';
        passwordInput.required = !user;
        passwordFields.hidden = Boolean(user);
        dialog.showModal();
        requestAnimationFrame(() => document.getElementById('user-username').focus());
    }

    function openPasswordDialog(user) {
        const dialog = document.getElementById('password-dialog');
        document.getElementById('password-user-id').value = user.id;
        document.getElementById('password-username').textContent = user.username;
        document.getElementById('new-user-password').value = '';
        document.getElementById('confirm-user-password').value = '';
        dialog.showModal();
        requestAnimationFrame(() => document.getElementById('new-user-password').focus());
    }

    async function deleteUser(user) {
        if (!window.confirm(`Eliminare l'utente “${user.username}” e tutti i suoi file?`)) return;
        try {
            await api(`/api/admin/users/${user.id}`, {method: 'DELETE'});
            notify('Utente eliminato');
            await loadUsers();
            await loadEntries();
        } catch (error) {
            notify(error.message, true);
        }
    }

    if (rootUser) {
        document.getElementById('new-user').addEventListener('click', () => openUserDialog());
        document.getElementById('user-form').addEventListener('submit', async event => {
            event.preventDefault();
            const id = document.getElementById('user-id').value;
            const username = document.getElementById('user-username').value.trim();
            const password = id ? '' : document.getElementById('user-password').value;
            try {
                await api(id ? `/api/admin/users/${id}` : '/api/admin/users', {
                    method: id ? 'PUT' : 'POST',
                    body: JSON.stringify({username, password})
                });
                document.getElementById('user-dialog').close();
                notify(id ? 'Utente aggiornato' : 'Utente creato');
                await loadUsers();
                await loadEntries();
            } catch (error) {
                notify(error.message, true);
            }
        });

        document.getElementById('password-form').addEventListener('submit', async event => {
            event.preventDefault();
            const id = document.getElementById('password-user-id').value;
            const password = document.getElementById('new-user-password').value;
            const confirmation = document.getElementById('confirm-user-password').value;

            if (password !== confirmation) {
                notify('Le password inserite non coincidono', true);
                document.getElementById('confirm-user-password').focus();
                return;
            }

            try {
                await api(`/api/admin/users/${id}/password`, {
                    method: 'PUT',
                    body: JSON.stringify({password})
                });
                document.getElementById('password-dialog').close();
                notify('Password aggiornata');
                await loadUsers();
            } catch (error) {
                notify(error.message, true);
            }
        });
    }

    initializeTabs();
    loadEntries();
})();
