package br.pucminas.aval.orquestrador.fluxo;

import br.pucminas.aval.api.clientes.ClienteCadastrado;
import br.pucminas.aval.api.clientes.DadosCliente;
import br.pucminas.aval.api.clientes.ResultadoIdentidade;
import br.pucminas.aval.api.contratos.Ativacao;
import br.pucminas.aval.api.contratos.ContratoGerado;
import br.pucminas.aval.api.contratos.EnvelopeEnviado;
import br.pucminas.aval.api.contratos.NovoContrato;
import br.pucminas.aval.api.credito.AberturaAnalise;
import br.pucminas.aval.api.credito.AnaliseAberta;
import br.pucminas.aval.api.credito.AvaliacaoFraude;
import br.pucminas.aval.api.credito.ConsultaBiro;
import br.pucminas.aval.api.credito.DecisaoPolitica;
import br.pucminas.aval.api.credito.EntradaPolitica;
import br.pucminas.aval.api.credito.NivelRisco;
import br.pucminas.aval.api.credito.ResultadoBiro;
import br.pucminas.aval.api.credito.ResultadoFraude;
import br.pucminas.aval.api.credito.ResultadoPolitica;
import br.pucminas.aval.api.infra.Notificacao;
import br.pucminas.aval.api.infra.RegistroAuditoria;
import br.pucminas.aval.api.pagamentos.Deposito;
import br.pucminas.aval.api.pagamentos.NovaReserva;
import br.pucminas.aval.api.pagamentos.ReservaCriada;
import br.pucminas.aval.api.pagamentos.ResultadoPix;
import br.pucminas.aval.api.pagamentos.StatusPix;
import br.pucminas.aval.api.simulador.Oferta;
import br.pucminas.aval.api.simulador.ParametrosOferta;
import br.pucminas.aval.api.simulador.Parcela;
import br.pucminas.aval.api.simulador.Simulacao;
import br.pucminas.aval.orquestrador.atividades.ClientesAtividades;
import br.pucminas.aval.orquestrador.atividades.ContratosAtividades;
import br.pucminas.aval.orquestrador.atividades.CreditoAtividades;
import br.pucminas.aval.orquestrador.atividades.InfraAtividades;
import br.pucminas.aval.orquestrador.atividades.PagamentosAtividades;
import br.pucminas.aval.orquestrador.atividades.SimuladorAtividades;
import io.temporal.failure.ApplicationFailure;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Every service of the taxonomy, in memory, recording each call in order. The flow under test only sees the activity
 * interfaces, exactly as in production.
 */
