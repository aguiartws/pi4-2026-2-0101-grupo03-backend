package br.com.finduhouse.email;

import java.net.*;
import java.io.*;

// Cliente de console, so para testar o servidor de e-mail na mao.
// Em producao, quem conversa com o servidor e o EmailService do backend.
public class Cliente
{
    public static final String HOST_PADRAO  = "localhost";
    public static final int    PORTA_PADRAO = 5001;

    public static void main (String[] args)
    {
        if (args.length>2)
        {
            System.err.println ("Uso esperado: java Cliente [HOST [PORTA]]\n");
            return;
        }

        Socket conexao=null;
        try
        {
            String host = Cliente.HOST_PADRAO;
            int    porta= Cliente.PORTA_PADRAO;

            if (args.length>0)
                host = args[0];

            if (args.length==2)
                porta = Integer.parseInt(args[1]);

            conexao = new Socket (host, porta);
        }
        catch (Exception erro)
        {
            System.err.println ("Indique o servidor e a porta corretos!\n");
            return;
        }

        ObjectOutputStream transmissor=null;
        try
        {
            transmissor =
            new ObjectOutputStream(
            conexao.getOutputStream());
        }
        catch (Exception erro)
        {
            System.err.println ("Indique o servidor e a porta corretos!\n");
            return;
        }

        ObjectInputStream receptor=null;
        try
        {
            receptor =
            new ObjectInputStream(
            conexao.getInputStream());
        }
        catch (Exception erro)
        {
            System.err.println ("Indique o servidor e a porta corretos!\n");
            return;
        }

        Parceiro servidor=null;
        try
        {
            servidor =
            new Parceiro (conexao, receptor, transmissor);
        }
        catch (Exception erro)
        {
            System.err.println ("Indique o servidor e a porta corretos!\n");
            return;
        }

        TratadoraDeComunicadoDeDesligamento tratadoraDeComunicadoDeDesligamento = null;
        try
        {
            tratadoraDeComunicadoDeDesligamento = new TratadoraDeComunicadoDeDesligamento (servidor);
        }
        catch (Exception erro)
        {} // sei que servidor foi instanciado

        tratadoraDeComunicadoDeDesligamento.start();

        String opcao=null;
        do
        {
            System.out.print ("Enviar e-mail de teste ([E]nviar, [T]erminar)? ");

            opcao = Teclado.getUmString();

            if (opcao==null || opcao.trim().equalsIgnoreCase("T"))
                break;

            if (!opcao.trim().equalsIgnoreCase("E"))
            {
                System.err.println ("Opcao invalida!\n");
                continue;
            }

            try
            {
                System.out.print ("Para? ");
                String para = Teclado.getUmString();

                System.out.print ("Assunto? ");
                String assunto = Teclado.getUmString();

                System.out.print ("Mensagem? ");
                String corpo = Teclado.getUmString();

                // remetente em branco: o servidor usa o padrao (SMTP_REMETENTE)
                servidor.receba (new PedidoDeEmail (null, para, assunto, corpo));

                Comunicado comunicado = null;
                do
                {
                    comunicado = (Comunicado)servidor.espie ();
                }
                while (!(comunicado instanceof Resultado) &&
                       !(comunicado instanceof ComunicadoDeIndisponibilidade));

                comunicado = (Comunicado)servidor.envie ();

                if (comunicado instanceof Resultado)
                    System.out.println ("Resultado: "+comunicado+"\n");
                else
                    System.err.println ("Erro: "+comunicado+"\n");
            }
            catch (Exception erro)
            {
                System.err.println ("Erro de comunicacao com o servidor;");
                System.err.println ("Tente novamente!");
                System.err.println ("Caso o erro persista, termine o programa");
                System.err.println ("e volte a tentar mais tarde!\n");
            }
        }
        while (true);

        try
        {
            servidor.receba (new PedidoParaSair ());
        }
        catch (Exception erro)
        {}

        System.out.println ("Obrigado por usar este programa!");
        System.exit(0);
    }
}
