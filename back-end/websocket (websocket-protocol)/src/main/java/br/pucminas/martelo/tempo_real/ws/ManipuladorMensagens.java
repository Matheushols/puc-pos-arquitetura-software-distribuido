package br.pucminas.martelo.tempo_real.ws;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.SubProtocolCapable;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import br.pucminas.martelo.aplicacao.ConsultaDoPregao;
import br.pucminas.martelo.aplicacao.EventoPublicado;
import br.pucminas.martelo.aplicacao.PedidoDeLance;
import br.pucminas.martelo.aplicacao.RecuperarEventos;
import br.pucminas.martelo.aplicacao.RecuperarEventos.Recuperacao;
import br.pucminas.martelo.aplicacao.RespostaLance;
import br.pucminas.martelo.dominio.CodigoErro;
import br.pucminas.martelo.dominio.ErroDePregao;
import br.pucminas.martelo.seguranca.Identidade;
import br.pucminas.martelo.seguranca.LimiteDeLances;
import br.pucminas.martelo.tempo_real.PropriedadesTempoReal;
import br.pucminas.martelo.tempo_real.distribuicao.EntregaDeEventos;
import br.pucminas.martelo.tempo_real.protocolo.EscritorMensagens;
import br.pucminas.martelo.tempo_real.protocolo.LeitorMensagens;
import br.pucminas.martelo.tempo_real.protocolo.MensagemCliente;
import br.pucminas.martelo.tempo_real.protocolo.Protocolo;
import br.pucminas.martelo.tempo_real.sessoes.RegistroSessoes;
import br.pucminas.martelo.tempo_real.sessoes.SessaoCliente;

/** Translates messages into use cases, and nothing else: the rules are in the domain. */
@Component
class ManipuladorMensagens extends TextWebSocketHandler implements SubProtocolCapable {

    private static final Logger LOG = LoggerFactory.getLogger(ManipuladorMensagens.class);

    private final RegistroSessoes registro;
    private final EntregaDeEventos entrega;
    private final LeitorMensagens leitor;
    private final EscritorMensagens escritor;
    private final LimiteDeLances limite;
    private final ConsultaDoPregao consulta;
    private final RecuperarEventos recuperarEventos;
    private final br.pucminas.martelo.aplicacao.DarLance darLance;
    private final ComandosDoLeiloeiro comandos;
    private final PropriedadesTempoReal propriedades;
    private final Clock relogio;

