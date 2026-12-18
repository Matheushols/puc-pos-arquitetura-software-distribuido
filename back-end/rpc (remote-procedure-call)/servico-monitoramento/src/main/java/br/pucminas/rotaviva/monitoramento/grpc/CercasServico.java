package br.pucminas.rotaviva.monitoramento.grpc;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import br.pucminas.rotaviva.monitoramento.PropriedadesMonitoramento;
import br.pucminas.rotaviva.monitoramento.persistencia.AvaliacaoRepository;
import br.pucminas.rotaviva.monitoramento.persistencia.AvaliacaoVeiculo;
import br.pucminas.rotaviva.monitoramento.persistencia.CercaRepository;
import br.pucminas.rotaviva.monitoramento.v1.Area;
import br.pucminas.rotaviva.monitoramento.v1.Cerca;
import br.pucminas.rotaviva.monitoramento.v1.CercasGrpc;
import br.pucminas.rotaviva.monitoramento.v1.Coordenada;
import br.pucminas.rotaviva.monitoramento.v1.Corredor;
import br.pucminas.rotaviva.monitoramento.v1.ListaCercas;
import br.pucminas.rotaviva.monitoramento.v1.NovaCerca;
import br.pucminas.rotaviva.monitoramento.v1.PedidoListagem;
import br.pucminas.rotaviva.monitoramento.v1.PedidoRemocao;
import br.pucminas.rotaviva.monitoramento.v1.TipoArea;
import br.pucminas.rotaviva.monitoramento.v1.Vazio;
import br.pucminas.rotaviva.plataforma.erros.ErroRpc;
import br.pucminas.rotaviva.plataforma.seguranca.Chamador;
import br.pucminas.rotaviva.plataforma.seguranca.Papel;
import io.grpc.Context;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;

/** RF06: virtual fences, unary calls of managers and operators. */
@Component
public class CercasServico extends CercasGrpc.CercasImplBase {

    /** A route fence cannot be removed while its vehicle is on the road (ignition on in the last minutes). */
    private static final Duration VIAGEM_EM_ANDAMENTO = Duration.ofMinutes(15);
    private static final int LATITUDE_MAXIMA_E6 = 90_000_000;
    private static final int LONGITUDE_MAXIMA_E6 = 180_000_000;

    private final CercaRepository cercas;
    private final AvaliacaoRepository avaliacoes;
    private final CadastroDeVeiculos cadastro;
    private final TransactionTemplate transacao;
    private final PropriedadesMonitoramento propriedades;
    private final Clock relogio;