class ServicosFalsos implements ClientesAtividades, CreditoAtividades, SimuladorAtividades, PagamentosAtividades,
        ContratosAtividades, InfraAtividades {

    final List<String> chamadas = new CopyOnWriteArrayList<>();
    final List<String> notificacoes = new CopyOnWriteArrayList<>();
    final List<String> auditoria = new CopyOnWriteArrayList<>();
    final List<EntradaPolitica> entradasDaPolitica = new CopyOnWriteArrayList<>();
    final List<Deposito> depositos = new CopyOnWriteArrayList<>();
    final List<Ativacao> ativacoes = new CopyOnWriteArrayList<>();

    volatile boolean identidadeAprovada = true;
    volatile boolean biroFora;
    volatile NivelRisco risco = NivelRisco.NORMAL;
    volatile ResultadoPolitica resultadoDaPolitica = ResultadoPolitica.APROVAR;
    volatile boolean falhaDeNegocioNaReserva;
    final AtomicInteger falhasNaLiberacao = new AtomicInteger();
    final UUID contratoId = UUID.randomUUID();

    long vezes(String atividade) {
        return chamadas.stream().filter(atividade::equals).count();
    }

    /** The calls with effect and their compensations, in the order they happened. */
    List<String> passosComEfeito() {
        List<String> comEfeito = List.of("reservarCaixa", "gerarContrato", "enviarParaAssinatura", "depositarPix",
                "cancelarEnvelope", "cancelarContrato", "liberarCaixa", "ativarComCronograma");
        List<String> passos = new ArrayList<>();
        for (String chamada : chamadas) {
            if (comEfeito.contains(chamada) && (passos.isEmpty() || !passos.getLast().equals(chamada))) {
                passos.add(chamada);
            }
        }
        return passos;
    }

    @Override
    public ClienteCadastrado cadastrar(DadosCliente dados) {
        chamadas.add("cadastrar");
        return new ClienteCadastrado(UUID.nameUUIDFromBytes(dados.cpf().getBytes()));
    }

    @Override
    public ResultadoIdentidade verificarIdentidade(UUID clienteId) {
        chamadas.add("verificarIdentidade");
        return new ResultadoIdentidade(identidadeAprovada, identidadeAprovada ? null : "Selfie não confere");
    }

    @Override
    public ResultadoBiro consultarBiro(ConsultaBiro consulta) {
        chamadas.add("consultarBiro");
        if (biroFora) {
            throw ApplicationFailure.newFailure("birô fora do ar", "INDISPONIVEL");
        }
        return new ResultadoBiro(true, 660, false);
    }

    @Override
    public ResultadoFraude avaliarFraude(AvaliacaoFraude avaliacao) {
        chamadas.add("avaliarFraude");
        return new ResultadoFraude(risco, List.of());
    }

    @Override
    public DecisaoPolitica aplicarPolitica(EntradaPolitica entrada) {
        chamadas.add("aplicarPolitica");
        entradasDaPolitica.add(entrada);
        ResultadoPolitica resultado = entrada.biro().disponivel() ? resultadoDaPolitica : ResultadoPolitica.MANUAL;
        if (resultado == ResultadoPolitica.RECUSAR) {
            return new DecisaoPolitica(resultado, null, null, List.of("Score abaixo de 500"), "teste");
        }
        List<String> motivos = resultado == ResultadoPolitica.MANUAL
                ? List.of(entrada.biro().disponivel() ? "Valor maior que 2 vezes a renda" : "Birô indisponível")
                : List.of();
        return new DecisaoPolitica(resultado, new BigDecimal("0.0349"), entrada.valor(), motivos, "teste");
    }

    @Override
    public AnaliseAberta abrirAnaliseManual(AberturaAnalise abertura) {
        chamadas.add("abrirAnaliseManual");
        return new AnaliseAberta(UUID.randomUUID());
    }

    @Override
    public void expirarAnaliseManual(UUID pedidoId) {
        chamadas.add("expirarAnaliseManual");
    }

    /** Section 15.3 when the amount is 10,000.00; a proportional sketch otherwise, enough for the flow. */
    @Override
    public Simulacao calcularOferta(ParametrosOferta parametros) {
        chamadas.add("calcularOferta");
        var parcela = new Parcela(1, parametros.dataLiberacao().plusMonths(1), 31, new BigDecimal("1034.23"),
                new BigDecimal("349.00"), new BigDecimal("685.23"), new BigDecimal("9314.77"));
        var oferta = new Oferta(parametros.valor(), parametros.taxaMensal(), new BigDecimal("0.5093"),
                parametros.prazoMeses(), new BigDecimal("1034.23"), new BigDecimal("1034.26"), new BigDecimal("210.12"),
                parametros.valor().subtract(new BigDecimal("210.12")), new BigDecimal("12410.79"),
                new BigDecimal("2410.79"), new BigDecimal("0.0380"), new BigDecimal("0.5651"),
                parametros.dataLiberacao(), null);
        return new Simulacao(oferta, List.of(parcela));
    }

    @Override
    public ReservaCriada reservarCaixa(NovaReserva reserva) {
        chamadas.add("reservarCaixa");
        if (falhaDeNegocioNaReserva) {
            throw ApplicationFailure.newNonRetryableFailure("Caixa insuficiente", "NEGOCIO");
        }
        return new ReservaCriada(UUID.randomUUID());
    }

    @Override
    public void liberarCaixa(UUID pedidoId) {
        chamadas.add("liberarCaixa");
        if (falhasNaLiberacao.getAndDecrement() > 0) {
            throw ApplicationFailure.newFailure("Pagamentos fora do ar", "INDISPONIVEL");
        }
    }

    /** Keys ending in @encerrada fail for good; @fora keeps failing temporarily; anything else pays. */
    @Override
    public ResultadoPix depositarPix(Deposito deposito, int tentativaDeChave) {
        chamadas.add("depositarPix");
        depositos.add(deposito);
        if (deposito.chave().endsWith("@fora")) {
            throw ApplicationFailure.newFailure("provedor PIX fora", "INDISPONIVEL");
        }
        if (deposito.chave().endsWith("@encerrada")) {
            return new ResultadoPix(StatusPix.FALHA_DEFINITIVA, null, "CONTA_ENCERRADA: A conta de destino foi encerrada");
        }
        return new ResultadoPix(StatusPix.PAGO, "E" + tentativaDeChave, null);
    }

    @Override
    public ContratoGerado gerarContrato(NovoContrato contrato) {
        chamadas.add("gerarContrato");
        return new ContratoGerado(contratoId);
    }

    @Override
    public EnvelopeEnviado enviarParaAssinatura(UUID pedidoId) {
        chamadas.add("enviarParaAssinatura");
        return new EnvelopeEnviado("env-" + pedidoId);
    }

    @Override
    public void cancelarEnvelope(UUID pedidoId) {
        chamadas.add("cancelarEnvelope");
    }

    @Override
    public void cancelarContrato(UUID pedidoId) {
        chamadas.add("cancelarContrato");
    }

    @Override
    public ContratoGerado ativarComCronograma(UUID pedidoId, Ativacao ativacao) {
        chamadas.add("ativarComCronograma");
        ativacoes.add(ativacao);
        return new ContratoGerado(contratoId);
    }

    @Override
    public void notificar(Notificacao notificacao, String chaveIdempotencia) {
        notificacoes.add(notificacao.mensagem());
    }

    @Override
    public void auditar(RegistroAuditoria registro, String chaveIdempotencia) {
        auditoria.add(registro.passo() + ": " + registro.detalhe());
    }
}
