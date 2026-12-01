package br.com.finduhouse.email;

public class PedidoDeEmail extends Comunicado
{
    private static final long serialVersionUID = 1L;

    private String de;
    private String para;
    private String assunto;
    private String corpo;

    public PedidoDeEmail (String de, String para, String assunto, String corpo)
    {
        this.de      = de;
        this.para    = para;
        this.assunto = assunto;
        this.corpo   = corpo;
    }

    public String getDe ()
    {
        return this.de;
    }

    public String getPara ()
    {
        return this.para;
    }

    public String getAssunto ()
    {
        return this.assunto;
    }

    public String getCorpo ()
    {
        return this.corpo;
    }

    public String toString ()
    {
        return (this.de+" -> "+this.para+" | "+this.assunto);
    }
}
