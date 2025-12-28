import './style.css';

const API_BASE = '/api/v1';
const tokenKey = 'pdf2word-token';
const state = {
  token: localStorage.getItem(tokenKey) || '',
  jobs: [],
  sseMap: new Map(),
  selectedJobId: ''
};

const loginCard = document.getElementById('loginCard');
const mainCard = document.getElementById('mainCard');
const jobsCard = document.getElementById('jobsCard');
const detailCard = document.getElementById('detailCard');
const previewCard = document.getElementById('previewCard');
const statusBar = document.getElementById('statusBar');
const loginHint = document.getElementById('loginHint');
const uploadHint = document.getElementById('uploadHint');
const jobsGrid = document.getElementById('jobsGrid');
const detailTitle = document.getElementById('detailTitle');
const detailStatus = document.getElementById('detailStatus');
const detailStage = document.getElementById('detailStage');
const detailStats = document.getElementById('detailStats');
const detailProgress = document.getElementById('detailProgress');
const detailError = document.getElementById('detailError');
const logsContainer = document.getElementById('logsContainer');
const previewContainer = document.getElementById('previewContainer');

const passwordInput = document.getElementById('passwordInput');
const loginBtn = document.getElementById('loginBtn');
const logoutBtn = document.getElementById('logoutBtn');
const uploadBtn = document.getElementById('uploadBtn');
const fileInput = document.getElementById('fileInput');
const pageRangeInput = document.getElementById('pageRangeInput');
const refreshBtn = document.getElementById('refreshBtn');
const refreshLogsBtn = document.getElementById('refreshLogsBtn');
const closeDetailBtn = document.getElementById('closeDetailBtn');
const closePreviewBtn = document.getElementById('closePreviewBtn');

function setToken(token) {
  state.token = token || '';
  if (token) {
    localStorage.setItem(tokenKey, token);
  } else {
    localStorage.removeItem(tokenKey);
  }
}

function updateLayout() {
  const loggedIn = Boolean(state.token);
  loginCard.classList.toggle('hidden', loggedIn);
  mainCard.classList.toggle('hidden', !loggedIn);
  jobsCard.classList.toggle('hidden', !loggedIn);
  statusBar.textContent = loggedIn ? '已登录' : '未登录';
  if (!loggedIn) {
    previewCard.classList.add('hidden');
    detailCard.classList.add('hidden');
  }
}

async function apiFetch(path, options = {}) {
  const headers = options.headers || {};
  if (state.token) {
    headers['X-Auth-Token'] = state.token;
  }
  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers
  });
  if (response.status === 401) {
    setToken('');
    updateLayout();
    throw new Error('请先登录');
  }
  return response;
}