    public CercasServico(CercaRepository cercas, AvaliacaoRepository avaliacoes, CadastroDeVeiculos cadastro,
            TransactionTemplate transacao, PropriedadesMonitoramento propriedades, Clock relogio) {
        this.cercas = cercas;
        this.avaliacoes = avaliacoes;
        this.cadastro = cadastro;
        this.transacao = transacao;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Override
    public void criarCerca(NovaCerca nova, StreamObserver<Cerca> resposta) {
        Chamador chamador = Chamador.atual();
        // fences are fleet configuration: only the fleet manager changes them; operators read them
        chamador.exigirPapel(Papel.GESTOR);
        if (nova.getNome().isBlank()) {
            throw ErroRpc.argumentoInvalido("nome", "obrigatorio");
        }
        Cerca criada = switch (nova.getFormaCase()) {
            case CORREDOR -> criarCorredor(nova.getNome(), nova.getCorredor(), chamador.nome());
            case AREA -> criarArea(nova.getNome(), nova.getArea(), chamador.nome());
            case FORMA_NOT_SET -> throw ErroRpc.argumentoInvalido("forma", "informe corredor ou area");
        };
        resposta.onNext(criada);
        resposta.onCompleted();
    }

    private Cerca criarCorredor(String nome, Corredor corredor, String autor) {
        if (corredor.getTrajetoCount() < 2) {
            throw ErroRpc.argumentoInvalido("corredor.trajeto", "a rota precisa de pelo menos 2 pontos");
        }
        validarCoordenadas("corredor.trajeto", corredor.getTrajetoList());
        // Calls Ingestao with what is left of this call's deadline (section 10.1, T18).
        if (cadastro.veiculo(corredor.getVeiculoId()).isEmpty()) {
            throw ErroRpc.naoEncontrado("veiculo " + corredor.getVeiculoId() + " nao cadastrado");
        }
        int metade = corredor.getMetadeLarguraM() == 0 ? propriedades.metadeLarguraPadraoM()
                : corredor.getMetadeLarguraM();
        return gravar(() -> {
            exigirNomeLivre(nome);
            if (cercas.temCorredorAtivo(corredor.getVeiculoId())) {
                throw ErroRpc.jaExiste("o veiculo " + corredor.getVeiculoId()
                        + " ja tem cerca de rota ativa: remova-a antes");
            }
            return cercas.inserirCorredor(nome, corredor, metade, autor, relogio.instant());
        });
    }

    private Cerca criarArea(String nome, Area area, String autor) {
        if (area.getTipo() == TipoArea.TIPO_AREA_NAO_INFORMADO || area.getTipo() == TipoArea.UNRECOGNIZED) {
            throw ErroRpc.argumentoInvalido("area.tipo", "RISCO ou BASE");
        }
        if (area.getVerticesCount() < 3) {
            throw ErroRpc.argumentoInvalido("area.vertices", "o poligono precisa de pelo menos 3 vertices");
        }
        validarCoordenadas("area.vertices", area.getVerticesList());
        cercas.problemaNoPoligono(area.getVerticesList()).ifPresent(problema -> {
            throw ErroRpc.argumentoInvalido("area.vertices", "poligono invalido: " + problema);
        });
        return gravar(() -> {
            exigirNomeLivre(nome);
            return cercas.inserirArea(nome, area, autor, relogio.instant());
        });
    }

    /**
     * Writes only if the caller still waits: when the deadline expired or the client cancelled, the work stops
     * here instead of saving something nobody will read (section 10.1, T18).
     */
    private Cerca gravar(java.util.function.Supplier<Cerca> escrita) {
        if (Context.current().isCancelled()) {
            throw Status.CANCELLED.withDescription("o chamador desistiu: nada foi gravado").asRuntimeException();
        }
        return transacao.execute(estado -> escrita.get());
    }

    private void exigirNomeLivre(String nome) {
        if (cercas.nomeEmUso(nome)) {
            throw ErroRpc.jaExiste("ja existe cerca com o nome " + nome);
        }
    }

    @Override
    public void listarCercas(PedidoListagem pedido, StreamObserver<ListaCercas> resposta) {
        Chamador.atual().exigirPapel(Papel.GESTOR, Papel.OPERADOR);
        resposta.onNext(ListaCercas.newBuilder().addAllCercas(cercas.ativas(pedido.getVeiculoId())).build());
        resposta.onCompleted();
    }

    @Override
    public void removerCerca(PedidoRemocao pedido, StreamObserver<Vazio> resposta) {
        Chamador.atual().exigirPapel(Papel.GESTOR);
        UUID id = idValido(pedido.getId());
        Cerca cerca = cercas.porId(id).filter(Cerca::getAtiva)
                .orElseThrow(() -> ErroRpc.naoEncontrado("cerca " + id + " nao encontrada"));
        if (cerca.hasCorredor() && emViagem(cerca.getCorredor().getVeiculoId())) {
            throw ErroRpc.precondicaoFalhou("o veiculo " + cerca.getCorredor().getVeiculoId()
                    + " esta em viagem com esta rota: encerre a viagem antes");
        }
        cercas.desativar(id);
        resposta.onNext(Vazio.getDefaultInstance());
        resposta.onCompleted();
    }

    private boolean emViagem(int veiculoId) {
        AvaliacaoVeiculo ultima = avaliacoes.de(veiculoId);
        Instant agora = relogio.instant();
        return ultima.ultimaIgnicao() && Duration.between(ultima.ultimoInstante(), agora).compareTo(VIAGEM_EM_ANDAMENTO) < 0;
    }

    private static void validarCoordenadas(String campo, List<Coordenada> pontos) {
        for (Coordenada ponto : pontos) {
            if (Math.abs(ponto.getLatitudeE6()) > LATITUDE_MAXIMA_E6
                    || Math.abs(ponto.getLongitudeE6()) > LONGITUDE_MAXIMA_E6) {
                throw ErroRpc.argumentoInvalido(campo, "coordenada fora da Terra: " + ponto);
            }
        }
    }

    private static UUID idValido(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw ErroRpc.argumentoInvalido("id", "identificador invalido");
        }
    }
}
