package br.com.finduhouse.email;

// Le a configuracao do provedor SMTP das variaveis de ambiente
public class ConfigSmtp
{
    public static String valor (String nome, String padrao)
    {
        String ret = System.getenv (nome);

        if (ret==null || ret.trim().isEmpty())
            return padrao;

        return ret.trim();
    }

    public static String limpa (String texto)
    {
        return texto==null ? "" : texto.trim();
    }
}
