package br.com.finduhouse.email;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

// Faz o trabalho de verdade do servidor de e-mail: valida o PedidoDeEmail e
// o entrega a um provedor SMTP (ex.: smtp.gmail.com:587), falando SMTP puro
// por socket (sem bibliotecas externas, como o resto do servidor).
//
// Configuracao por variaveis de ambiente:
//   SMTP_HOST      (padrao smtp.gmail.com)
//   SMTP_PORTA     (padrao 587)
//   SMTP_USUARIO   (vazio = sem autenticacao)
//   SMTP_SENHA
//   SMTP_SEGURANCA (starttls | ssl | nenhuma; padrao starttls)
//   SMTP_REMETENTE (usado quando o pedido nao traz remetente)
//
// Nunca lanca excecao: sempre devolve um Resultado ou um
// ComunicadoDeIndisponibilidade, que a supervisora envia ao cliente.
public class EnviadoraDeEmail
{
    public static final String REMETENTE_PADRAO = "nao-responda@finduhouse.com";

    private static final int TIMEOUT_MS = 10000;

    private static final Pattern EMAIL =
            Pattern.compile ("^[^@\\s<>,;]+@[^@\\s<>,;]+\\.[^@\\s<>,;]+$");

    // resposta SMTP que nao era a esperada
    private static class ErroSmtp extends Exception
    {
        private final int codigo;

        ErroSmtp (int codigo, String mensagem)
        {
            super (mensagem);
            this.codigo = codigo;
        }

        int getCodigo ()
        {
            return this.codigo;
        }
    }

    public static Comunicado enviar (PedidoDeEmail pedido)
    {
        if (pedido==null)
            return Resultado.falha ("Pedido ausente");

        String para    = ConfigSmtp.limpa (pedido.getPara());
        String assunto = pedido.getAssunto()==null ? "" : pedido.getAssunto().trim();
        String corpo   = pedido.getCorpo()==null   ? "" : pedido.getCorpo();
        String de      = ConfigSmtp.limpa (pedido.getDe());

        if (de.isEmpty())
            de = ConfigSmtp.valor ("SMTP_REMETENTE", EnviadoraDeEmail.REMETENTE_PADRAO);

        if (para.isEmpty() || !EMAIL.matcher(para).matches())
            return Resultado.falha ("Destinatário inválido");

        if (!EMAIL.matcher(de).matches())
            return Resultado.falha ("Remetente inválido");

        // evita injecao de cabecalhos (quebra de linha no assunto)
        if (assunto.isEmpty() || assunto.contains("\r") || assunto.contains("\n"))
            return Resultado.falha ("Assunto inválido");

        if (corpo.trim().isEmpty())
            return Resultado.falha ("Mensagem vazia");

        try
        {
            EnviadoraDeEmail.entregar (de, para, assunto, corpo);
            return Resultado.ok ("E-mail enviado para "+para);
        }
        catch (ErroSmtp erro)
        {
            // 5xx no RCPT/MAIL: o provedor recusou este endereco
            if (erro.getCodigo()>=500 && erro.getCodigo()<600 && erro.getCodigo()!=535)
                return Resultado.falha ("E-mail recusado pelo provedor: "+erro.getMessage());

            return new ComunicadoDeIndisponibilidade ("Serviço de e-mail indisponível.");
        }
        catch (Exception erro)
        {
            return new ComunicadoDeIndisponibilidade ("Serviço de e-mail indisponível.");
        }
    }

