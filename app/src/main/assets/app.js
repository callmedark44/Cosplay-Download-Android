let currentGalleries = [];
let selectedUrls = new Set();
let selectedGalleryData = new Map();
let downloadCounter = 0;
let trackedDownloads = new Set();
let currentKeyword = '';
let currentPage = 1;
let totalPages = 1;
let isLoading = false;
let downloadedUrls = new Set();
let skippedUrls = new Set();

function escapeHtml(text) {
    if (!text) return '';
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
}

function showToast(msg, type) {
    const t = document.getElementById('toast');
    t.textContent = msg;
    t.className = 'toast show ' + (type || '');
    setTimeout(() => t.classList.remove('show'), 3000);
}

function showError(msg) {
    const el = document.getElementById('searchError');
    el.textContent = '\u26A0 ' + msg;
    el.style.display = 'block';
    setTimeout(() => el.style.display = 'none', 5000);
}

function updateActiveCount() {
    const n = document.querySelectorAll('.download-item.active-download').length;
    document.getElementById('activeDownloadCount').textContent = n;
}

function updateSelectedCount() {
    document.getElementById('selectedCount').textContent = selectedUrls.size;
    const stats = document.getElementById('searchStats');
    if (stats && currentGalleries.length) {
        stats.innerHTML = 'Found ' + currentGalleries.length + ' galleries \u00B7 Page ' + currentPage + ' of ' + totalPages + ' \u00B7 Selected: ' + selectedUrls.size;
    }
}

const api = {
    get: (path) => fetch(path).then(r => r.json()),
    post: (path, body) => fetch(path, {method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify(body)}).then(r => r.json()),
};

async function loadSettings() {
    try {
        const s = await api.get('/api/settings');
        document.getElementById('noTlsToggle').checked = s.no_tls;
        document.getElementById('proxyToggle').checked = !!s.proxy;
    } catch (e) { console.error('settings:', e); }
}

document.getElementById('noTlsToggle').addEventListener('change', async function () {
    await api.post('/api/settings', { no_tls: this.checked });
});
document.getElementById('proxyToggle').addEventListener('change', async function () {
    const proxy = this.checked ? 'http://127.0.0.1:10808' : null;
    await api.post('/api/settings', { proxy });
});
document.getElementById('downloadMode').addEventListener('change', function () {
    const badge = document.getElementById('downloadModeBadge');
    badge.textContent = this.value === 'parallel' ? '\u26A1 Parallel' : '\uD83D\uDC22 Sequential';
    badge.className = 'badge ' + (this.value === 'parallel' ? 'badge-parallel' : 'badge-sequential');
});

async function updateMaxParallel() {
    const val = parseInt(document.getElementById('maxParallel').value);
    if (val >= 1) await api.post('/api/max_parallel', { value: val });
}

async function loadDownloaded() {
    try {
        const d = await api.get('/api/downloaded');
        downloadedUrls = new Set(d.urls);
    } catch (e) { console.error('downloaded:', e); }
}

document.getElementById('searchInput').addEventListener('keydown', function(e) {
    if (e.key === 'Enter') searchGalleriesWithPage();
});

function searchGalleriesWithPage() {
    const page = parseInt(document.getElementById('pageInput').value);
    if (!page || page < 1) { showError('Enter a valid page number'); return; }
    searchGalleries(page);
}

async function searchGalleries(page) {
    if (isLoading) return;
    isLoading = true;
    const kw = document.getElementById('searchInput').value.trim();
    if (!kw) { alert('Enter search term'); isLoading = false; return; }
    currentKeyword = kw;
    currentPage = page;
    document.getElementById('pageInput').value = page;
    document.getElementById('searchError').style.display = 'none';
    document.getElementById('galleriesContainer').innerHTML = '<div class="loading"><div class="spinner"></div><div>Searching...</div></div>';
    document.getElementById('paginationContainer').style.display = 'none';
    updateSelectedCount();
    try {
        const data = await api.post('/api/search', { keyword: kw, page });
        currentGalleries = data.galleries || [];
        totalPages = data.total_pages || 1;
        if (page > totalPages && totalPages > 1) {
            showError('Page ' + page + ' exceeds total. Showing page ' + totalPages);
            currentPage = totalPages;
            document.getElementById('pageInput').value = totalPages;
            isLoading = false;
            searchGalleries(totalPages);
            return;
        }
        if (!currentGalleries.length && totalPages === 1) showError('No results found.');
        displayGalleries(currentGalleries);
        displayPagination();
        document.getElementById('searchStats').innerHTML = 'Found ' + currentGalleries.length + ' galleries \u00B7 Page ' + currentPage + ' of ' + totalPages + ' \u00B7 Selected: ' + selectedUrls.size;
    } catch (e) {
        document.getElementById('galleriesContainer').innerHTML = '<div class="loading"><div class="spinner"></div><div>Connection error</div></div>';
        showError('Connection error');
    }
    isLoading = false;
}

