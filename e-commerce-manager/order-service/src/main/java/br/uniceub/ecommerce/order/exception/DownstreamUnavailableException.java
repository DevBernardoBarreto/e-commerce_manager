package br.uniceub.ecommerce.order.exception;

/** Falha de comunicacao (timeout, conexao recusada, 5xx) com outro microsservico. */
public class DownstreamUnavailableException extends RuntimeException {
    public DownstreamUnavailableException(String service, Throwable cause) {
        super("Servico " + service + " indisponivel no momento", cause);
    }
}
