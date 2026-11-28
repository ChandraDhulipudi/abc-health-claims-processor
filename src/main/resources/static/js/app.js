const state = {
    latestResults: [],
    latestCsvContent: '',
    refData: { plans: [], coverages: [], policyHolders: [] },
    splitChart: null,
};

const usdFormatter = new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
});

function formatCurrency(value) {
    return value == null ? '-' : usdFormatter.format(Number(value));
}

function escapeHtml(unsafe) {
    if (unsafe == null) return '';
    return String(unsafe)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

async function apiRequest(url, options = {}) {
    const response = await fetch(url, options);
    const data = await response.json();
    if (!response.ok) {
        throw new Error(data.detail || data.error || `Request failed (${response.status})`);
    }
    return data;
}

function switchTab(activeTab) {
    document.querySelectorAll('.tab-btn').forEach((btn) => {
        const isSelected = btn.dataset.tab === activeTab;
        btn.className = isSelected
            ? 'tab-btn px-4 py-2 rounded-lg text-sm font-semibold bg-white text-indigo-950 shadow'
            : 'tab-btn px-4 py-2 rounded-lg text-sm font-semibold text-blue-100 hover:bg-white/10';
    });

    ['batch', 'realtime', 'reference'].forEach((tab) => {
        document.getElementById(`view-${tab}`).classList.toggle('hidden', tab !== activeTab);
    });
}

function showAlert(type, message) {
    const el = document.getElementById('batchAlert');
    el.className = 'rounded-xl p-4 text-sm font-medium border ';
    el.className +=
        type === 'error'
            ? 'bg-rose-50 text-rose-800 border-rose-200'
            : 'bg-emerald-50 text-emerald-800 border-emerald-200';
    el.textContent = message;
}

async function handlePathBatchSubmit(event) {
    event.preventDefault();
    const btn = document.getElementById('runPathBtn');
    const inputPath = document.getElementById('inputPath').value.trim();
    const outputPath = document.getElementById('outputPath').value.trim();

    btn.disabled = true;
    btn.textContent = 'Processing...';
    try {
        const data = await apiRequest('/api/claims/batch/paths', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ inputPath, outputPath }),
        });
        showAlert('success', `Processed ${data.results.length} transactions and wrote output to: ${data.outputFile}`);
        state.latestResults = data.results;
        state.latestCsvContent = '';
        document.getElementById('downloadCsvBtn').classList.add('hidden');
        renderSummaryAndTable();
    } catch (err) {
        showAlert('error', err.message);
    } finally {
        btn.disabled = false;
        btn.textContent = 'Process Local CSV & Save Output';
    }
}

async function handleFileUpload(file) {
    if (!file) return;
    const formData = new FormData();
    formData.append('file', file);

    try {
        const data = await apiRequest('/api/claims/batch/upload', {
            method: 'POST',
            body: formData,
        });
        showAlert('success', `Successfully adjudicated ${data.results.length} transactions from "${file.name}".`);
        state.latestResults = data.results;
        state.latestCsvContent = data.csvContent;
        document.getElementById('downloadCsvBtn').classList.remove('hidden');
        renderSummaryAndTable();
    } catch (err) {
        showAlert('error', err.message);
    }
}

