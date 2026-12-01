package br.com.finduhouse.email;

public class Resultado extends Comunicado
{
    private static final long serialVersionUID = 1L;

    private boolean enviado;
    private String  mensagem;

    public Resultado (boolean enviado, String mensagem)
    {
        this.enviado  = enviado;
        this.mensagem = mensagem;
    }

    // E-mail aceito pelo provedor SMTP
    public static Resultado ok (String mensagem)
    {
        return new Resultado (true, mensagem);
    }

    // Pedido invalido ou recusado (destinatario mal formatado, assunto vazio etc.)
    public static Resultado falha (String mensagem)
    {
        return new Resultado (false, mensagem);
    }

    public boolean isEnviado ()
    {
        return this.enviado;
    }

    public String getMensagem ()
    {
        return this.mensagem;
    }

    public String toString ()
    {
        if (!this.enviado)
            return "NAO ENVIADO - "+this.mensagem;

        return "ENVIADO - "+this.mensagem;
    }
}
