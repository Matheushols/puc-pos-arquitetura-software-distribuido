package br.pucminas.aval.orquestrador.fluxo;

import br.pucminas.aval.api.clientes.DadosCliente;
import br.pucminas.aval.api.credito.ResultadoPolitica;
import br.pucminas.aval.fluxo.CodecCifrado;
import br.pucminas.aval.fluxo.Concessao;
import br.pucminas.aval.fluxo.ConcessaoWorkflow;
import br.pucminas.aval.fluxo.DecisaoAnalista;
import br.pucminas.aval.fluxo.PedidoConcessao;
import br.pucminas.aval.fluxo.RespostaOferta;
import br.pucminas.aval.fluxo.ResultadoConcessao;
import br.pucminas.aval.fluxo.Situacao;
import br.pucminas.aval.fluxo.SituacaoConcessao;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowClientOptions;
import io.temporal.client.WorkflowOptions;
import io.temporal.client.WorkflowStub;
import io.temporal.testing.TestEnvironmentOptions;
import io.temporal.testing.TestWorkflowEnvironment;
import io.temporal.worker.Worker;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The flow against fake services, on Temporal's in-memory test server. Time is skipped: 72 hours of waiting take
 * milliseconds, and the history is the same a real server would record.
 */
@Timeout(60)
class ConcessaoWorkflowTest {

    /** Monday 14/12/2026, 09:12:03 in Belo Horizonte (section 15.2). */
    static final Instant SEGUNDA_09H12 = Instant.parse("2026-12-14T12:12:03Z");

    TestWorkflowEnvironment ambiente;
    ServicosFalsos servicos;

    @BeforeEach
    void iniciar() {
        ambiente = TestWorkflowEnvironment.newInstance(TestEnvironmentOptions.newBuilder()
                .setInitialTime(SEGUNDA_09H12)
                .setWorkflowClientOptions(WorkflowClientOptions.newBuilder()
                        .setDataConverter(CodecCifrado.conversor("segredo-temporal-de-teste")).build())
                .build());
        servicos = new ServicosFalsos();
        registrarWorker(ambiente.newWorker(Concessao.FILA));
        ambiente.start();
    }

    @AfterEach
    void parar() {
        ambiente.close();
    }

    private void registrarWorker(Worker worker) {
        worker.registerWorkflowImplementationFactory(ConcessaoWorkflow.class,
                () -> new ConcessaoWorkflowImpl(Prazos.PADRAO, PoliticasDeTentativa.PADRAO));
        worker.registerActivitiesImplementations(servicos);
    }