    ManipuladorMensagens(RegistroSessoes registro, EntregaDeEventos entrega, LeitorMensagens leitor,
                         EscritorMensagens escritor, LimiteDeLances limite, ConsultaDoPregao consulta,
                         RecuperarEventos recuperarEventos, br.pucminas.martelo.aplicacao.DarLance darLance,
                         ComandosDoLeiloeiro comandos, PropriedadesTempoReal propriedades, Clock relogio) {
        this.registro = registro;
        this.entrega = entrega;
        this.leitor = leitor;
        this.escritor = escritor;
        this.limite = limite;
        this.consulta = consulta;
        this.recuperarEventos = recuperarEventos;
        this.darLance = darLance;
        this.comandos = comandos;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Override
    public List<String> getSubProtocols() {
        return List.of(Protocolo.VERSAO);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession conexao) throws Exception {
        if (!(conexao.getAttributes().get(InterceptorHandshake.IDENTIDADE) instanceof Identidade identidade)) {
            conexao.close(Protocolo.TIQUETE_INVALIDO);
            return;
        }
        SessaoCliente sessao = new SessaoCliente(conexao, identidade, propriedades);
        registro.abrir(sessao);
        sessao.enviar(escritor.bemVindo(relogio.instant(), propriedades.ping().toSeconds()));
    }

    @Override
    protected void handleTextMessage(WebSocketSession conexao, TextMessage mensagem) {
        registro.porId(conexao.getId()).ifPresent(sessao -> receber(sessao, mensagem.getPayload()));
    }

    private void receber(SessaoCliente sessao, String texto) {
        if (!limite.permitir(sessao.id())) {
            sessao.fechar(Protocolo.MENSAGENS_DEMAIS);
            return;
        }
        try {
            processar(sessao, leitor.ler(texto));
        } catch (ErroDePregao e) {
            sessao.enviar(escritor.erro(e.codigo()));
        } catch (RuntimeException e) {
            LOG.error("falha ao processar mensagem da conexão {}", sessao.id(), e);
            sessao.fechar(Protocolo.ERRO_INTERNO);
        }
    }

    private void processar(SessaoCliente sessao, MensagemCliente mensagem) {
        switch (mensagem) {
            case MensagemCliente.Entrar entrar -> entrar(sessao, entrar);
            case MensagemCliente.Sair sair -> sessao.fechar(Protocolo.SAIU);
            case MensagemCliente.DarLance lance -> darLance(sessao, lance);
            case MensagemCliente.Conduzir conduzir -> conduzir(sessao, conduzir);
        }
    }

    /** Section 10.3: missed events, current state, and then the live ones. Also used to fill a gap. */
    private void entrar(SessaoCliente sessao, MensagemCliente.Entrar entrar) {
        consulta.leilao(entrar.leilao());
        if (!entrar.leilao().equals(registro.leilaoDe(sessao).orElse(null))) {
            entrega.sair(sessao);
        }
        Map<Integer, Long> informado = new HashMap<>();
        sessao.iniciarSincronizacao(entrar.leilao());
        try {
            entrega.entrar(sessao, entrar.leilao());
            for (Recuperacao recuperacao : recuperarEventos.executar(entrar.leilao(), entrar.ultimaSequencia())) {
                atualizar(sessao, recuperacao);
                informado.put(recuperacao.lote().cadastro().numero(), recuperacao.lote().estado().sequencia());
            }
        } finally {
            sessao.concluirSincronizacao(informado);
        }
    }

    private void atualizar(SessaoCliente sessao, Recuperacao recuperacao) {
        var lote = recuperacao.lote();
        recuperacao.eventos().stream()
                .map(evento -> new EventoPublicado(lote.leilao().codigo(), lote.cadastro().numero(), evento))
                .flatMap(publicado -> escritor.aviso(publicado, true).para(sessao.usuarioId()).stream())
                .forEach(sessao::enviar);
        sessao.enviar(escritor.estado(lote));
    }

    private void darLance(SessaoCliente sessao, MensagemCliente.DarLance lance) {
        exigirPresenca(sessao, lance);
        RespostaLance resposta = darLance.executar(new PedidoDeLance(sessao.usuarioId(), lance.leilao(),
                lance.lote(), lance.valor(), lance.idCliente(), lance.seqConhecida()));
        switch (resposta) {
            case RespostaLance.Aceito aceito -> LOG.debug("lance aceito: chega pelo Redis, como para todos");
            case RespostaLance.Recusado recusado -> sessao.enviar(escritor.recusado(lance.leilao(), recusado.lote(),
                    recusado.idCliente(), recusado.recusa()));
            case RespostaLance.JaAceito ja ->
                    escritor.aviso(ja.evento(), true).para(sessao.usuarioId()).forEach(sessao::enviar);
        }
    }

    private void conduzir(SessaoCliente sessao, MensagemCliente.Conduzir conduzir) {
        if (!sessao.tem(Identidade.LEILOEIRO)) {
            throw new ErroDePregao(CodigoErro.SEM_PERMISSAO);
        }
        exigirPresenca(sessao, conduzir);
        comandos.executar(conduzir);
    }

    private void exigirPresenca(SessaoCliente sessao, MensagemCliente mensagem) {
        if (!mensagem.leilao().equals(registro.leilaoDe(sessao).orElse(null))) {
            throw new ErroDePregao(CodigoErro.FORA_DO_LEILAO);
        }
    }

    @Override
    protected void handlePongMessage(WebSocketSession conexao, PongMessage mensagem) {
        registro.porId(conexao.getId()).ifPresent(SessaoCliente::recebeuPong);
    }

    @Override
    public void handleTransportError(WebSocketSession conexao, Throwable erro) {
        LOG.debug("conexão {} caiu: {}", conexao.getId(), erro.toString());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession conexao, CloseStatus status) {
        registro.porId(conexao.getId()).ifPresent(sessao -> {
            // out of the registry first: from here on EntregaDeEventos refuses its ENTRAR
            registro.fechar(sessao, sessao.motivo(status));
            entrega.sair(sessao);
        });
    }
}
