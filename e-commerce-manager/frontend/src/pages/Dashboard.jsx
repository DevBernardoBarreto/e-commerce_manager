import React from 'react';
import { api, dateTime, money } from '../api.js';
import { useLoad } from '../hooks.js';
import { Alert, Badge, Stat } from '../components/ui.jsx';

export default function Dashboard() {
  const { data, error, loading } = useLoad(async () => {
    const [products, inventory, orders] = await Promise.all([api.products.list(), api.inventory.list(), api.orders.list()]);
    return { products, inventory, orders };
  });

  if (loading && !data) return <p>Carregando…</p>;
  if (error && !data) return <Alert>{error}</Alert>;

  const { products, inventory, orders } = data;
  const names = Object.fromEntries(products.map((p) => [p.id, p.name]));
  const low = inventory.filter((i) => i.lowStock);
  const revenue = orders
    .filter((o) => ['CONFIRMED', 'SHIPPED', 'DELIVERED'].includes(o.status))
    .reduce((sum, o) => sum + Number(o.total), 0);
  const open = orders.filter((o) => ['CONFIRMED', 'SHIPPED'].includes(o.status)).length;

  return (
    <>
      <h2>Dashboard</h2>
      <div className="grid stats">
        <Stat title="Produtos ativos" value={products.filter((p) => p.active).length} />
        <Stat title="Estoque baixo" value={low.length} tone={low.length ? 'warn' : ''} />
        <Stat title="Pedidos em andamento" value={open} />
        <Stat title="Receita (pedidos válidos)" value={money(revenue)} />
      </div>

      <div className="grid two">
        <section className="card">
          <h3>Alertas de estoque baixo</h3>
          {low.length === 0 ? (
            <p className="muted">Nenhum produto abaixo do mínimo.</p>
          ) : (
            <table>
              <thead><tr><th>Produto</th><th>Saldo</th><th>Mínimo</th></tr></thead>
              <tbody>
                {low.map((i) => (
                  <tr key={i.productId}>
                    <td>{names[i.productId] || `#${i.productId}`}</td>
                    <td className="danger">{i.quantity}</td>
                    <td>{i.minQuantity}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>

        <section className="card">
          <h3>Últimos pedidos</h3>
          {orders.length === 0 ? (
            <p className="muted">Nenhum pedido ainda.</p>
          ) : (
            <table>
              <thead><tr><th>#</th><th>Cliente</th><th>Total</th><th>Status</th><th>Data</th></tr></thead>
              <tbody>
                {orders.slice(0, 5).map((o) => (
                  <tr key={o.id}>
                    <td>{o.id}</td><td>{o.customerName}</td><td>{money(o.total)}</td>
                    <td><Badge value={o.status} /></td><td>{dateTime(o.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>
      </div>
    </>
  );
}
