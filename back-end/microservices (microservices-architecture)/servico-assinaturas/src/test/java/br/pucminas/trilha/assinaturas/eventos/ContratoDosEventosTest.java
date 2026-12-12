package br.pucminas.trilha.assinaturas.eventos;

import br.pucminas.trilha.testes.ContratoDeEventos;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** T24: what Assinaturas publishes and what it reads of the Catalogo follow contratos/eventos. */
class ContratoDosEventosTest {

    private static final String ALUNO = "8d2e4f6a-1c3b-4a5d-8e7f-9a0b1c2d3e02";

    @Test
    void eventosPublicadosSeguemOContrato() {
        UUID id = UUID.randomUUID();
        Instant agora = Instant.now();
        BigDecimal valor = new BigDecimal("49.90");
        ContratoDeEventos.verificarPublicacao(new AssinaturaCobrada(id, UUID.randomUUID(), ALUNO, valor, agora));
        ContratoDeEventos.verificarPublicacao(new VendaAvulsaConfirmada(id, ALUNO, "docker-do-zero",
                new BigDecimal("197.00"), agora));
        ContratoDeEventos.verificarPublicacao(new AcessoConcedido(ALUNO, Origem.ASSINATURA, id, null));
        ContratoDeEventos.verificarPublicacao(new AcessoConcedido(ALUNO, Origem.COMPRA, id, "docker-do-zero"));
        ContratoDeEventos.verificarPublicacao(new PagamentoFalhou(ALUNO, UUID.randomUUID(), Origem.ASSINATURA, id, 2,
                "Cartão recusado"));
        ContratoDeEventos.verificarPublicacao(new AssinaturaSuspensa(id, ALUNO, "INADIMPLENCIA"));
        ContratoDeEventos.verificarPublicacao(new Reembolsado(ALUNO, Origem.COMPRA, id, "docker-do-zero",
                new BigDecimal("197.00"), agora, agora));
    }

    @Test
    void leOsExemplosDoCatalogo() {
        CursoPublicado publicado = ContratoDeEventos.lerExemplo(CursoPublicado.class);
        assertThat(publicado.precoAvulso()).isEqualByComparingTo("197.00");
        assertThat(ContratoDeEventos.lerExemplo(CursoAtualizado.class).cursoId()).isEqualTo("docker-do-zero");
        assertThat(ContratoDeEventos.lerExemplo(CursoDespublicado.class).versao()).isPositive();
    }
}