async function loadPopular() {
    if (isLoading) return;
    isLoading = true;
    document.getElementById('galleriesContainer').innerHTML = '<div class="loading"><div class="spinner"></div><div>Loading popular...</div></div>';
    document.getElementById('paginationContainer').style.display = 'none';
    selectedUrls.clear();
    selectedGalleryData.clear();
    currentKeyword = '';
    currentPage = 1;
    totalPages = 1;
    document.getElementById('pageInput').value = 1;
    document.getElementById('searchError').style.display = 'none';
    updateSelectedCount();
    try {
        const data = await api.get('/api/popular');
        currentGalleries = data.galleries || [];
        displayGalleries(currentGalleries);
        document.getElementById('searchStats').innerHTML = currentGalleries.length + ' popular galleries \u00B7 Selected: 0';
        document.getElementById('searchInput').value = '';
    } catch (e) {
        document.getElementById('galleriesContainer').innerHTML = '<div class="loading"><div class="spinner"></div><div>Error</div></div>';
    }
    isLoading = false;
}

function displayGalleries(list) {
    if (!list.length) {
        document.getElementById('galleriesContainer').innerHTML = '<div class="loading">No galleries found</div>';
        return;
    }
    let html = '<div class="gallery-grid">';
    for (const g of list) {
        const isDl = downloadedUrls.has(g.url);
        const isSk = skippedUrls.has(g.url);
        const isSel = selectedUrls.has(g.url);
        let cls = 'gallery-card';
        if (isDl) cls += ' downloaded';
        if (isSk) cls += ' skipped';
        const url = escapeHtml(g.url);
        const title = escapeHtml(g.title || 'Untitled');
        html += '<div class="' + cls + '" data-url="' + url + '">';
        if (!isDl && !isSk) {
            html += '<div class="checkbox-wrapper"><input type="checkbox" class="gallery-checkbox" data-url="' + url + '" ' + (isSel ? 'checked' : '') + ' onchange="toggleSelect(\'' + url + '\', this.checked, \'' + title + '\')"></div>';
        }
        html += '<div class="gallery-thumb-wrapper" onclick="toggleSelectAndCheckbox(\'' + url + '\', \'' + title + '\')">';
        if (g.thumbnail && g.thumbnail.startsWith('http')) {
            html += '<img src="' + g.thumbnail + '" class="gallery-thumb" loading="lazy" onerror="this.style.display=\'none\';this.parentElement.innerHTML+=\'<div class=\\\\\'thumb-fallback\\\\\'>\uD83D\uDCF7</div>\'">';
        } else {
            html += '<div class="thumb-fallback">\uD83D\uDCF7</div>';
        }
        html += '</div><div class="gallery-info">';
        html += '<div class="gallery-title"><a href="' + g.url + '" target="_blank">' + title + '</a></div>';
        html += '<div class="button-group">';
        if (!isDl && !isSk) {
            html += '<button class="btn-sm-action btn-download" onclick="event.stopPropagation();downloadSingle(\'' + url + '\',\'' + title + '\')">Download</button>';
        }
        html += '<a href="' + g.url + '" class="btn-sm-action" target="_blank" onclick="event.stopPropagation()">Open</a>';
        html += '</div></div></div>';
    }
    html += '</div>';
    document.getElementById('galleriesContainer').innerHTML = html;
    updateSelectedCount();
}

