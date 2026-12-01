package br.com.finduhouse.email;

// Enviado quando o servidor de CEP esta no ar, mas nao consegue
// consultar o endereco (ex.: servico externo fora do ar)
public class ComunicadoDeIndisponibilidade extends Comunicado
{
    private static final long serialVersionUID = 1L;

    private String mensagem;

    public ComunicadoDeIndisponibilidade (String mensagem)
    {
        this.mensagem = mensagem;
    }

    public String getMensagem ()
    {
        return this.mensagem;
    }

    public String toString ()
    {
        return (""+this.mensagem);
    }
}
