package br.uniceub.ecommerce.inventory.domain;

/** Tipos de movimento do historico de estoque. */
public enum MovementType {
    /** Entrada manual de mercadoria. */
    ENTRY,
    /** Saida manual (perda, venda direta, ajuste). */
    EXIT,
    /** Baixa feita pelo Order Service ao criar um pedido. */
    RESERVATION,
    /** Devolucao ao estoque (compensacao ou cancelamento de pedido). */
    RELEASE
}
