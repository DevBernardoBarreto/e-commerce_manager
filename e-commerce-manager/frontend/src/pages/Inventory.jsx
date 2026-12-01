import React, { useState } from 'react';
import { api, dateTime } from '../api.js';
import { useLoad } from '../hooks.js';
import { Alert, Badge, Modal } from '../components/ui.jsx';

export default function Inventory() {
  const [onlyLow, setOnlyLow] = useState(false);
  const [action, setAction] = useState(null); // { kind: 'entry'|'exit'|'min'|'history', row }
  const [qty, setQty] = useState(1);
  const [reason, setReason] = useState('');
  const [history, setHistory] = useState([]);
  const [formError, setFormError] = useState('');
  const [notice, setNotice] = useState('');

  const { data, error, loading, reload } = useLoad(async () => {
    const [products, stock] = await Promise.all([api.products.list(), api.inventory.list()]);
    const byProduct = Object.fromEntries(stock.map((s) => [s.productId, s]));
    // Uma linha por produto do catalogo (mesmo os que ainda nao tem registro de estoque).
    return products.map((p) => ({ product: p, stock: byProduct[p.id] || null }));
  });

  const start = async (kind, row) => {
    setAction({ kind, row });
    setFormError('');
    setReason('');
    setQty(kind === 'min' ? row.stock?.minQuantity ?? 5 : 1);
    if (kind === 'history') {
      try {
        setHistory(await api.inventory.movements(row.product.id));
      } catch (e) {
        setHistory([]);
        setFormError(e.message);
      }
    }
  };

  const submit = async (e) => {
    e.preventDefault();
    const { kind, row } = action;
    const id = row.product.id;
    try {
      if (kind === 'entry') await api.inventory.entry(id, { quantity: Number(qty), reason, sku: row.product.sku });
      if (kind === 'exit') await api.inventory.exit(id, { quantity: Number(qty), reason });
      if (kind === 'min') await api.inventory.setMin(id, Number(qty));
      setAction(null);
      setNotice('Estoque atualizado.');
      reload();
    } catch (err) {
      setFormError(err.message);
    }
  };

  const rows = (data || []).filter((r) => !onlyLow || r.stock?.lowStock);
  const titles = { entry: 'Registrar entrada', exit: 'Registrar saída', min: 'Estoque mínimo', history: 'Histórico de movimentos' };

  return (
    <>
      <div className="row between">
        <h2>Estoque</h2>
        <label className="check">
          <input type="checkbox" checked={onlyLow} onChange={(e) => setOnlyLow(e.target.checked)} /> Somente estoque baixo
        </label>
      </div>
      <Alert kind="info" onClose={() => setNotice('')}>{notice}</Alert>
      <Alert>{error}</Alert>

      <section className="card">
        {loading && !data ? <p>Carregando…</p> : (
          <table>
            <thead><tr><th>Produto</th><th>SKU</th><th>Saldo</th><th>Mínimo</th><th>Situação</th><th></th></tr></thead>
            <tbody>
              {rows.map(({ product, stock }) => (
                <tr key={product.id}>
                  <td>{product.name}</td>
                  <td>{product.sku}</td>
                  <td className={stock?.lowStock ? 'danger' : ''}>{stock ? stock.quantity : '—'}</td>
                  <td>{stock ? stock.minQuantity : '—'}</td>
                  <td>{!stock ? <span className="muted">Sem registro</span> : stock.lowStock ? <span className="badge failed">Estoque baixo</span> : <span className="badge confirmed">OK</span>}</td>
                  <td className="actions">
                    <button onClick={() => start('entry', { product, stock })}>Entrada</button>
                    <button className="secondary" disabled={!stock} onClick={() => start('exit', { product, stock })}>Saída</button>
                    <button className="secondary" disabled={!stock} onClick={() => start('min', { product, stock })}>Mínimo</button>
                    <button className="secondary" disabled={!stock} onClick={() => start('history', { product, stock })}>Histórico</button>
                  </td>
                </tr>
              ))}
              {rows.length === 0 && <tr><td colSpan="6" className="muted">Nada para exibir.</td></tr>}
            </tbody>
          </table>
        )}
      </section>

      {action && (
        <Modal title={`${titles[action.kind]} — ${action.row.product.name}`} onClose={() => setAction(null)}>
          {action.kind === 'history' ? (
            <>
              <Alert>{formError}</Alert>
              <table>
                <thead><tr><th>Data</th><th>Tipo</th><th>Qtd</th><th>Saldo</th><th>Motivo</th></tr></thead>
                <tbody>
                  {history.map((m) => (
                    <tr key={m.id}>
                      <td>{dateTime(m.createdAt)}</td><td><Badge value={m.type} /></td>
                      <td>{m.quantity}</td><td>{m.balanceAfter}</td><td>{m.reason}</td>
                    </tr>
                  ))}
                  {history.length === 0 && <tr><td colSpan="5" className="muted">Sem movimentos.</td></tr>}
                </tbody>
              </table>
            </>
          ) : (
            <form onSubmit={submit} className="form">
              <Alert>{formError}</Alert>
              <label>{action.kind === 'min' ? 'Estoque mínimo (alerta)' : 'Quantidade'}
                <input required type="number" min={action.kind === 'min' ? 0 : 1} value={qty} onChange={(e) => setQty(e.target.value)} />
              </label>
              {action.kind !== 'min' && (
                <label>Motivo (opcional)<input maxLength="255" value={reason} onChange={(e) => setReason(e.target.value)} /></label>
              )}
              <div className="row end">
                <button type="button" className="secondary" onClick={() => setAction(null)}>Cancelar</button>
                <button type="submit">Confirmar</button>
              </div>
            </form>
          )}
        </Modal>
      )}
    </>
  );
}
