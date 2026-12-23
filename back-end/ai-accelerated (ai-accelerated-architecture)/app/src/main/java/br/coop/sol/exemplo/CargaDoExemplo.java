package br.coop.sol.exemplo;

import br.coop.sol.adesao.Adesoes;
import br.coop.sol.adesao.NovaAdesao;
import br.coop.sol.adesao.StatusAssinante;
import br.coop.sol.geracao.MedicaoDaGeracao;
import br.coop.sol.geracao.Usina;
import br.coop.sol.geracao.Usinas;
import br.coop.sol.plataforma.PropriedadesDoSol;
import br.coop.sol.plataforma.relogio.RelogioAjustavel;
import br.coop.sol.rateio.ListaDeRateio;
import br.coop.sol.rateio.ListasDeRateio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/**
 * Loads the example once, through the same services the API uses, moving the clock through March and April of 2027.
 * It stops right before the import of the report, which is step 9 of the script in section 22.6.
 */
@Component
@ConditionalOnProperty("sol.exemplo.carregar")
class CargaDoExemplo implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CargaDoExemplo.class);

    private final Usinas usinas;
    private final Adesoes adesoes;
    private final ListasDeRateio listas;
    private final MedicaoDaGeracao medicao;
    private final RelogioAjustavel relogio;
    private final PasswordEncoder codificador;
    private final PropriedadesDoSol propriedades;
    private final TransactionTemplate transacao;

    CargaDoExemplo(Usinas usinas, Adesoes adesoes, ListasDeRateio listas, MedicaoDaGeracao medicao,
                   RelogioAjustavel relogio, PasswordEncoder codificador, PropriedadesDoSol propriedades,
                   TransactionTemplate transacao) {
        this.usinas = usinas;
        this.adesoes = adesoes;
        this.listas = listas;
        this.medicao = medicao;
        this.relogio = relogio;
        this.codificador = codificador;
        this.propriedades = propriedades;
        this.transacao = transacao;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        if (!usinas.todas().isEmpty()) {
            return;
        }
        Instant agora = relogio.instant();
        // A single transaction: an interrupted load starts from zero next time.
        transacao.executeWithoutResult(status -> carregar());
        relogio.ajustarPara(agora);
        log.info("Exemplo carregado: cooperativa Sol do Sertão, com {} assinantes",
                SolDoSertao.ASSINANTES_EM_JANAUBA + SolDoSertao.ASSINANTES_EM_JAIBA);
    }

    private void carregar() {
        irPara(LocalDate.of(2027, 3, 10));
        Usina janauba = usinas.cadastrar("Janaúba", BigDecimal.valueOf(1500), SolDoSertao.DISTRIBUIDORA,
                LocalDate.of(2024, 8, 15), new BigDecimal("0.220"));
        Usina jaiba = usinas.cadastrar("Jaíba", BigDecimal.valueOf(1000), SolDoSertao.DISTRIBUIDORA,
                LocalDate.of(2022, 5, 20), new BigDecimal("0.220"));
        aderir(janauba, SolDoSertao.assinantesDeJanauba());
        aderir(jaiba, SolDoSertao.assinantesDeJaiba());
        enviarLista(janauba);
        enviarLista(jaiba);

        irPara(SolDoSertao.MES.plusMonths(1).atDay(1));
        gerar(janauba, SolDoSertao.GERACAO_DIARIA_JANAUBA);
        gerar(jaiba, SolDoSertao.GERACAO_DIARIA_JAIBA);
    }

    private void aderir(Usina usina, List<NovaAdesao> assinantes) {
        for (NovaAdesao nova : assinantes) {
            UUID id = adesoes.solicitar(nova, senhaDe(nova));
            StatusAssinante status = adesoes.aprovar(id, usina.id()).status();
            if (status != StatusAssinante.APROVADO) {
                throw new IllegalStateException("O exemplo não cabe na usina " + usina.nome());
            }
        }
    }

    /** Only Dona Cida signs in: BCrypt for the other 3,199 would take minutes. */
    private String senhaDe(NovaAdesao nova) {
        boolean donaCida = nova.unidades().getFirst().numeroUc().equals(SolDoSertao.UC_DA_DONA_CIDA);
        return donaCida ? codificador.encode(propriedades.senhaInicial()) : null;
    }

    private void enviarLista(Usina usina) {
        ListaDeRateio lista = listas.gerar(usina.id());
        listas.registrarEnvio(usina.id(), lista.ciclo());
    }

    private void gerar(Usina usina, BigDecimal porDia) {
        YearMonth mes = SolDoSertao.MES;
        for (int dia = 1; dia <= mes.lengthOfMonth(); dia++) {
            medicao.registrar(usina.id(), mes.atDay(dia), porDia);
        }
        medicao.fechar(usina.id(), mes);
    }

    private void irPara(LocalDate dia) {
        LocalDateTime meioDia = dia.atTime(12, 0);
        relogio.ajustarPara(meioDia.atZone(relogio.getZone()).toInstant());
    }
}
