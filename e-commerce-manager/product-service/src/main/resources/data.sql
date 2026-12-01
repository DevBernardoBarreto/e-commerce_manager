-- Dados de demonstracao. ON CONFLICT torna o script idempotente entre reinicios.
INSERT INTO products (name, description, price, sku, active, created_at, updated_at) VALUES
 ('Camiseta Basica Preta', 'Camiseta 100% algodao, tamanho M', 49.90, 'CAM-001', true, now(), now()),
 ('Tenis Esportivo Runner', 'Tenis de corrida leve, numero 42', 299.90, 'TEN-001', true, now(), now()),
 ('Mochila Urbana 25L', 'Mochila impermeavel com porta-notebook', 189.00, 'MOC-001', true, now(), now()),
 ('Fone Bluetooth Pro', 'Fone sem fio com cancelamento de ruido', 349.90, 'FON-001', true, now(), now()),
 ('Garrafa Termica 750ml', 'Aco inox, mantem a temperatura por 12h', 79.90, 'GAR-001', true, now(), now()),
 ('Relogio Digital Sport', 'Resistente a agua, cronometro', 159.90, 'REL-001', true, now(), now()),
 ('Caneca Ceramica', 'Caneca 300ml branca', 24.90, 'CAN-001', false, now(), now())
ON CONFLICT (sku) DO NOTHING;