function downloadLatestCsv() {
    if (!state.latestCsvContent) return;
    const blob = new Blob([state.latestCsvContent], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = 'ProcessedTransactions.csv';
    link.click();
    URL.revokeObjectURL(url);
}

function renderSummaryAndTable() {
    document.getElementById('batchSummarySection').classList.remove('hidden');

    let billed = 0;
    let planPays = 0;
    let holderPays = 0;
    let errors = 0;

    state.latestResults.forEach((r) => {
        if (r.errorCode) {
            errors++;
        } else {
            billed += Number(r.billedAmount || 0);
            planPays += Number(r.planPays || 0);
            holderPays += Number(r.policyHolderPays || 0);
        }
    });

    document.getElementById('kpiTotal').textContent = state.latestResults.length;
    document.getElementById('kpiBilled').textContent = formatCurrency(billed);
    document.getElementById('kpiPlanPays').textContent = formatCurrency(planPays);
    document.getElementById('kpiHolderPays').textContent = formatCurrency(holderPays);
    document.getElementById('kpiErrors').textContent = errors;

    if (state.splitChart) state.splitChart.destroy();
    state.splitChart = new Chart(document.getElementById('splitChart'), {
        type: 'doughnut',
        data: {
            labels: ['Plan Pays', 'Policyholder Pays'],
            datasets: [
                {
                    data: [planPays, holderPays],
                    backgroundColor: ['#10b981', '#4f46e5'],
                    borderWidth: 0,
                },
            ],
        },
        options: { plugins: { legend: { position: 'bottom' } } },
    });

    renderResultsTable();
}

function renderResultsTable() {
    const query = (document.getElementById('tableFilter').value || '').toLowerCase();
    const tbody = document.getElementById('resultsTbody');

    const rowsHtml = state.latestResults
        .map((r, idx) => {
            const searchable = `${r.policyId} ${r.policyHolderId} ${r.coverageMainCategory} ${r.coverageSubCategory} ${r.errorCode} ${r.processingMessage}`.toLowerCase();
            if (query && !searchable.includes(query)) return '';

            const isErr = Boolean(r.errorCode);
            const dedCell =
                r.individualAccumulatedDeductible != null
                    ? `${formatCurrency(r.individualAccumulatedDeductible)} / ${formatCurrency(r.familyAccumulatedDeductible)}`
                    : '-';

            const statusCell = isErr
                ? `<span class="px-2 py-0.5 rounded bg-rose-100 text-rose-800 font-semibold">${escapeHtml(r.errorCode)}: ${escapeHtml(r.errorMessage)}</span>`
                : `<span class="text-slate-600">${escapeHtml(r.processingMessage)}</span>`;

            return `
        <tr class="${isErr ? 'bg-rose-50/70' : 'hover:bg-slate-50'}">
          <td class="p-3 font-mono text-slate-400">${idx + 1}</td>
          <td class="p-3">
            <div class="font-semibold">${escapeHtml(r.policyHolderId) || '-'}</div>
            <div class="text-slate-400">${escapeHtml(r.policyId) || '-'}</div>
          </td>
          <td class="p-3 whitespace-nowrap">${escapeHtml(r.dateOfService) || '-'}</td>
          <td class="p-3">
            <div class="font-medium">${escapeHtml(r.coverageSubCategory) || '-'}</div>
            <div class="text-slate-400">${escapeHtml(r.coverageMainCategory) || '-'}</div>
          </td>
          <td class="p-3 text-right font-mono">${formatCurrency(r.billedAmount)}</td>
          <td class="p-3 text-right font-mono font-semibold text-indigo-700">${formatCurrency(r.policyHolderPays)}</td>
          <td class="p-3 text-right font-mono font-semibold text-emerald-700">${formatCurrency(r.planPays)}</td>
          <td class="p-3 whitespace-nowrap"><span class="px-2 py-0.5 rounded bg-slate-100 font-medium">${escapeHtml(r.ruleUsed) || '-'}</span></td>
          <td class="p-3 text-right font-mono">${dedCell}</td>
          <td class="p-3">${statusCell}</td>
        </tr>
      `;
        })
        .join('');

    tbody.innerHTML = rowsHtml;
}

function populateReferenceViews() {
    document.getElementById('plansGrid').innerHTML = state.refData.plans
        .map(
            (p) => `
      <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
        <div class="flex justify-between items-center">
          <span class="px-2.5 py-1 rounded-lg bg-indigo-50 text-indigo-700 font-bold text-xs">${escapeHtml(p.planId)}</span>
          <span class="text-xs text-slate-400">${escapeHtml(p.coverageType)}</span>
        </div>
        <h3 class="text-base font-bold text-slate-900 mt-3">${escapeHtml(p.planName)}</h3>
        <div class="mt-4 pt-4 border-t border-slate-100 grid grid-cols-2 gap-2 text-xs">
          <div><span class="text-slate-400 block">Ind. Deductible</span><span class="font-bold text-slate-800">${formatCurrency(p.individualDeductible)}</span></div>
          <div><span class="text-slate-400 block">Fam. Deductible</span><span class="font-bold text-slate-800">${formatCurrency(p.familyDeductible)}</span></div>
        </div>
      </div>
    `
        )
        .join('');

    const holdersTbody = document.getElementById('holdersTbody');
    const rtHolder = document.getElementById('rtHolder');

    holdersTbody.innerHTML = state.refData.policyHolders
        .map(
            (h) => `
      <tr class="hover:bg-slate-50">
        <td class="p-3 font-mono">${escapeHtml(h.policyId)}</td>
        <td class="p-3 font-mono font-semibold">${escapeHtml(h.policyHolderId)}</td>
        <td class="p-3">${escapeHtml(h.firstName)} ${escapeHtml(h.lastName)}</td>
        <td class="p-3"><span class="px-2 py-0.5 rounded bg-indigo-50 text-indigo-700 font-semibold">${escapeHtml(h.planId)}</span></td>
        <td class="p-3">${escapeHtml(h.coverageStartDate)} &rarr; ${escapeHtml(h.coverageEndDate) || 'Active'}</td>
        <td class="p-3 text-right font-mono">${formatCurrency(h.individualAccumulatedDeductible)}</td>
        <td class="p-3 text-right font-mono">${formatCurrency(h.familyAccumulatedDeductible)}</td>
      </tr>
    `
        )
        .join('');

    rtHolder.innerHTML = state.refData.policyHolders
        .map(
            (h) =>
                `<option value="${escapeHtml(h.policyHolderId)}">${escapeHtml(h.policyHolderId)} — ${escapeHtml(h.firstName)} ${escapeHtml(h.lastName)} (${escapeHtml(h.planId)})</option>`
        )
        .join('');

    prefillHolderDefaults();

    const mainCats = [...new Set(state.refData.coverages.map((c) => c.mainCategory))];
    document.getElementById('rtMainCat').innerHTML = mainCats
        .map((c) => `<option value="${escapeHtml(c)}">${escapeHtml(c)}</option>`)
        .join('');
    populateSubCategories();
}

function prefillHolderDefaults() {
    const id = document.getElementById('rtHolder').value;
    const holder = state.refData.policyHolders.find((x) => x.policyHolderId === id);
    if (holder) {
        document.getElementById('rtIndAccum').value = holder.individualAccumulatedDeductible;
        document.getElementById('rtFamAccum').value = holder.familyAccumulatedDeductible;
    }
}

function populateSubCategories() {
    const main = document.getElementById('rtMainCat').value;
    const subs = new Set();
    state.refData.coverages
        .filter((c) => c.mainCategory === main)
        .forEach((c) => {
            c.subCategory.split(',').forEach((s) => {
                const clean = s.trim();
                if (!clean.endsWith('ETC.')) subs.add(clean);
            });
        });

    document.getElementById('rtSubCat').innerHTML = [...subs]
        .map((s) => `<option value="${escapeHtml(s)}">${escapeHtml(s)}</option>`)
        .join('');
}

async function handleRealtimeSubmit(event) {
    event.preventDefault();
    const btn = document.getElementById('rtSubmitBtn');
    const holderId = document.getElementById('rtHolder').value;
    const holder = state.refData.policyHolders.find((x) => x.policyHolderId === holderId);

    const payload = {
        policyId: holder ? holder.policyId : '',
        policyHolderId: holderId,
        dateOfService: document.getElementById('rtDate').value,
        coverageMainCategory: document.getElementById('rtMainCat').value,
        coverageSubCategory: document.getElementById('rtSubCat').value,
        billedAmount: parseFloat(document.getElementById('rtBilled').value),
        individualAccumulatedDeductible: parseFloat(document.getElementById('rtIndAccum').value),
        familyAccumulatedDeductible: parseFloat(document.getElementById('rtFamAccum').value),
    };

    btn.disabled = true;
    btn.textContent = 'Calculating...';
    try {
        const r = await apiRequest('/api/claims/process', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload),
        });

        const out = document.getElementById('rtOutput');
        out.classList.remove('hidden');

        if (r.errorCode) {
            out.innerHTML = `<div class="text-rose-700 font-bold">${escapeHtml(r.errorCode)}: ${escapeHtml(r.errorMessage)}</div>`;
        } else {
            out.innerHTML = `
        <div class="grid grid-cols-3 gap-4 text-center mb-4">
          <div class="bg-white p-3 rounded-xl border border-slate-200">
            <div class="text-xs text-slate-400">Policyholder Pays</div>
            <div class="text-xl font-bold text-indigo-700">${formatCurrency(r.policyHolderPays)}</div>
          </div>
          <div class="bg-white p-3 rounded-xl border border-slate-200">
            <div class="text-xs text-slate-400">Plan Pays</div>
            <div class="text-xl font-bold text-emerald-600">${formatCurrency(r.planPays)}</div>
          </div>
          <div class="bg-white p-3 rounded-xl border border-slate-200">
            <div class="text-xs text-slate-400">New Ind / Fam Deductible</div>
            <div class="text-sm font-bold text-slate-800 mt-1">${formatCurrency(r.individualAccumulatedDeductible)} / ${formatCurrency(r.familyAccumulatedDeductible)}</div>
          </div>
        </div>
        <div class="text-xs text-slate-600"><strong>Rule Applied:</strong> ${escapeHtml(r.ruleUsed)} &mdash; ${escapeHtml(r.processingMessage)}</div>
      `;
        }
    } catch (err) {
        const out = document.getElementById('rtOutput');
        out.classList.remove('hidden');
        out.innerHTML = `<div class="text-rose-700 font-bold">${escapeHtml(err.message)}</div>`;
    } finally {
        btn.disabled = false;
        btn.textContent = 'Calculate Claim Split';
    }
}

