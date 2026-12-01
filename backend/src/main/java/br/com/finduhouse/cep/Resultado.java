package br.com.finduhouse.cep;

public class Resultado extends Comunicado
{
    private static final long serialVersionUID = 1L;

    private boolean valido;
    private String  mensagem;
    private String  cep;
    private String  logradouro;
    private String  bairro;
    private String  cidade;
    private String  uf;

    public Resultado (boolean valido,
                      String  mensagem,
                      String  cep,
                      String  logradouro,
                      String  bairro,
                      String  cidade,
                      String  uf)
    {
        this.valido     = valido;
        this.mensagem   = mensagem;
        this.cep        = cep;
        this.logradouro = logradouro;
        this.bairro     = bairro;
        this.cidade     = cidade;
        this.uf         = uf;
    }

    // CEP que nao existe ou que esta mal formatado: so a mensagem interessa
    public static Resultado invalido (String mensagem)
    {
        return new Resultado (false, mensagem, null, null, null, null, null);
    }

    public boolean isValido ()
    {
        return this.valido;
    }

    public String getMensagem ()
    {
        return this.mensagem;
    }

    public String getCep ()
    {
        return this.cep;
    }

    public String getLogradouro ()
    {
        return this.logradouro;
    }

    public String getBairro ()
    {
        return this.bairro;
    }

    public String getCidade ()
    {
        return this.cidade;
    }

    public String getUf ()
    {
        return this.uf;
    }

    public String toString ()
    {
        if (!this.valido)
            return "INVALIDO - "+this.mensagem;

        return this.cep+" - "+this.logradouro+", "+this.bairro+", "+this.cidade+"/"+this.uf;
    }
}
