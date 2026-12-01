// Cliente HTTP minimo. Erros da API (RFC 7807) viram Error com mensagem legivel.
async function request(path, options = {}) {
  const res = await fetch(path, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
    body: options.body ? JSON.stringify(options.body) : undefined,
  });
  if (res.status === 204) return null;
  const text = await res.text();
  const data = text ? JSON.parse(text) : null;
  if (!res.ok) {
    let msg = (data && (data.detail || data.title)) || `Erro ${res.status}`;
    if (data && data.errors) msg += ': ' + Object.values(data.errors).join('; ');
    throw new Error(msg);
  }
  return data;
}

export const api = {
  products: {
    list: (search = '') => request(`/api/products${search ? `?search=${encodeURIComponent(search)}` : ''}`),
    create: (body) => request('/api/products', { method: 'POST', body }),
    update: (id, body) => request(`/api/products/${id}`, { method: 'PUT', body }),
    remove: (id) => request(`/api/products/${id}`, { method: 'DELETE' }),
  },
  inventory: {
    list: () => request('/api/inventory'),
    lowStock: () => request('/api/inventory/low-stock'),
    movements: (productId) => request(`/api/inventory/${productId}/movements`),
    entry: (productId, body) => request(`/api/inventory/${productId}/entries`, { method: 'POST', body }),
    exit: (productId, body) => request(`/api/inventory/${productId}/exits`, { method: 'POST', body }),
    setMin: (productId, minQuantity) =>
      request(`/api/inventory/${productId}/min-quantity`, { method: 'PUT', body: { minQuantity } }),
  },
  orders: {
    list: (status = '') => request(`/api/orders${status ? `?status=${status}` : ''}`),
    create: (body) => request('/api/orders', { method: 'POST', body }),
    setStatus: (id, status) => request(`/api/orders/${id}/status`, { method: 'PATCH', body: { status } }),
  },
};

export const money = (v) => Number(v).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
export const dateTime = (v) => (v ? new Date(v).toLocaleString('pt-BR') : '');