function displayPagination() {
    const c = document.getElementById('paginationContainer');
    if (totalPages <= 1) { c.style.display = 'none'; return; }
    c.style.display = 'flex';
    let html = '';
    html += '<button onclick="searchGalleries(1)" ' + (currentPage === 1 ? 'disabled' : '') + '>\u00AB\u00AB First</button>';
    html += '<button onclick="searchGalleries(' + (currentPage - 1) + ')" ' + (currentPage === 1 ? 'disabled' : '') + '>\u00AB Prev</button>';
    let s = Math.max(1, currentPage - 3);
    let e = Math.min(totalPages, currentPage + 3);
    if (s > 1) html += '<span style="color:#666;padding:6px;">\u2026</span>';
    for (let i = s; i <= e; i++) {
        if (i === currentPage) html += '<button class="current-page" disabled>' + i + '</button>';
        else html += '<button onclick="searchGalleries(' + i + ')">' + i + '</button>';
    }
    if (e < totalPages) html += '<span style="color:#666;padding:6px;">\u2026</span>';
    html += '<button onclick="searchGalleries(' + (currentPage + 1) + ')" ' + (currentPage === totalPages ? 'disabled' : '') + '>Next \u00BB</button>';
    if (currentPage !== totalPages) html += '<button onclick="searchGalleries(' + totalPages + ')">Last \u00BB\u00BB</button>';
    html += '<span style="margin-left:12px;color:#888;font-size:12px;">Jump:</span>';
    html += '<input type="number" id="jumpPageInput" class="jump-input" min="1" max="' + totalPages + '">';
    setTimeout(() => {
        const ji = document.getElementById('jumpPageInput');
        if (ji) ji.addEventListener('keydown', function(e) { if (e.key === 'Enter') jumpToPage(); });
    }, 0);
    html += '<button class="jump-btn" onclick="jumpToPage()">Go</button>';
    c.innerHTML = html;
}

function jumpToPage() {
    const p = parseInt(document.getElementById('jumpPageInput').value);
    if (!p || p < 1) { showError('Enter valid page'); return; }
    if (p > totalPages) { searchGalleries(totalPages); return; }
    searchGalleries(p);
}

function toggleSelect(url, checked, title) {
    if (checked) {
        selectedUrls.add(url);
        if (title) selectedGalleryData.set(url, { url, title });
    } else {
        selectedUrls.delete(url);
        selectedGalleryData.delete(url);
    }
    updateSelectedCount();
}

function toggleSelectAndCheckbox(url, title) {
    if (downloadedUrls.has(url) || skippedUrls.has(url)) return;
    const cb = document.querySelector('.gallery-checkbox[data-url="' + url + '"]');
    if (cb) { cb.checked = !cb.checked; toggleSelect(url, cb.checked, title); }
}

function selectAllCurrentPage() {
    for (const url of selectedUrls) {
        if (downloadedUrls.has(url) || skippedUrls.has(url)) {
            selectedUrls.delete(url);
            selectedGalleryData.delete(url);
        }
    }
    for (const g of currentGalleries) {
        if (!downloadedUrls.has(g.url) && !skippedUrls.has(g.url)) {
            selectedUrls.add(g.url);
            selectedGalleryData.set(g.url, { url: g.url, title: g.title });
        }
    }
    document.querySelectorAll('.gallery-checkbox').forEach(cb => {
        const u = cb.getAttribute('data-url');
        if (!downloadedUrls.has(u) && !skippedUrls.has(u)) cb.checked = true;
    });
    updateSelectedCount();
}

function deselectAll() {
    selectedUrls.clear();
    selectedGalleryData.clear();
    document.querySelectorAll('.gallery-checkbox').forEach(cb => cb.checked = false);
    updateSelectedCount();
}

async function downloadSingle(url, title) {
    const workers = parseInt(document.getElementById('workers').value);
    const makeZip = document.getElementById('makeZip').checked;
    const kw = currentKeyword || undefined;
    await dlItem({ url, title }, workers, makeZip, kw);
    selectedUrls.delete(url);
    selectedGalleryData.delete(url);
    await loadDownloaded();
    displayGalleries(currentGalleries);
    updateSelectedCount();
}