function wireEvents() {
    document.querySelectorAll('.tab-btn').forEach((btn) => {
        btn.addEventListener('click', () => switchTab(btn.dataset.tab));
    });

    document.getElementById('pathBatchForm').addEventListener('submit', handlePathBatchSubmit);
    document.getElementById('realtimeForm').addEventListener('submit', handleRealtimeSubmit);
    document.getElementById('rtHolder').addEventListener('change', prefillHolderDefaults);
    document.getElementById('rtMainCat').addEventListener('change', populateSubCategories);
    document.getElementById('tableFilter').addEventListener('input', renderResultsTable);
    document.getElementById('downloadCsvBtn').addEventListener('click', downloadLatestCsv);

    // File input & true drag-and-drop listeners
    const fileInput = document.getElementById('csvFileInput');
    const dropZone = document.getElementById('dropZone');

    fileInput.addEventListener('change', (e) => handleFileUpload(e.target.files[0]));

    ['dragenter', 'dragover'].forEach((evt) => {
        dropZone.addEventListener(evt, (e) => {
            e.preventDefault();
            dropZone.classList.add('dropzone-active');
        });
    });

    ['dragleave', 'drop'].forEach((evt) => {
        dropZone.addEventListener(evt, (e) => {
            e.preventDefault();
            dropZone.classList.remove('dropzone-active');
        });
    });

    dropZone.addEventListener('drop', (e) => {
        const file = e.dataTransfer?.files?.[0];
        if (file) handleFileUpload(file);
    });
}

async function init() {
    wireEvents();
    try {
        state.refData = await apiRequest('/api/reference');
        populateReferenceViews();
    } catch (err) {
        showAlert('error', `Failed to load reference data: ${err.message}`);
    }
}

document.addEventListener('DOMContentLoaded', init);