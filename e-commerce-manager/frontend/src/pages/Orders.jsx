import React, { useState } from 'react';
import { api, dateTime, money } from '../api.js';
import { useLoad } from '../hooks.js';
import { Alert, Badge, Modal, label } from '../components/ui.jsx';

// Proximas acoes permitidas na interface (espelha a maquina de estados do Order Service).
const ACTIONS = {
  CONFIRMED: ['SHIPPED', 'CANCELLED'],
  SHIPPED: ['DELIVERED'],
};
const STATUSES = ['PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED', 'FAILED'];

export default function Orders() {
  const [status, setStatus] = useState('');
  const [expanded, setExpanded] = useState(null);
  const [creating, setCreating] = useState(false);
  const [notice, setNotice] = useState('');
  const [noticeKind, setNoticeKind] = useState('info');
  const { data, error, loading, reload } = useLoad(() => api.orders.list(status), [status]);

  const tell = (msg, kind = 'info') => {
    setNotice(msg);
    setNoticeKind(kind);
  };

  const change = async (order, target) => {
    try {
      await api.orders.setStatus(order.id, target);
      tell(`Pedido ${order.id}: ${label(target)}.`);
    } catch (e) {
      tell(e.message, 'error');
    }
    reload();
  };

  return (
    <>
      <div className="row between">
        <h2>Pedidos</h2>
        <button onClick={() => setCreating(true)}>Novo pedido</button>
      </div>
      <div className="row">
        <select value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="">Todos os status</option>
          {STATUSES.map((s) => <option key={s} value={s}>{label(s)}</option>)}
        </select>
      </div>
      <Alert kind={noticeKind} onClose={() => setNotice('')}>{notice}</Alert>
      <Alert>{error}</Alert>

      <section className="card">
        {loading && !data ? <p>Carregando…</p> : (
          <table>
            <thead><tr><th>#</th><th>Cliente</th><th>Total</th><th>Status</th><th>Data</th><th></th></tr></thead>
            <tbody>
              {(data || []).map((o) => (
                <React.Fragment key={o.id}>
                  <tr>
                    <td>{o.id}</td>
                    <td>{o.customerName}<div className="muted small">{o.customerEmail}</div></td>
                    <td>{money(o.total)}</td>
                    <td><Badge value={o.status} /></td>
                    <td>{dateTime(o.createdAt)}</td>
                    <td className="actions">
                      <button className="secondary" onClick={() => setExpanded(expanded === o.id ? null : o.id)}>
                        {expanded === o.id ? 'Ocultar' : 'Detalhes'}
                      </button>
                      {(ACTIONS[o.status] || []).map((t) => (
                        <button key={t} className={t === 'CANCELLED' ? 'danger-btn' : ''} onClick={() => change(o, t)}>{label(t)}</button>
                      ))}
                    </td>
                  </tr>
                  {expanded === o.id && (
                    <tr className="details">
                      <td colSpan="6">
                        {o.failureReason && <p className="danger">Motivo da falha: {o.failureReason}</p>}
                        <table>
                          <thead><tr><th>Produto</th><th>SKU</th><th>Preço</th><th>Qtd</th><th>Subtotal</th></tr></thead>
                          <tbody>
                            {o.items.map((i) => (
                              <tr key={i.productId}>
                                <td>{i.productName}</td><td>{i.sku}</td><td>{money(i.unitPrice)}</td>
                                <td>{i.quantity}</td><td>{money(i.subtotal)}</td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      </td>
                    </tr>
                  )}
                </React.Fragment>
              ))}
              {data && data.length === 0 && <tr><td colSpan="6" className="muted">Nenhum pedido.</td></tr>}
            </tbody>
          </table>
        )}
      </section>

      {creating && (
        <NewOrder
          onClose={() => setCreating(false)}
          onDone={(msg, kind) => {
            setCreating(false);
            tell(msg, kind);
            reload();
          }}
        />
      )}
    </>
  );
}

function NewOrder({ onClose, onDone }) {
  const { data: products } = useLoad(() => api.products.list());
  const [customerName, setCustomerName] = useState('');
  const [customerEmail, setCustomerEmail] = useState('');
  const [lines, setLines] = useState([{ productId: '', quantity: 1 }]);
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const active = (products || []).filter((p) => p.active);
  const setLine = (idx, patch) => setLines(lines.map((l, i) => (i === idx ? { ...l, ...patch } : l)));
  const total = lines.reduce((sum, l) => {
    const p = active.find((x) => String(x.id) === String(l.productId));
    return sum + (p ? Number(p.price) * Number(l.quantity || 0) : 0);
  }, 0);

  const submit = async (e) => {
    e.preventDefault();
    setSaving(true);
    setFormError('');
    try {
      const items = lines.filter((l) => l.productId).map((l) => ({ productId: Number(l.productId), quantity: Number(l.quantity) }));
      const order = await api.orders.create({ customerName, customerEmail, items });
      onDone(`Pedido ${order.id} criado e confirmado.`, 'info');
    } catch (err) {
      setFormError(err.message);
      setSaving(false);
    }
  };

  return (
    <Modal title="Novo pedido" onClose={onClose}>
      <form onSubmit={submit} className="form">
        <Alert>{formError}</Alert>
        <div className="row">
          <label>Cliente<input required value={customerName} onChange={(e) => setCustomerName(e.target.value)} /></label>
          <label>E-mail<input required type="email" value={customerEmail} onChange={(e) => setCustomerEmail(e.target.value)} /></label>
        </div>
        {lines.map((l, idx) => (
          <div className="row" key={idx}>
            <label className="grow">Produto
              <select required value={l.productId} onChange={(e) => setLine(idx, { productId: e.target.value })}>
                <option value="">Selecione…</option>
                {active.map((p) => <option key={p.id} value={p.id}>{p.name} — {money(p.price)}</option>)}
              </select>
            </label>
            <label>Qtd<input required type="number" min="1" value={l.quantity} onChange={(e) => setLine(idx, { quantity: e.target.value })} /></label>
            {lines.length > 1 && (
              <button type="button" className="secondary" onClick={() => setLines(lines.filter((_, i) => i !== idx))}>Remover</button>
            )}
          </div>
        ))}
        <button type="button" className="secondary" onClick={() => setLines([...lines, { productId: '', quantity: 1 }])}>+ Adicionar item</button>
        <p><strong>Total estimado: {money(total)}</strong> <span className="muted small">(o preço final vem do catálogo)</span></p>
        <div className="row end">
          <button type="button" className="secondary" onClick={onClose}>Cancelar</button>
          <button type="submit" disabled={saving}>{saving ? 'Enviando…' : 'Criar pedido'}</button>
        </div>
      </form>
    </Modal>
  );
}
