import React, { useState } from 'react';
import { api, money } from '../api.js';
import { useLoad } from '../hooks.js';
import { Alert, Modal } from '../components/ui.jsx';

const EMPTY = { name: '', description: '', price: '', sku: '', active: true };

export default function Products() {
  const [search, setSearch] = useState('');
  const [editing, setEditing] = useState(null); // null | produto | EMPTY
  const [form, setForm] = useState(EMPTY);
  const [formError, setFormError] = useState('');
  const [notice, setNotice] = useState('');
  const { data, error, loading, reload } = useLoad(() => api.products.list(search), [search]);

  const open = (p) => {
    setEditing(p);
    setForm(p.id ? { name: p.name, description: p.description || '', price: p.price, sku: p.sku, active: p.active } : EMPTY);
    setFormError('');
  };

  const save = async (e) => {
    e.preventDefault();
    const body = { ...form, price: Number(form.price) };
    try {
      if (editing.id) await api.products.update(editing.id, body);
      else await api.products.create(body);
      setEditing(null);
      setNotice('Produto salvo.');
      reload();
    } catch (err) {
      setFormError(err.message);
    }
  };

  const remove = async (p) => {
    if (!window.confirm(`Excluir "${p.name}"?`)) return;
    try {
      await api.products.remove(p.id);
      setNotice('Produto excluído.');
      reload();
    } catch (err) {
      setNotice(err.message);
    }
  };

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value });

  return (
    <>
      <div className="row between">
        <h2>Produtos</h2>
        <button onClick={() => open(EMPTY)}>Novo produto</button>
      </div>
      <input className="search" placeholder="Buscar por nome…" value={search} onChange={(e) => setSearch(e.target.value)} />
      <Alert kind="info" onClose={() => setNotice('')}>{notice}</Alert>
      <Alert>{error}</Alert>

      <section className="card">
        {loading && !data ? <p>Carregando…</p> : (
          <table>
            <thead><tr><th>ID</th><th>Nome</th><th>SKU</th><th>Preço</th><th>Ativo</th><th></th></tr></thead>
            <tbody>
              {(data || []).map((p) => (
                <tr key={p.id}>
                  <td>{p.id}</td><td>{p.name}<div className="muted small">{p.description}</div></td>
                  <td>{p.sku}</td><td>{money(p.price)}</td><td>{p.active ? 'Sim' : 'Não'}</td>
                  <td className="actions">
                    <button className="secondary" onClick={() => open(p)}>Editar</button>
                    <button className="danger-btn" onClick={() => remove(p)}>Excluir</button>
                  </td>
                </tr>
              ))}
              {data && data.length === 0 && <tr><td colSpan="6" className="muted">Nenhum produto encontrado.</td></tr>}
            </tbody>
          </table>
        )}
      </section>

      {editing && (
        <Modal title={editing.id ? 'Editar produto' : 'Novo produto'} onClose={() => setEditing(null)}>
          <form onSubmit={save} className="form">
            <Alert>{formError}</Alert>
            <label>Nome<input required maxLength="150" value={form.name} onChange={set('name')} /></label>
            <label>Descrição<textarea maxLength="1000" value={form.description} onChange={set('description')} /></label>
            <div className="row">
              <label>Preço (R$)<input required type="number" min="0.01" step="0.01" value={form.price} onChange={set('price')} /></label>
              <label>SKU<input required maxLength="50" value={form.sku} onChange={set('sku')} /></label>
            </div>
            <label className="check"><input type="checkbox" checked={form.active} onChange={set('active')} /> Ativo (disponível para venda)</label>
            <div className="row end">
              <button type="button" className="secondary" onClick={() => setEditing(null)}>Cancelar</button>
              <button type="submit">Salvar</button>
            </div>
          </form>
        </Modal>
      )}
    </>
  );
}
