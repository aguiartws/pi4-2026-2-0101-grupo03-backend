package br.com.finduhouse.service;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import br.com.finduhouse.cep.Comunicado;
import br.com.finduhouse.cep.ComunicadoDeDesligamento;
import br.com.finduhouse.cep.ComunicadoDeIndisponibilidade;
import br.com.finduhouse.cep.Parceiro;
import br.com.finduhouse.cep.PedidoDeCep;
import br.com.finduhouse.cep.PedidoParaSair;
import br.com.finduhouse.cep.Resultado;
import br.com.finduhouse.dto.CepDtos;

/**
 * Cliente do servidor de CEP (pasta servidor-endereco).
 * Fala o protocolo de Comunicados: envia um PedidoDeCep e recebe um Resultado
 * (CEP válido ou inválido) ou um ComunicadoDeIndisponibilidade.
 */
@Service
public class CepService {

    private static final int TIMEOUT_MS = 5000;

    @Value("${cep.validador.host:localhost}")
    private String host;

    @Value("${cep.validador.porta:5000}")
    private int porta;

    public CepDtos.Response consultar(String cep) {
        Comunicado resposta = consultarNoServidorDeCep(cep);

        if (resposta instanceof Resultado resultado) {
            if (!resultado.isValido()) {
                return CepDtos.Response.invalido(resultado.getMensagem());
            }

            return new CepDtos.Response(
                    true,
                    resultado.getMensagem(),
                    resultado.getCep(),
                    resultado.getLogradouro(),
                    resultado.getBairro(),
                    resultado.getCidade(),
                    resultado.getUf());
        }

        if (resposta instanceof ComunicadoDeIndisponibilidade indisponibilidade) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, indisponibilidade.getMensagem());
        }

        if (resposta instanceof ComunicadoDeDesligamento) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Validador de CEP indisponível.");
        }

        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "O validador de CEP enviou uma resposta inesperada.");
    }

    private Comunicado consultarNoServidorDeCep(String cep) {
        Socket conexao = new Socket();
        Parceiro servidor = null;

        try {
            conexao.connect(new InetSocketAddress(host, porta), TIMEOUT_MS);
            conexao.setSoTimeout(TIMEOUT_MS);

            // Mesma ordem do servidor: primeiro o transmissor, depois o receptor
            ObjectOutputStream transmissor = new ObjectOutputStream(conexao.getOutputStream());
            ObjectInputStream receptor = new ObjectInputStream(conexao.getInputStream());

            servidor = new Parceiro(conexao, receptor, transmissor);

            servidor.receba(new PedidoDeCep(cep));
            Comunicado resposta = servidor.envie();

            servidor.receba(new PedidoParaSair());

            return resposta;

        } catch (Exception erro) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Validador de CEP indisponível.");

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
