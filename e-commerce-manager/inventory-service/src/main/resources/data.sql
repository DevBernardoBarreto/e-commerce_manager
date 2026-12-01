-- Dados de demonstracao alinhados aos ids/SKUs semeados no product-service (ids 1 a 7).
-- ON CONFLICT torna o script idempotente entre reinicios.
INSERT INTO stock_items (product_id, sku, quantity, min_quantity, updated_at) VALUES
 (1, 'CAM-001', 50, 10, now()),
 (2, 'TEN-001', 20, 5, now()),
 (3, 'MOC-001', 3, 5, now()),
 (4, 'FON-001', 15, 5, now()),
 (5, 'GAR-001', 40, 10, now()),
 (6, 'REL-001', 5, 5, now()),
 (7, 'CAN-001', 0, 5, now())
ON CONFLICT (product_id) DO NOTHING;

-- Movimento inicial no historico (apenas uma vez).
INSERT INTO stock_movements (product_id, movement_type, quantity, balance_after, reason, reference, created_at)
SELECT s.product_id, 'ENTRY', s.quantity, s.quantity, 'Carga inicial', 'SEED', now()
FROM stock_items s
WHERE s.quantity > 0
  AND NOT EXISTS (SELECT 1 FROM stock_movements m WHERE m.reference = 'SEED');
