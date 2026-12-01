package br.com.finduhouse.service;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import br.com.finduhouse.email.Comunicado;
import br.com.finduhouse.email.ComunicadoDeDesligamento;
import br.com.finduhouse.email.ComunicadoDeIndisponibilidade;
import br.com.finduhouse.email.Parceiro;
import br.com.finduhouse.email.PedidoDeEmail;
import br.com.finduhouse.email.PedidoParaSair;
import br.com.finduhouse.email.Resultado;
import br.com.finduhouse.exception.FalhaEnvioEmailException;

/**
 * Cliente do servidor de e-mail (pasta servidor-email).
 * Fala o protocolo de Comunicados: envia um PedidoDeEmail e recebe um Resultado
 * (e-mail enviado ou recusado) ou um ComunicadoDeIndisponibilidade.
 */
@Service
public class EmailService {

    private static final int TIMEOUT_MS = 15000;

    @Value("${email.servidor.host:localhost}")
    private String host;

    @Value("${email.servidor.porta:5001}")
    private int porta;

    /**
     * Envia um e-mail de texto. Se o servidor de e-mail não conseguir enviar,
     * lança {@link FalhaEnvioEmailException}.
     */
    public void enviar(String de, String para, String assunto, String corpo) {
        Comunicado resposta = enviarAoServidorDeEmail(new PedidoDeEmail(de, para, assunto, corpo));

        if (resposta instanceof Resultado resultado) {
            if (!resultado.isEnviado()) {
                throw new FalhaEnvioEmailException(resultado.getMensagem());
            }
            return;
        }

        if (resposta instanceof ComunicadoDeIndisponibilidade indisponibilidade) {
            throw new FalhaEnvioEmailException(indisponibilidade.getMensagem());
        }

        if (resposta instanceof ComunicadoDeDesligamento) {
            throw new FalhaEnvioEmailException("Servidor de e-mail indisponível.");
        }

        throw new FalhaEnvioEmailException("O servidor de e-mail enviou uma resposta inesperada.");
    }

    // ===== envia DOIS e-mails (interesse na vaga) =====
    public void enviarDoisEmails(
            String emailEstudante, String nomeEstudante, String telefoneEstudante,
            String emailProprietario, String nomeProprietario, String telefoneProprietario,
            String tituloVaga) {

        // E-mail 1: para o ESTUDANTE (com dados do PROPRIETÁRIO)
        enviar(null, emailEstudante,
                "Interesse registrado na vaga: " + tituloVaga,
                "Olá " + nomeEstudante + ",\n\n" +
                "Seu interesse na vaga \"" + tituloVaga + "\" foi registrado.\n\n" +
                "Dados do proprietário:\n" +
                "  Nome: " + nomeProprietario + "\n" +
                "  E-mail: " + emailProprietario + "\n" +
                "  WhatsApp: https://wa.me/" + telefoneProprietario + "\n\n" +
                "Atenciosamente,\nFindUHouse");

        // E-mail 2: para o PROPRIETÁRIO (com dados do ESTUDANTE)
        enviar(null, emailProprietario,
                "Novo interesse na sua vaga: " + tituloVaga,
                "Olá " + nomeProprietario + ",\n\n" +
                "O estudante " + nomeEstudante + " demonstrou interesse na sua vaga \"" +
                tituloVaga + "\".\n\n" +
                "Dados do estudante:\n" +
                "  Nome: " + nomeEstudante + "\n" +
                "  E-mail: " + emailEstudante + "\n" +
                "  WhatsApp: https://wa.me/" + telefoneEstudante + "\n\n" +
                "Atenciosamente,\nFindUHouse");
    }

    private Comunicado enviarAoServidorDeEmail(PedidoDeEmail pedido) {
        Socket conexao = new Socket();
        Parceiro servidor = null;

        try {
            conexao.connect(new InetSocketAddress(host, porta), TIMEOUT_MS);
            conexao.setSoTimeout(TIMEOUT_MS);

            // Mesma ordem do servidor: primeiro o transmissor, depois o receptor
            ObjectOutputStream transmissor = new ObjectOutputStream(conexao.getOutputStream());
            ObjectInputStream receptor = new ObjectInputStream(conexao.getInputStream());

            servidor = new Parceiro(conexao, receptor, transmissor);

            servidor.receba(pedido);
            Comunicado resposta = servidor.envie();

            servidor.receba(new PedidoParaSair());

            return resposta;

        } catch (Exception erro) {
            throw new FalhaEnvioEmailException("Servidor de e-mail indisponível.");

        } finally {
            try {
                if (servidor != null) {
                    servidor.adeus();
                } else {
                    conexao.close();
                }
            } catch (Exception falha) {
                // só tentando fechar a conexão antes de acabar
            }
        }
    }
}
