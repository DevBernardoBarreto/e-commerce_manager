#!/bin/bash
# Constroi as imagens usadas pelos manifestos Kubernetes (ecommerce/<servico>:1.0.0).
# No Minikube, rode antes:  eval $(minikube docker-env)
set -euo pipefail
cd "$(dirname "$0")/.."
for svc in product-service inventory-service order-service api-gateway frontend; do
  docker build -t "ecommerce/${svc}:1.0.0" "./${svc}"
done
