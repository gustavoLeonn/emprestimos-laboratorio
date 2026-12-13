const select = (selector, parent = document) => parent.querySelector(selector);
const inventoryList = select('#equipment-list');
const historyList = select('#history-list');
const search = select('#search');
const notice = select('#notice');
const state = { equipment: null, history: null };
const dateFormatter = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'short' });

function element(tag, className, text) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined) node.textContent = text;
    return node;
}

async function api(path, body) {
    const request = body === undefined ? {} : {
        method: 'POST',
        ...(body === null ? {} : { headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }),
    };
    const response = await fetch('/api' + path, request);
    if (!response.ok) {
        const problem = await response.json().catch(() => ({}));
        const error = new Error(problem.detail || 'Não foi possível concluir. Tente novamente.');
        error.status = response.status;
        throw error;
    }
    return response.json();
}

function equipmentRow(item) {
    const lent = item.activeLoanId !== null;
    const row = element('li', 'equipment-row');
    row.dataset.code = item.code;
    const label = element('div');
    const detail = element('p', 'item-detail');
    detail.append(element('span', 'item-code', item.code));
    if (lent) detail.append(document.createTextNode(' · ' + item.borrower));
    label.append(element('p', 'item-name', item.name), detail);

    const status = element('span', lent ? 'pill lent' : 'pill', lent ? 'Emprestado' : 'Disponível');
    const action = element('button', 'button secondary row-button', lent ? 'Devolver' : 'Emprestar');
    action.type = 'button';
    action.setAttribute('aria-label', action.textContent + ' ' + item.name);
    action.addEventListener('click', () => openItemDialog(lent ? returnDialog : loanDialog, item));
    row.append(label, status, action);
    return row;
}

function renderInventory() {
    if (state.equipment === null) return;
    const filter = select('input[name="status"]:checked').value;
    const term = search.value.trim().toLocaleLowerCase('pt-BR');
    const matches = state.equipment.filter((item) => {
        const available = item.activeLoanId === null;
        const matchesStatus = filter === 'all' || (available ? filter === 'available' : filter === 'lent');
        return matchesStatus && (item.name + ' ' + item.code).toLocaleLowerCase('pt-BR').includes(term);
    });

    inventoryList.replaceChildren(...matches.map(equipmentRow));
    const empty = select('#inventory-empty');
    empty.hidden = matches.length > 0;
    empty.textContent = state.equipment.length
        ? 'Nenhum equipamento corresponde ao filtro.'
        : 'O inventário está vazio. Cadastre seu primeiro equipamento.';

    const availableCount = state.equipment.filter((item) => item.activeLoanId === null).length;
    select('#total').textContent = state.equipment.length;
    select('#available').textContent = availableCount;
    select('#lent').textContent = state.equipment.length - availableCount;
}

function renderHistory() {
    const events = state.history.flatMap((loan) => {
        const withdrawal = { ...loan, date: loan.borrowedAt, returned: false };
        return loan.returnedAt
            ? [withdrawal, { ...loan, date: loan.returnedAt, returned: true }]
            : [withdrawal];
    });
    events.sort((first, second) =>
        Date.parse(second.date) - Date.parse(first.date) || Number(second.returned) - Number(first.returned));

    historyList.replaceChildren(...events.map((event) => {
        const row = element('li', 'history-item');
        const entry = element('div');
        const time = element('time', '', dateFormatter.format(new Date(event.date)));
        time.dateTime = event.date;
        entry.append(
            element('p', event.returned ? 'history-state' : 'history-state lent',
                event.returned ? 'Devolução' : 'Empréstimo'),
            element('p', 'item-name', event.name),
            element('p', 'item-detail', event.borrower),
            time,
        );
        row.append(element('i', event.returned ? 'dot available' : 'dot lent'), entry);
        return row;
    }));
    const empty = select('#history-empty');
    empty.hidden = events.length > 0;
    empty.textContent = 'As retiradas e devoluções aparecerão aqui.';
}

async function refresh() {
    try {
        const [equipment, history] = await Promise.all([api('/equipamentos'), api('/emprestimos')]);
        Object.assign(state, { equipment, history });
        renderInventory();
        renderHistory();
        select('#load-error').hidden = true;
    } catch {
        if (state.equipment === null) {
            select('#inventory-empty').textContent = 'Inventário indisponível.';
            select('#history-empty').textContent = 'Histórico indisponível.';
        }
        select('#load-error').hidden = false;
    }
}

const equipmentDialog = select('#equipment-dialog');
const loanDialog = select('#loan-dialog');
const returnDialog = select('#return-dialog');

function openDialog(dialog) {
    select('form', dialog).reset();
    select('.form-error', dialog).textContent = '';
    dialog.showModal();
    select('input', dialog)?.focus();
}

function openItemDialog(dialog, item) {
    dialog.dataset.equipmentId = item.id;
    dialog.dataset.loanId = item.activeLoanId ?? '';
    select('.selected-equipment', dialog).textContent = item.name + ' · ' + item.code;
    openDialog(dialog);
}

function handleForm(dialog, save, successText) {
    const form = select('form', dialog);
    const submit = select('button[type="submit"]', form);
    const errorMessage = select('.form-error', form);

    for (const button of form.querySelectorAll('.close, .cancel')) {
        button.addEventListener('click', () => dialog.close());
    }
    dialog.addEventListener('cancel', (event) => {
        if (submit.disabled) event.preventDefault();
    });
    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        if (submit.disabled) return;

        submit.disabled = true;
        for (const button of form.querySelectorAll('.close, .cancel')) button.disabled = true;
        errorMessage.textContent = '';
        notice.textContent = '';
        try {
            await save(Object.fromEntries(new FormData(form)));
            dialog.close();
            notice.textContent = successText;
            await refresh();
        } catch (error) {
            errorMessage.textContent = error.message;
            if (error.status === 409) await refresh();
        } finally {
            submit.disabled = false;
            for (const button of form.querySelectorAll('.close, .cancel')) button.disabled = false;
        }
    });
}

handleForm(equipmentDialog, (fields) => api('/equipamentos', fields), 'Equipamento cadastrado.');
handleForm(loanDialog, (fields) => api('/emprestimos', {
    equipmentId: Number(loanDialog.dataset.equipmentId),
    borrower: fields.borrower,
}), 'Empréstimo registrado.');
handleForm(returnDialog, () => api('/emprestimos/' + returnDialog.dataset.loanId + '/devolucao', null),
    'Devolução registrada.');

select('#open-equipment').addEventListener('click', () => openDialog(equipmentDialog));
select('#retry').addEventListener('click', refresh);
search.addEventListener('input', renderInventory);
select('.filters').addEventListener('change', renderInventory);
refresh();
