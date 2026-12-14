package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.linguagem.vistorias.VistoriaDeSaidaConcluida.ReparoApurado;
import org.jmolecules.ddd.annotation.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * RN-F05, a domain service: the debts come from three places (the early termination penalty, the open charges
 * and the repairs of the exit inspection) and belong to no single aggregate.
 */
@Service
public class CalculadoraAcertoCaucao {

    public List<Debito> debitos(ContratoFinanceiro contrato, List<Cobranca> emAberto, List<ReparoApurado> reparos,
                                LocalDate data) {
        List<Debito> debitos = new ArrayList<>();
        if (contrato.multaRescisoria() != null && contrato.multaRescisoria().ehPositivo()) {
            debitos.add(new Debito("Multa rescisória", contrato.multaRescisoria()));
        }
        emAberto.stream().sorted(Comparator.comparing(Cobranca::competencia))
                .forEach(c -> debitos.add(new Debito(c.descricao(), c.totalDevidoEm(data))));
        reparos.forEach(r -> debitos.add(new Debito("Reparo: " + r.descricao(), r.orcamento())));
        return debitos;
    }
}
