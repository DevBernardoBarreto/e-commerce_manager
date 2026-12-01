# E-Commerce Manager

Bernardo Barreto



Sistema de gestão de e-commerce em **microsserviços**: catálogo de produtos, controle de estoque e pedidos,
com API Gateway, frontend React, observabilidade (Prometheus + Grafana), contêineres (Docker Compose),
Kubernetes e CI no GitHub Actions.

> **Status de verificação:** o código foi escrito em um ambiente sem acesso à internet (sem Maven Central/npm),
> então **nada foi compilado nem executado ali**. Siga o [checklist de primeira execução](#checklist-de-primeira-execução)
> e corrija o que aparecer antes de apresentar. O `docker-compose.yml` e os manifestos Kubernetes tiveram a sintaxe validada;
> os 6 diagramas foram renderizados com sucesso.

## Arquitetura

![Arquitetura](docs/architecture/architecture.svg)

| Componente | Porta | Responsabilidade |
|---|---|---|
| Frontend (React + Vite, servido por Nginx) | 3000 | Dashboard, produtos, estoque e pedidos. O Nginx faz proxy de `/api` para o gateway |
| API Gateway (Spring Cloud Gateway) | 8080 | Roteia `/api/products`, `/api/inventory`, `/api/orders` |
| Product Service | 8081 | CRUD de produtos, SKU único (`productdb`) |
| Inventory Service | 8082 | Saldo, entradas/saídas, histórico, alerta de estoque baixo, reserva/liberação (`inventorydb`) |
| Order Service | 8083 | Pedidos, status, total, reserva de estoque com compensação (`orderdb`) |
| PostgreSQL 16 | 5432 (interno) | Um servidor, **um banco por serviço** |
| Prometheus | 9090 | Coleta `/actuator/prometheus` de todos os serviços |
| Grafana | 3001 | Dashboard "E-Commerce Manager - Visão geral" já provisionado |

**Stack:** Java 21, Spring Boot 3.4.1, Spring Cloud 2024.0.0 (gateway), PostgreSQL 16, React 18 + Vite.

### Decisões de arquitetura

- **Banco por serviço:** nenhum serviço lê o banco de outro. Não há chave estrangeira entre bancos; o estoque referencia o produto por `productId` e o pedido guarda um *snapshot* (nome, SKU, preço) do item.
- **REST síncrono:** o Order Service chama o Product Service (preço/ativo) e o Inventory Service (reserva). O preço **nunca** vem do cliente.
- **Saga com compensação:** o pedido é gravado como `PENDING`, o estoque é reservado de forma **atômica** (tudo ou nada) e o pedido vira `CONFIRMED`. Se o estoque for insuficiente → `FAILED` (HTTP 409). Se o Inventory ficar indisponível/timeout → o Order Service chama `release` (idempotente) e marca `FAILED` (HTTP 503). Ao cancelar um pedido confirmado, o estoque é devolvido; se a devolução falhar, o pedido **não** é cancelado.
- **Concorrência:** o Inventory usa lock pessimista (`SELECT … FOR UPDATE`) com ordem fixa de produtos (evita deadlock) e rejeita saldo negativo. `reserve`/`release` são idempotentes por pedido (referência `ORDER-<id>`).
- **Sem transação aberta durante chamadas HTTP** no Order Service (cada `save` é curto).
- **Fora do escopo:** Spring Security (sem autenticação) e RabbitMQ (melhoria futura).
- **Logs JSON estruturados:** `LOG_FORMAT=ecs` (suporte nativo do Spring Boot 3.4); o Compose e o Kubernetes já ativam.

### Diagramas UML

Fontes em `docs/diagrams/*.mmd` (Mermaid) e imagens em `docs/architecture/*.svg`.

| Diagrama | Arquivo |
|---|---|
| Arquitetura | [architecture.svg](docs/architecture/architecture.svg) |
| Componentes | [components.svg](docs/architecture/components.svg) |
| Sequência: criar pedido (com compensação) | [sequence-create-order.svg](docs/architecture/sequence-create-order.svg) |
| Sequência: cancelar pedido | [sequence-cancel-order.svg](docs/architecture/sequence-cancel-order.svg) |
| Classes | [classes.svg](docs/architecture/classes.svg) |
| Estados do pedido | [order-states.svg](docs/architecture/order-states.svg) |

![Sequência de criação de pedido](docs/architecture/sequence-create-order.svg)

## Pré-requisitos

- Docker e Docker Compose (obrigatório para rodar tudo)
- Java 21 e Maven (somente para rodar os testes fora do Docker)
- Node 22 (somente para rodar o frontend em modo dev)
- Minikube e kubectl (somente para a parte de Kubernetes)

## Executando com Docker Compose

```bash
cp .env.example .env        # edite as senhas
docker compose up -d --build
docker compose ps           # aguarde todos "healthy" (a 1a subida leva alguns minutos)
```

| O quê | URL |
|---|---|
| Aplicação | http://localhost:3000 |
| API (via gateway) | http://localhost:8080/api/products |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3001 (usuário/senha do `.env`) |

Os dados de demonstração (7 produtos e seus saldos, dois deles já com estoque baixo) são carregados na primeira subida.
Para recomeçar do zero: `docker compose down -v`.

> O script que cria os 3 bancos só roda quando o volume do Postgres é criado. Se o volume já existia de uma execução anterior e os bancos não foram criados, use `docker compose down -v`.

### Exemplos de API

```bash
# Produtos
curl http://localhost:8080/api/products
curl -X POST http://localhost:8080/api/products -H 'Content-Type: application/json' \
  -d '{"name":"Teclado","description":"Mecânico","price":199.90,"sku":"TEC-001","active":true}'

# Estoque
curl http://localhost:8080/api/inventory
curl http://localhost:8080/api/inventory/low-stock
curl -X POST http://localhost:8080/api/inventory/8/entries -H 'Content-Type: application/json' \
  -d '{"quantity":20,"reason":"Compra","sku":"TEC-001"}'
curl -X POST http://localhost:8080/api/inventory/1/exits -H 'Content-Type: application/json' -d '{"quantity":2,"reason":"Perda"}'
curl http://localhost:8080/api/inventory/1/movements

# Pedidos
curl -X POST http://localhost:8080/api/orders -H 'Content-Type: application/json' \
  -d '{"customerName":"Maria","customerEmail":"maria@email.com","items":[{"productId":1,"quantity":2},{"productId":2,"quantity":1}]}'
curl http://localhost:8080/api/orders?status=CONFIRMED
curl -X PATCH http://localhost:8080/api/orders/1/status -H 'Content-Type: application/json' -d '{"status":"SHIPPED"}'
```

Erros seguem o formato RFC 7807 (`ProblemDetail`): 400 validação, 404 não encontrado, 409 conflito (SKU duplicado, estoque insuficiente, transição inválida), 422 produto inativo, 503 serviço dependente indisponível.

### Cenários para demonstrar

1. **Estoque insuficiente:** peça 999 unidades de um produto → HTTP 409, o pedido aparece como *Falhou* com o motivo e o estoque não muda.
2. **Compensação:** `docker compose stop inventory-service` e crie um pedido → HTTP 503; suba de novo (`start`) e confira que nenhum estoque foi baixado.
3. **Cancelamento:** cancele um pedido *Confirmado* e veja no histórico do produto o movimento *Liberação*.
4. **Alerta:** faça uma saída que leve o saldo ao mínimo → o produto aparece no dashboard e no Grafana ("Produtos com estoque baixo").

## Testes

```bash
mvn test                        # na raiz: roda os 4 módulos Java
cd order-service && mvn test    # ou um módulo só
cd frontend && npm install && npm run build
```

- **Unitários (Mockito):** regras de produto, estoque (saldo negativo, reserva atômica, idempotência) e pedido (total, compensação, transições).
- **Integração (H2 + MockMvc):** API de cada serviço de ponta a ponta; no Order Service os clientes dos outros serviços são `@MockitoBean`.
- **Gateway:** verifica que as 3 rotas existem.

## Observabilidade

- Cada serviço expõe `/actuator/health/{liveness,readiness}` e `/actuator/prometheus` (tag `application`).
- Métricas de negócio: `orders_status_changes_total{status}` e `inventory_low_stock_items`.
- O Grafana carrega automaticamente o dashboard (requisições/s, latência p95, erros 5xx, heap, CPU, pedidos por status, estoque baixo) e o Prometheus tem alertas básicos (`infrastructure/prometheus/alerts.yml`).

## Kubernetes (Minikube)

```bash
minikube start --memory=6g --cpus=4
minikube addons enable metrics-server        # necessário para o HPA
eval $(minikube docker-env)                  # constrói as imagens dentro do Minikube
./scripts/build-images.sh
kubectl apply -k k8s
kubectl -n ecommerce get pods -w             # aguarde Running/Ready

minikube service frontend -n ecommerce       # aplicação (NodePort 30000)
minikube service grafana -n ecommerce        # Grafana  (NodePort 30001)
```

`k8s/` contém: namespace, ConfigMaps e Secrets (`01-config.yaml`; **troque as senhas**), PostgreSQL com PVC e script de criação dos bancos, Deployments + Services de todos os componentes, `startup/readiness/liveness probes`, requests/limits, `initContainers` que aguardam dependências, HPA (CPU 70 %) e Prometheus/Grafana com configuração provisionada.
Para remover: `kubectl delete -k k8s`.

## CI (GitHub Actions)

`.github/workflows/ci.yml` roda em **push** e **pull request**: `mvn verify` de cada serviço (matriz), build do frontend e build das imagens Docker via Compose.

## Estrutura

```
e-commerce-manager/
├── product-service/  inventory-service/  order-service/  api-gateway/   # Spring Boot
├── frontend/                       # React + Vite + Nginx
├── infrastructure/                 # postgres (init), prometheus, grafana
├── k8s/                            # manifestos Kubernetes
├── docs/                           # diagramas UML (.mmd + .svg)
├── scripts/build-images.sh
├── .github/workflows/ci.yml
├── docker-compose.yml  pom.xml (agregador)  .env.example
```

## Checklist de primeira execução

Como nada foi executado durante a escrita, siga esta ordem e mande a primeira mensagem de erro que aparecer:

1. `mvn test` na raiz (resolve dependências e roda todos os testes).
2. `cd frontend && npm install && npm run build`.
3. `cp .env.example .env && docker compose up -d --build` e `docker compose ps` (todos *healthy*).
4. Abra http://localhost:3000, faça um pedido e confira o Grafana.
5. (Opcional) Kubernetes, conforme a seção acima.

## Limitações e melhorias futuras

- Sem autenticação/autorização (Spring Security fora do escopo).
- Comunicação síncrona; **RabbitMQ** (eventos de pedido/estoque) seria o próximo passo para desacoplar e dar resiliência.
- `ddl-auto: update` e `data.sql` facilitam o estudo; em produção use migrações (Flyway/Liquibase).
- Sem circuit breaker/retry (Resilience4j) nas chamadas entre serviços.
- Um único PostgreSQL (bancos separados, mas mesmo servidor) é uma simplificação.