async function login() {
  loginHint.textContent = '';
  const password = passwordInput.value.trim();
  if (!password) {
    loginHint.textContent = '请输入密码';
    return;
  }
  const response = await fetch(`${API_BASE}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ password })
  });
  const data = await response.json();
  if (!response.ok || data.code !== '0') {
    loginHint.textContent = data.message || '登录失败';
    return;
  }
  setToken(data.data.token);
  passwordInput.value = '';
  updateLayout();
  await loadJobs();
}

async function loadJobs() {
  const response = await apiFetch('/jobs');
  const data = await response.json();
  if (data.code !== '0') {
    throw new Error(data.message || '加载失败');
  }
  state.jobs = data.data.items || [];
  renderJobs();
  state.jobs.forEach((job) => attachSse(job.id));
}

function renderJobs() {
  jobsGrid.innerHTML = '';
  if (!state.jobs.length) {
    jobsGrid.innerHTML = '<div>暂无任务</div>';
    return;
  }
  state.jobs.forEach((job) => {
    const card = document.createElement('div');
    card.className = 'job-card';

    const header = document.createElement('div');
    header.className = 'job-header';
    header.innerHTML = `<strong>${job.filename || job.id}</strong><span class="tag">${job.status}</span>`;

    const meta = document.createElement('div');
    const stage = job.stage ? `阶段 ${job.stage}` : '阶段 -';
    meta.textContent = `状态 ${job.status || '-'} · ${stage} · 进度 ${job.progress || 0}% · 页数 ${job.pageCount || '-'}`;

    const progress = document.createElement('div');
    progress.className = 'progress';
    progress.innerHTML = `<span style="width:${job.progress || 0}%"></span>`;

    const actions = document.createElement('div');
    actions.className = 'job-actions';

    const detailBtn = document.createElement('button');
    detailBtn.textContent = '详情';
    detailBtn.className = 'ghost';
    detailBtn.onclick = () => openDetail(job.id);
    actions.appendChild(detailBtn);

    const previewBtn = document.createElement('button');
    previewBtn.textContent = '预览';
    previewBtn.className = 'ghost';
    previewBtn.onclick = () => openPreview(job.id);
    actions.appendChild(previewBtn);

    const downloadBtn = document.createElement('a');
    downloadBtn.textContent = '下载Word';
    downloadBtn.className = 'ghost';
    downloadBtn.href = `${API_BASE}/jobs/${job.id}/download?token=${state.token}`;
    downloadBtn.target = '_blank';
    actions.appendChild(downloadBtn);

    const cancelBtn = document.createElement('button');
    cancelBtn.textContent = '取消';
    cancelBtn.className = 'ghost';
    cancelBtn.onclick = () => cancelJob(job.id);
    actions.appendChild(cancelBtn);

    const deleteBtn = document.createElement('button');
    deleteBtn.textContent = '删除';
    deleteBtn.className = 'ghost';
    deleteBtn.onclick = () => deleteJob(job.id);
    actions.appendChild(deleteBtn);

    card.appendChild(header);
    card.appendChild(meta);
    card.appendChild(progress);
    card.appendChild(actions);
    jobsGrid.appendChild(card);
  });
}

function renderDetail(job) {
  if (!job) {
    return;
  }
  detailTitle.textContent = job.filename || job.id || '-';
  detailStatus.textContent = job.status || '-';
  detailStage.textContent = job.stage ? `阶段 ${job.stage}` : '阶段 -';
  detailStats.textContent = `进度 ${job.progress || 0}% · 已处理 ${job.processedPages || 0}/${job.pageCount || '-'} 页 · 更新时间 ${job.updatedAt || ''}`;
  const bar = detailProgress.querySelector('span');
  if (bar) {
    bar.style.width = `${job.progress || 0}%`;
  }
  detailError.textContent = job.errorMessage ? `错误：${job.errorMessage}` : '';
}

async function refreshDetail() {
  if (!state.selectedJobId) {
    return;
  }
  try {
    const response = await apiFetch(`/jobs/${state.selectedJobId}`);
    const data = await response.json();
    if (data.code !== '0') {
      return;
    }
    updateJob(data.data);
  } catch (err) {
    console.warn(err);
  }
}

async function loadLogs() {
  if (!state.selectedJobId) {
    return;
  }
  try {
    const response = await apiFetch(`/jobs/${state.selectedJobId}/logs?limit=200`);
    const data = await response.json();
    if (data.code !== '0') {
      return;
    }
    const lines = data.data || [];
    logsContainer.textContent = lines.length ? lines.join('\n') : '暂无日志';
  } catch (err) {
    console.warn(err);
  }
}

async function openDetail(id) {
  state.selectedJobId = id;
  detailCard.classList.remove('hidden');
  await refreshDetail();
  await loadLogs();
}

function closeDetail() {
  state.selectedJobId = '';
  detailCard.classList.add('hidden');
  detailTitle.textContent = '-';
  detailStatus.textContent = '-';
  detailStage.textContent = '-';
  detailStats.textContent = '-';
  detailError.textContent = '';
  const bar = detailProgress.querySelector('span');
  if (bar) {
    bar.style.width = '0%';
  }
  logsContainer.textContent = '暂无日志';
}

function updateJob(job) {
  const idx = state.jobs.findIndex((item) => item.id === job.id);
  if (idx >= 0) {
    state.jobs[idx] = job;
  } else {
    state.jobs.unshift(job);
  }
  renderJobs();
  if (state.selectedJobId === job.id) {
    renderDetail(job);
    loadLogs();
  }
  if (['COMPLETED', 'FAILED', 'CANCELED'].includes(job.status)) {
    closeSse(job.id);
  }
}

function attachSse(jobId) {
  if (!state.token || state.sseMap.has(jobId)) {
    return;
  }
  const source = new EventSource(`${API_BASE}/jobs/${jobId}/events?token=${state.token}`);
  source.addEventListener('job', (event) => {
    try {
      const job = JSON.parse(event.data);
      updateJob(job);
    } catch (err) {
      console.warn(err);
    }
  });
  source.addEventListener('error', () => {
    source.close();
    state.sseMap.delete(jobId);
  });
  state.sseMap.set(jobId, source);
}

function closeSse(jobId) {
  const source = state.sseMap.get(jobId);
  if (source) {
    source.close();
    state.sseMap.delete(jobId);
  }
}

async function uploadJob() {
  uploadHint.textContent = '';
  if (!fileInput.files.length) {
    uploadHint.textContent = '请选择PDF文件';
    return;
  }
  const form = new FormData();
  form.append('file', fileInput.files[0]);
  if (pageRangeInput.value.trim()) {
    form.append('pageRange', pageRangeInput.value.trim());
  }
  const response = await apiFetch('/jobs', {
    method: 'POST',
    body: form
  });
  const data = await response.json();
  if (data.code !== '0') {
    uploadHint.textContent = data.message || '上传失败';
    return;
  }
  fileInput.value = '';
  pageRangeInput.value = '';
  updateJob(data.data);
  attachSse(data.data.id);
}

async function cancelJob(id) {
  await apiFetch(`/jobs/${id}/cancel`, { method: 'POST' });
}

async function deleteJob(id) {
  await apiFetch(`/jobs/${id}`, { method: 'DELETE' });
  state.jobs = state.jobs.filter((job) => job.id !== id);
  if (state.selectedJobId === id) {
    closeDetail();
  }
  renderJobs();
}

async function openPreview(id) {
  const response = await apiFetch(`/jobs/${id}/preview`);
  const data = await response.json();
  if (data.code !== '0') {
    return;
  }
  previewContainer.innerHTML = '';
  data.data.forEach((item) => {
    const img = document.createElement('img');
    img.src = `${item.url}?token=${state.token}`;
    img.alt = `page-${item.page}`;
    previewContainer.appendChild(img);
  });
  previewCard.classList.remove('hidden');
}

loginBtn.addEventListener('click', login);
logoutBtn.addEventListener('click', () => {
  setToken('');
  state.jobs = [];
  state.selectedJobId = '';
  renderJobs();
  updateLayout();
});
uploadBtn.addEventListener('click', uploadJob);
refreshBtn.addEventListener('click', loadJobs);
refreshLogsBtn.addEventListener('click', loadLogs);
closeDetailBtn.addEventListener('click', closeDetail);
closePreviewBtn.addEventListener('click', () => previewCard.classList.add('hidden'));

updateLayout();
if (state.token) {
  loadJobs();
}
