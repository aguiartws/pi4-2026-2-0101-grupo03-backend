package br.com.finduhouse.cep;

public class PedidoDeCep extends Comunicado
{
    private static final long serialVersionUID = 1L;

    private String cep;

    public PedidoDeCep (String cep)
    {
        this.cep = cep;
    }

    public String getCep ()
    {
        return this.cep;
    }

    public String toString ()
    {
        return (""+this.cep);
    }
}