async function downloadSelected() {
    if (!selectedUrls.size) { showToast('Select galleries first', 'error'); return; }
    const workers = parseInt(document.getElementById('workers').value);
    const makeZip = document.getElementById('makeZip').checked;
    const mode = document.getElementById('downloadMode').value;
    const kw = currentKeyword || undefined;
    const list = Array.from(selectedGalleryData.values()).filter(g => !downloadedUrls.has(g.url) && !skippedUrls.has(g.url));
    if (!list.length) { showToast('All selected are already downloaded', 'error'); return; }
    if (mode === 'sequential') {
        for (const g of list) {
            await dlItem(g, workers, makeZip, kw);
            selectedUrls.delete(g.url);
            selectedGalleryData.delete(g.url);
        }
    } else {
        await Promise.all(list.map(g => dlItem(g, workers, makeZip, kw)));
        list.forEach(g => { selectedUrls.delete(g.url); selectedGalleryData.delete(g.url); });
    }
    await loadDownloaded();
    displayGalleries(currentGalleries);
    updateSelectedCount();
}

async function dlItem(gallery, workers, makeZip, keyword) {
    const id = Date.now() + '-' + (++downloadCounter);
    const q = document.getElementById('downloadQueue');
    const empty = q.querySelector('.empty-queue');
    if (empty) empty.remove();
    const div = document.createElement('div');
    div.id = 'download-' + id;
    div.className = 'download-item active-download';
    div.innerHTML = '<div class="download-header"><div class="download-title">\uD83D\uDCE5 ' + escapeHtml((gallery.title || '').substring(0,50)) + '</div><button class="cancel-btn" onclick="cancelDl(\'' + id + '\')">Cancel</button></div><div class="progress-bar"><div class="progress-fill" style="width:0%"></div></div><div class="download-status"><span>Queued...</span><span></span></div>';
    q.appendChild(div);
    updateActiveCount();
    try {
        await api.post('/api/download', {
            url: gallery.url,
            title: gallery.title,
            workers,
            make_zip: makeZip,
            gallery_id: id,
            keyword: keyword || null,
        });
        trackedDownloads.add(id);
    } catch (e) {
        div.querySelector('.download-status').innerHTML = '<span>Error: ' + e.message + '</span><span></span>';
        div.classList.remove('active-download');
        updateActiveCount();
        if (div.parentNode) div.remove();
    }
}

async function cancelDl(id) {
    try {
        await api.post('/api/cancel', { gallery_id: id });
        trackedDownloads.delete(id);
        const el = document.getElementById('download-' + id);
        if (el && el.parentNode) el.remove();
        updateActiveCount();
    } catch (e) { console.error('cancel:', e); }
}

async function pollProgress() {
    if (!trackedDownloads.size) return;
    try {
        const data = await api.get('/api/progress');
        for (const id of trackedDownloads) {
            const el = document.getElementById('download-' + id);
            if (!el) { trackedDownloads.delete(id); continue; }
            const fill = el.querySelector('.progress-fill');
            const status = el.querySelector('.download-status');
            if (data.complete && data.complete[id]) {
                el.classList.remove('active-download');
                fill.style.width = '100%';
                status.innerHTML = '<span>\u2705 Complete</span><span></span>';
                setTimeout(() => { if (el.parentNode) el.remove(); updateActiveCount(); }, 2000);
                trackedDownloads.delete(id);
                loadDownloaded().then(() => { if (currentGalleries.length) displayGalleries(currentGalleries); });
                continue;
            }
            if (data.cancelled && data.cancelled[id]) {
                el.classList.remove('active-download');
                status.innerHTML = '<span>\u274C Cancelled</span><span></span>';
                setTimeout(() => { if (el.parentNode) el.remove(); updateActiveCount(); }, 2000);
                trackedDownloads.delete(id);
                loadDownloaded().then(() => { if (currentGalleries.length) displayGalleries(currentGalleries); });
                continue;
            }
            const info = data.active && data.active[id];
            if (info) {
                el.classList.add('active-download');
                const pct = info.total > 0 ? (info.completed / info.total) * 100 : 0;
                fill.style.width = pct + '%';
                status.innerHTML = '<span>\u2B07 ' + info.completed + '/' + info.total + ' images</span><span>Folder: ' + info.folder_num + '</span>';
            }
        }
        updateActiveCount();
    } catch (e) { /* ignore polling errors */ }
}

setInterval(pollProgress, 1500);

(async function init() {
    await loadSettings();
    await loadDownloaded();
    loadPopular();
})();
