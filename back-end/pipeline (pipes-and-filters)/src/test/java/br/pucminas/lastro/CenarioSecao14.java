package br.pucminas.lastro;

import br.pucminas.lastro.dominio.ContaBancaria;
import br.pucminas.lastro.dominio.Contato;
import br.pucminas.lastro.dominio.RegraCategorizacao;
import br.pucminas.lastro.dominio.Sentido;
import br.pucminas.lastro.dominio.TipoContato;
import br.pucminas.lastro.dominio.TipoTitulo;
import br.pucminas.lastro.dominio.Titulo;
import br.pucminas.lastro.persistencia.ContaBancariaRepository;
import br.pucminas.lastro.persistencia.ContatoRepository;
import br.pucminas.lastro.persistencia.RegraCategorizacaoRepository;
import br.pucminas.lastro.persistencia.TituloRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Torra Mineira Cafés Especiais: the account, contacts, bills and rules of section 14.1. */
public final class CenarioSecao14 {

    public final ContaBancaria conta;
    public final Titulo r1;
    public final Titulo r2;
    public final Titulo r3;
    public final Titulo r4;
    public final Titulo p1;
    public final Titulo p2;

    public CenarioSecao14(ContaBancariaRepository contas, ContatoRepository contatos, TituloRepository titulos,
                          RegraCategorizacaoRepository regras) {
        conta = contas.save(new ContaBancaria("Banco Horizonte - CC 12345-6", "999", "0001", "12345-6", null));

        Contato cafeDoPonto = contatos.save(new Contato("Café do Ponto", TipoContato.CLIENTE, List.of("CAFE DO PONTO")));
        Contato bomGrao = contatos.save(new Contato("Padaria Bom Grão", TipoContato.CLIENTE,
                List.of("PADARIA BOM GRAO", "BOM GRAO")));
        Contato emporio = contatos.save(new Contato("Empório Sabor", TipoContato.CLIENTE, List.of("EMPORIO SABOR")));
        Contato hotel = contatos.save(new Contato("Hotel Mirante", TipoContato.CLIENTE, List.of("HOTEL MIRANTE")));
        Contato fazenda = contatos.save(new Contato("Fazenda Serra Azul", TipoContato.FORNECEDOR, List.of("SERRA AZUL")));
        Contato energia = contatos.save(new Contato("Companhia de Energia", TipoContato.FORNECEDOR,
                List.of("ENERGIA ELETRICA")));

        r1 = titulos.save(receber(cafeDoPonto, "NF 1021 – 10 kg blend da casa", "1250.00", 10));
        r2 = titulos.save(receber(bomGrao, "NF 1022 – 8 kg espresso", "890.00", 11));
        r3 = titulos.save(receber(emporio, "NF 1023 – 8 kg espresso", "890.00", 12));
        r4 = titulos.save(receber(hotel, "NF 1024 – contrato mensal", "2300.00", 13));
        p1 = titulos.save(new Titulo(fazenda, TipoTitulo.PAGAR, "2 sacas de café verde", "Matéria-prima",
                new BigDecimal("3480.00"), novembro(10)));
        p2 = titulos.save(new Titulo(energia, TipoTitulo.PAGAR, "Conta de luz de outubro", "Energia elétrica",
                new BigDecimal("612.35"), novembro(12)));

        regras.saveAll(List.of(
                new RegraCategorizacao("TARIFA", Sentido.DEBITO, "Despesas bancárias", 1, true),
                new RegraCategorizacao("ENERGIA", Sentido.DEBITO, "Energia elétrica", 2, false),
                new RegraCategorizacao("SERRA AZUL", Sentido.DEBITO, "Matéria-prima", 3, false),
                new RegraCategorizacao("PIX RECEBIDO", Sentido.CREDITO, "Receita de vendas", 4, false),
                new RegraCategorizacao("TED RECEBIDA", Sentido.CREDITO, "Receita de vendas", 5, false)));
    }

    private static Titulo receber(Contato contato, String descricao, String valor, int dia) {
        return new Titulo(contato, TipoTitulo.RECEBER, descricao, "Receita de vendas", new BigDecimal(valor),
                novembro(dia));
    }

    public static LocalDate novembro(int dia) {
        return LocalDate.of(2026, 11, dia);
    }
}
