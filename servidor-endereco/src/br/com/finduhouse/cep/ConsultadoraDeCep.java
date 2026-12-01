package br.com.finduhouse.cep;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ConsultadoraDeCep
{
    public static final String URL_PADRAO = "https://viacep.com.br/ws/";

    private static final Pattern CEP_COM_HIFEN = Pattern.compile ("^\\d{5}-\\d{3}$");
    private static final Pattern CEP_SEM_HIFEN = Pattern.compile ("^\\d{8}$");

    private static HttpClient http =
                   HttpClient.newBuilder()
                   .connectTimeout(Duration.ofSeconds(5))
                   .build();

    // Valida o formato do CEP e, se estiver certo, busca o endereco no ViaCEP.
    // Nunca lanca excecao: sempre devolve um Resultado ou um
    // ComunicadoDeIndisponibilidade, que a supervisora envia ao cliente.
    public static Comunicado consultar (String entrada)
    {
        if (entrada==null || entrada.trim().isEmpty())
            return Resultado.invalido ("CEP vazio");

        String cep = entrada.trim();

        if (!CEP_COM_HIFEN.matcher(cep).matches() &&
            !CEP_SEM_HIFEN.matcher(cep).matches())
            return Resultado.invalido ("Formato inválido. Use 12345-678 ou 12345678");

        String digitos = cep.replace ("-", "");

        if (digitos.equals("00000000"))
            return Resultado.invalido ("CEP 00000-000 não existe");

        try
        {
            String base = System.getenv ("VIACEP_URL");
            if (base==null || base.isEmpty())
                base = ConsultadoraDeCep.URL_PADRAO;
            if (!base.endsWith("/"))
                base = base+"/";

            HttpRequest pedido =
            HttpRequest.newBuilder()
            .uri(URI.create(base+digitos+"/json/"))
            .timeout(Duration.ofSeconds(5))
            .GET()
            .build();

            HttpResponse<String> resposta =
            ConsultadoraDeCep.http.send (pedido, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (resposta.statusCode() != 200)
                return new ComunicadoDeIndisponibilidade ("Serviço de endereços indisponível.");

            String json = resposta.body();

            // o ViaCEP responde 200 com {"erro": ...} quando o CEP nao existe
            if (json.contains("\"erro\""))
                return Resultado.invalido ("CEP não encontrado");

            return new Resultado (true,
                                  "CEP válido",
                                  ConsultadoraDeCep.campo (json, "cep"),
                                  ConsultadoraDeCep.campo (json, "logradouro"),
                                  ConsultadoraDeCep.campo (json, "bairro"),
                                  ConsultadoraDeCep.campo (json, "localidade"),
                                  ConsultadoraDeCep.campo (json, "uf"));
        }
        catch (InterruptedException erro)
        {
            Thread.currentThread().interrupt();
            return new ComunicadoDeIndisponibilidade ("Consulta interrompida.");
        }
        catch (Exception erro)
        {
            return new ComunicadoDeIndisponibilidade ("Serviço de endereços indisponível.");
        }
    }

    // O JSON do ViaCEP e plano (so strings), entao basta achar "nome": "valor"
    private static String campo (String json, String nome)
    {
        Matcher achador =
        Pattern.compile("\"" + nome + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json);

        if (!achador.find())
            return "";

        return ConsultadoraDeCep.desescapar (achador.group(1));
    }

    // Desfaz os escapes do JSON (acentos escapados com barra-u e aspas), porque o ViaCEP pode mandar assim
    private static String desescapar (String texto)
    {
        StringBuilder ret = new StringBuilder ();

        for (int i=0; i<texto.length(); i++)
        {
            char c = texto.charAt(i);

            if (c=='\\' && i+1<texto.length())
            {
                char proximo = texto.charAt(++i);

                if (proximo=='u' && i+4<texto.length())
                {
                    ret.append ((char)Integer.parseInt(texto.substring(i+1,i+5),16));
                    i += 4;
                }
                else
                    ret.append (proximo);
            }
            else
                ret.append (c);
        }

        return ret.toString();
    }
}
