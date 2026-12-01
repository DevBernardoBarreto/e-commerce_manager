import React from 'react';
import { NavLink, Navigate, Route, Routes } from 'react-router-dom';
import Dashboard from './pages/Dashboard.jsx';
import Products from './pages/Products.jsx';
import Inventory from './pages/Inventory.jsx';
import Orders from './pages/Orders.jsx';

export default function App() {
  return (
    <div className="layout">
      <aside className="sidebar">
        <h1>E-Commerce<br />Manager</h1>
        <nav>
          <NavLink to="/" end>Dashboard</NavLink>
          <NavLink to="/products">Produtos</NavLink>
          <NavLink to="/inventory">Estoque</NavLink>
          <NavLink to="/orders">Pedidos</NavLink>
        </nav>
      </aside>
      <main className="content">
        <Routes>
          <Route path="/" element={<Dashboard />} />
          <Route path="/products" element={<Products />} />
          <Route path="/inventory" element={<Inventory />} />
          <Route path="/orders" element={<Orders />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
    </div>
  );
}