    @Test
    void lucasDoPedidoAoDinheiroNaContaComAnaliseManual() {
        servicos.resultadoDaPolitica = ResultadoPolitica.MANUAL;
        ConcessaoWorkflow fluxo = iniciar(pedido("lucas@ok"));

        SituacaoConcessao emAnalise = aguardar(fluxo, Situacao.ANALISE_MANUAL);
        assertThat(emAnalise.motivo()).isEqualTo("Valor maior que 2 vezes a renda");
        assertThat(emAnalise.prazo()).isBetween(SEGUNDA_09H12.plus(Duration.ofHours(24)),
                SEGUNDA_09H12.plus(Duration.ofHours(24)).plusSeconds(1));
        assertThat(emAnalise.clienteId()).isNotNull();

        ambiente.sleep(Duration.ofMinutes(148));
        fluxo.decisaoAnalista(new DecisaoAnalista(true, "Holerites dos 3 últimos meses confirmam renda"));
        SituacaoConcessao comOferta = aguardar(fluxo, Situacao.OFERTA_DISPONIVEL);
        assertThat(comOferta.oferta().valorLiberado()).isEqualByComparingTo("9789.88");
        assertThat(comOferta.oferta().validaAte()).isAfterOrEqualTo(SEGUNDA_09H12.plus(Duration.ofHours(72 + 2)));

        fluxo.aceite(new RespostaOferta(true));
        aguardar(fluxo, Situacao.AGUARDANDO_ASSINATURA);
        fluxo.assinaturaConcluida("env-1");
        ResultadoConcessao resultado = resultado(fluxo);

        assertThat(resultado.situacao()).isEqualTo(Situacao.CONCLUIDO);
        assertThat(resultado.contratoId()).isEqualTo(servicos.contratoId);
        assertThat(servicos.passosComEfeito()).containsExactly("reservarCaixa", "gerarContrato",
                "enviarParaAssinatura", "depositarPix", "ativarComCronograma");
        assertThat(servicos.depositos.getFirst().valor()).isEqualByComparingTo("9789.88");
        assertThat(servicos.ativacoes.getFirst().liberadoEm()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(servicos.notificacoes.getLast()).isEqualTo("O dinheiro está na sua conta: R$ 9.789,88.");
        assertThat(fluxo.situacao().etapas()).extracting("situacao").containsExactly(Situacao.EM_ANALISE,
                Situacao.ANALISE_MANUAL, Situacao.OFERTA_DISPONIVEL, Situacao.AGUARDANDO_ASSINATURA,
                Situacao.DEPOSITANDO, Situacao.CONCLUIDO);
        assertThat(fluxo.situacao().etapas()).extracting("descricao").containsExactly("Pedido recebido",
                "Valor maior que 2 vezes a renda", "Oferta disponível", "Contrato enviado para assinatura",
                "Depositando por PIX", "Dinheiro na conta");
        assertThat(servicos.auditoria).anyMatch(linha -> linha.startsWith("ANALISE: Aprovado"));
    }

    @Test
    void t06AprovadoAutomaticamenteVaiDiretoParaAOferta() {
        ConcessaoWorkflow fluxo = iniciar(pedido("lucas@ok"));
        aguardar(fluxo, Situacao.OFERTA_DISPONIVEL);
        assertThat(servicos.vezes("abrirAnaliseManual")).isZero();
    }

    @Test
    void recusaPelaPoliticaSemOferta() {
        servicos.resultadoDaPolitica = ResultadoPolitica.RECUSAR;
        ResultadoConcessao resultado = resultado(iniciar(pedido("lucas@ok")));
        assertThat(resultado.situacao()).isEqualTo(Situacao.RECUSADO);
        assertThat(resultado.motivo()).isEqualTo("Score abaixo de 500");
        assertThat(servicos.vezes("calcularOferta")).isZero();
    }

    @Test
    void identidadeNaoConfirmadaRecusaAntesDoBiro() {
        servicos.identidadeAprovada = false;
        ResultadoConcessao resultado = resultado(iniciar(pedido("lucas@ok")));
        assertThat(resultado.situacao()).isEqualTo(Situacao.RECUSADO);
        assertThat(servicos.vezes("consultarBiro")).isZero();
    }

    @Test
    void t09AnalistaNaoDecideEm24Horas() {
        servicos.resultadoDaPolitica = ResultadoPolitica.MANUAL;
        ConcessaoWorkflow fluxo = iniciar(pedido("lucas@ok"));
        aguardar(fluxo, Situacao.ANALISE_MANUAL);
        ResultadoConcessao resultado = resultado(fluxo);
        assertThat(resultado.situacao()).isEqualTo(Situacao.RECUSADO);
        assertThat(resultado.motivo()).isEqualTo("Não foi possível concluir a análise");
        assertThat(servicos.vezes("expirarAnaliseManual")).isOne();
        assertThat(ambiente.currentTimeMillis()).isGreaterThanOrEqualTo(SEGUNDA_09H12.plus(Duration.ofHours(24)).toEpochMilli());
    }

    @Test
    void analistaRecusa() {
        servicos.resultadoDaPolitica = ResultadoPolitica.MANUAL;
        ConcessaoWorkflow fluxo = iniciar(pedido("lucas@ok"));
        aguardar(fluxo, Situacao.ANALISE_MANUAL);
        fluxo.decisaoAnalista(new DecisaoAnalista(false, "Renda não comprovada"));
        assertThat(resultado(fluxo).situacao()).isEqualTo(Situacao.RECUSADO);
    }

    @Test
    void t10ClienteNaoAceitaEm72Horas() {
        ConcessaoWorkflow fluxo = iniciar(pedido("lucas@ok"));
        aguardar(fluxo, Situacao.OFERTA_DISPONIVEL);
        ResultadoConcessao resultado = resultado(fluxo);
        assertThat(resultado.situacao()).isEqualTo(Situacao.ENCERRADO);
        assertThat(resultado.motivo()).isEqualTo("Oferta expirada");
        assertThat(servicos.vezes("reservarCaixa")).isZero();
    }

    @Test
    void t11ClienteNaoAssinaEm48Horas() {
        ConcessaoWorkflow fluxo = ateAAssinatura("lucas@ok");
        ResultadoConcessao resultado = resultado(fluxo);
        assertThat(resultado.situacao()).isEqualTo(Situacao.CANCELADO);
        assertThat(resultado.motivo()).isEqualTo("Prazo de assinatura esgotado");
        assertThat(servicos.passosComEfeito()).containsExactly("reservarCaixa", "gerarContrato",
                "enviarParaAssinatura", "cancelarEnvelope", "cancelarContrato", "liberarCaixa");
    }

    @Test
    void t12PixFalhaDeVezENovaChaveChegaEm10Horas() {
        ConcessaoWorkflow fluxo = ateAAssinatura("marta@encerrada");
        fluxo.assinaturaConcluida("env-1");
        SituacaoConcessao semChave = aguardar(fluxo, Situacao.AGUARDANDO_NOVA_CHAVE);
        assertThat(semChave.motivo()).startsWith("CONTA_ENCERRADA");
        assertThat(servicos.notificacoes).anyMatch(m -> m.startsWith("Não conseguimos depositar. Informe outra chave PIX até"));

        ambiente.sleep(Duration.ofHours(10));
        fluxo.novaChavePix("marta@ok");
        ResultadoConcessao resultado = resultado(fluxo);

        assertThat(resultado.situacao()).isEqualTo(Situacao.CONCLUIDO);
        assertThat(servicos.depositos).extracting("chave").containsExactly("marta@encerrada", "marta@ok");
        assertThat(servicos.vezes("liberarCaixa")).isZero();
    }

    @Test
    void t13PixFalhaDeVezESemChaveEm24HorasCompensaNaOrdem321() {
        ConcessaoWorkflow fluxo = ateAAssinatura("marta@encerrada");
        fluxo.assinaturaConcluida("env-1");
        ResultadoConcessao resultado = resultado(fluxo);

        assertThat(resultado.situacao()).isEqualTo(Situacao.CANCELADO);
        assertThat(resultado.motivo()).startsWith("Depósito não realizado");
        assertThat(servicos.passosComEfeito()).containsExactly("reservarCaixa", "gerarContrato",
                "enviarParaAssinatura", "depositarPix", "cancelarEnvelope", "cancelarContrato", "liberarCaixa");
        assertThat(servicos.notificacoes.getLast())
                .isEqualTo("Seu pedido foi cancelado. Nenhum valor foi liberado ou será cobrado.");
        assertThat(servicos.vezes("ativarComCronograma")).isZero();
    }

    @Test
    void pixForaDoArEsgotaAsTentativasEAbreAEsperaPorOutraChave() {
        ConcessaoWorkflow fluxo = ateAAssinatura("marta@fora");
        fluxo.assinaturaConcluida("env-1");
        ambiente.sleep(Duration.ofMinutes(2));
        SituacaoConcessao semChave = aguardar(fluxo, Situacao.AGUARDANDO_NOVA_CHAVE);
        assertThat(semChave.motivo()).isEqualTo("Provedor PIX indisponível");
        assertThat(servicos.vezes("depositarPix")).isEqualTo(4);
    }

    @Test
    void t14CompensacaoQueFalhaQuatroVezesConcluiNaQuinta() {
        servicos.falhasNaLiberacao.set(4);
        ConcessaoWorkflow fluxo = ateAAssinatura("lucas@ok");
        ResultadoConcessao resultado = resultado(fluxo);
        assertThat(resultado.situacao()).isEqualTo(Situacao.CANCELADO);
        assertThat(servicos.vezes("liberarCaixa")).isEqualTo(5);
    }

    @Test
    void t19BiroIndisponivelOTempoTodoVaiParaAnaliseManual() {
        servicos.biroFora = true;
        ConcessaoWorkflow fluxo = iniciar(pedido("lucas@ok"));
        // The six attempts wait 1 + 2 + 4 + 8 + 16 seconds of backoff: skip them in virtual time.
        ambiente.sleep(Duration.ofMinutes(2));
        SituacaoConcessao situacao = aguardar(fluxo, Situacao.ANALISE_MANUAL);
        assertThat(situacao.motivo()).isEqualTo("Birô indisponível");
        assertThat(servicos.vezes("consultarBiro")).isEqualTo(6);
        assertThat(servicos.entradasDaPolitica.getFirst().biro().disponivel()).isFalse();
    }

    @Test
    void clienteCancelaComAOfertaNaTelaSemNenhumEfeito() {
        ConcessaoWorkflow fluxo = iniciar(pedido("lucas@ok"));
        aguardar(fluxo, Situacao.OFERTA_DISPONIVEL);
        fluxo.cancelar("Mudei de ideia");
        ResultadoConcessao resultado = resultado(fluxo);
        assertThat(resultado.situacao()).isEqualTo(Situacao.CANCELADO);
        assertThat(resultado.motivo()).isEqualTo("Cancelado pelo cliente: Mudei de ideia");
        assertThat(servicos.passosComEfeito()).isEmpty();
    }

    @Test
    void clienteCancelaAntesDeAssinarECompensa() {
        ConcessaoWorkflow fluxo = ateAAssinatura("lucas@ok");
        fluxo.cancelar("Achei outra taxa");
        assertThat(resultado(fluxo).situacao()).isEqualTo(Situacao.CANCELADO);
        assertThat(servicos.passosComEfeito()).endsWith("cancelarEnvelope", "cancelarContrato", "liberarCaixa");
    }

    @Test
    void cancelamentoDepoisDaAssinaturaEIgnorado() {
        ConcessaoWorkflow fluxo = ateAAssinatura("lucas@ok");
        fluxo.assinaturaConcluida("env-1");
        fluxo.cancelar("tarde demais");
        assertThat(resultado(fluxo).situacao()).isEqualTo(Situacao.CONCLUIDO);
    }

    @Test
    void falhaDeNegocioNumPassoComEfeitoCompensaOQueFoiRegistrado() {
        servicos.falhaDeNegocioNaReserva = true;
        ConcessaoWorkflow fluxo = iniciar(pedido("lucas@ok"));
        aguardar(fluxo, Situacao.OFERTA_DISPONIVEL);
        fluxo.aceite(new RespostaOferta(true));
        ResultadoConcessao resultado = resultado(fluxo);
        assertThat(resultado.situacao()).isEqualTo(Situacao.CANCELADO);
        assertThat(servicos.passosComEfeito()).containsExactly("reservarCaixa", "liberarCaixa");
    }

    ConcessaoWorkflow ateAAssinatura(String chavePix) {
        ConcessaoWorkflow fluxo = iniciar(pedido(chavePix));
        aguardar(fluxo, Situacao.OFERTA_DISPONIVEL);
        fluxo.aceite(new RespostaOferta(true));
        aguardar(fluxo, Situacao.AGUARDANDO_ASSINATURA);
        return fluxo;
    }

    private ConcessaoWorkflow iniciar(PedidoConcessao pedido) {
        WorkflowClient cliente = ambiente.getWorkflowClient();
        ConcessaoWorkflow fluxo = cliente.newWorkflowStub(ConcessaoWorkflow.class, WorkflowOptions.newBuilder()
                .setTaskQueue(Concessao.FILA)
                .setWorkflowId(Concessao.idDoFluxo("f".repeat(32) + pedido.pedidoId().toString().replace("-", "")))
                .build());
        WorkflowClient.start(fluxo::executar, pedido);
        return fluxo;
    }

    private static ResultadoConcessao resultado(ConcessaoWorkflow fluxo) {
        return WorkflowStub.fromTyped(fluxo).getResult(ResultadoConcessao.class);
    }

    /** Polls the query in real time while the activities run; virtual time only moves when the test asks. */
    private static SituacaoConcessao aguardar(ConcessaoWorkflow fluxo, Situacao esperada) {
        long limite = System.currentTimeMillis() + 15_000;
        SituacaoConcessao atual = fluxo.situacao();
        while (atual.situacao() != esperada && System.currentTimeMillis() < limite) {
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
            atual = fluxo.situacao();
        }
        assertThat(atual.situacao()).as("situação esperada").isEqualTo(esperada);
        return atual;
    }

    private static PedidoConcessao pedido(String chavePix) {
        return new PedidoConcessao(UUID.randomUUID(),
                new DadosCliente("12345670240", "Lucas Andrade", LocalDate.of(1992, 3, 10), "lucas@exemplo.com",
                        "31999990000"),
                new BigDecimal("10000.00"), 12, new BigDecimal("4200.00"), chavePix);
    }
}