    private static void entregar (String de, String para, String assunto, String corpo)
    throws Exception
    {
        String host      = ConfigSmtp.valor ("SMTP_HOST", "smtp.gmail.com");
        int    porta     = Integer.parseInt (ConfigSmtp.valor ("SMTP_PORTA", "587"));
        String usuario   = ConfigSmtp.valor ("SMTP_USUARIO", "");
        String senha     = ConfigSmtp.valor ("SMTP_SENHA", "");
        String seguranca = ConfigSmtp.valor ("SMTP_SEGURANCA", "starttls").toLowerCase();

        Socket socket = new Socket ();
        socket.connect (new InetSocketAddress (host, porta), TIMEOUT_MS);
        socket.setSoTimeout (TIMEOUT_MS);

        try
        {
            if (seguranca.equals("ssl"))
                socket = EnviadoraDeEmail.tornarSeguro (socket, host, porta);

            BufferedReader leitor = EnviadoraDeEmail.leitor (socket);
            BufferedWriter escritor = EnviadoraDeEmail.escritor (socket);

            EnviadoraDeEmail.esperar (leitor, 220);

            EnviadoraDeEmail.comando (escritor, leitor, "EHLO finduhouse", 250);

            if (seguranca.equals("starttls"))
            {
                EnviadoraDeEmail.comando (escritor, leitor, "STARTTLS", 220);
                socket   = EnviadoraDeEmail.tornarSeguro (socket, host, porta);
                leitor   = EnviadoraDeEmail.leitor (socket);
                escritor = EnviadoraDeEmail.escritor (socket);
                EnviadoraDeEmail.comando (escritor, leitor, "EHLO finduhouse", 250);
            }

            if (!usuario.isEmpty())
            {
                Base64.Encoder b64 = Base64.getEncoder();
                EnviadoraDeEmail.comando (escritor, leitor, "AUTH LOGIN", 334);
                EnviadoraDeEmail.comando (escritor, leitor,
                    b64.encodeToString(usuario.getBytes(StandardCharsets.UTF_8)), 334);
                EnviadoraDeEmail.comando (escritor, leitor,
                    b64.encodeToString(senha.getBytes(StandardCharsets.UTF_8)), 235);
            }

            // com autenticacao, o envelope deve ser a conta autenticada (exigencia do Gmail)
            String envelope = usuario.contains("@") ? usuario : de;

            EnviadoraDeEmail.comando (escritor, leitor, "MAIL FROM:<"+envelope+">", 250);
            EnviadoraDeEmail.comando (escritor, leitor, "RCPT TO:<"+para+">", 250, 251);
            EnviadoraDeEmail.comando (escritor, leitor, "DATA", 354);

            // corpo e assunto em base64/UTF-8: preserva acentos e dispensa dot-stuffing
            String mensagem =
                "From: "+de+"\r\n"+
                "To: "+para+"\r\n"+
                "Subject: =?UTF-8?B?"+
                    Base64.getEncoder().encodeToString(assunto.getBytes(StandardCharsets.UTF_8))+"?=\r\n"+
                "Date: "+DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now())+"\r\n"+
                "Message-ID: <"+UUID.randomUUID()+"@finduhouse>\r\n"+
                "MIME-Version: 1.0\r\n"+
                "Content-Type: text/plain; charset=UTF-8\r\n"+
                "Content-Transfer-Encoding: base64\r\n"+
                "\r\n"+
                Base64.getMimeEncoder(76, "\r\n".getBytes()).encodeToString(corpo.getBytes(StandardCharsets.UTF_8))+
                "\r\n.";

            EnviadoraDeEmail.comando (escritor, leitor, mensagem, 250);

            try
            {
                EnviadoraDeEmail.comando (escritor, leitor, "QUIT", 221);
            }
            catch (Exception ignorada)
            {} // o e-mail ja foi aceito; falhar no QUIT nao importa
        }
        finally
        {
            try
            {
                socket.close ();
            }
            catch (Exception falha)
            {} // so tentando fechar antes de acabar
        }
    }

    private static Socket tornarSeguro (Socket socket, String host, int porta)
    throws IOException
    {
        SSLSocket seguro = (SSLSocket)((SSLSocketFactory)SSLSocketFactory.getDefault())
                           .createSocket (socket, host, porta, true);
        seguro.setSoTimeout (TIMEOUT_MS);
        seguro.startHandshake ();
        return seguro;
    }

    private static BufferedReader leitor (Socket socket) throws IOException
    {
        return new BufferedReader (
               new InputStreamReader (socket.getInputStream(), StandardCharsets.UTF_8));
    }

    private static BufferedWriter escritor (Socket socket) throws IOException
    {
        return new BufferedWriter (
               new OutputStreamWriter (socket.getOutputStream(), StandardCharsets.UTF_8));
    }

    private static void comando (BufferedWriter escritor, BufferedReader leitor,
                                 String linha, int... esperados)
    throws Exception
    {
        escritor.write (linha+"\r\n");
        escritor.flush ();
        EnviadoraDeEmail.esperar (leitor, esperados);
    }

    // Le a resposta SMTP (que pode ter varias linhas "250-...") e confere o codigo
    private static void esperar (BufferedReader leitor, int... esperados)
    throws Exception
    {
        String linha;
        do
        {
            linha = leitor.readLine ();

            if (linha==null || linha.length()<3)
                throw new ErroSmtp (0, "Conexão encerrada pelo servidor SMTP");
        }
        while (linha.length()>3 && linha.charAt(3)=='-');

        int codigo;
        try
        {
            codigo = Integer.parseInt (linha.substring(0,3));
        }
        catch (NumberFormatException erro)
        {
            throw new ErroSmtp (0, "Resposta SMTP inválida");
        }

        for (int esperado:esperados)
            if (codigo==esperado)
                return;

        throw new ErroSmtp (codigo, linha);
    }
}
