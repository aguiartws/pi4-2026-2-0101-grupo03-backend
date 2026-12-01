package br.com.finduhouse.exception;

/**
 * O servidor de e-mail não conseguiu enviar a mensagem (fora do ar, provedor SMTP
 * indisponível ou pedido recusado).
 */
public class FalhaEnvioEmailException extends RuntimeException {

    public FalhaEnvioEmailException(String mensagem) {
        super(mensagem);
    }
}
