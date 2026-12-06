package br.pucminas.despacha.nucleo;

import br.pucminas.despacha.nucleo.cep.CidadeCep;
import br.pucminas.despacha.nucleo.cep.FaixaCep;
import br.pucminas.despacha.nucleo.cep.TabelaCep;
import br.pucminas.despacha.nucleo.dominio.Cotacao;
import br.pucminas.despacha.nucleo.dominio.CotacaoRepositorio;
import br.pucminas.despacha.nucleo.dominio.Envio;
import br.pucminas.despacha.nucleo.dominio.EnvioRepositorio;
import br.pucminas.despacha.nucleo.dominio.Loja;
import br.pucminas.despacha.nucleo.dominio.LojaRepositorio;
import br.pucminas.despacha.nucleo.dominio.OpcaoFrete;
import br.pucminas.despacha.nucleo.dominio.PluginAtivo;
import br.pucminas.despacha.nucleo.dominio.PluginAtivoRepositorio;
import br.pucminas.despacha.nucleo.dominio.RegraFreteGratis;
import br.pucminas.despacha.nucleo.dominio.RegraFreteGratisRepositorio;
import br.pucminas.despacha.nucleo.erros.CotacaoJaUtilizadaException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** In-memory implementations of every port, so the core is tested without Spring and without a database. */
public class RepositoriosEmMemoria {

    private final AtomicLong sequencia = new AtomicLong(500);

    public final Lojas lojas = new Lojas();
    public final Ativos ativos = new Ativos();
    public final Regras regras = new Regras();
    public final Cotacoes cotacoes = new Cotacoes();
    public final Envios envios = new Envios();
    public final Ceps ceps = new Ceps();

    public class Lojas implements LojaRepositorio {
        private final Map<Long, Loja> dados = new HashMap<>();

        @Override
        public Loja salvar(Loja loja) {
            Loja salva = loja.id() == null ? loja.comId(sequencia.incrementAndGet()) : loja;
            dados.put(salva.id(), salva);
            return salva;
        }

        @Override
        public Optional<Loja> buscar(long id) {
            return Optional.ofNullable(dados.get(id));
        }

        @Override
        public boolean existeCnpj(String cnpj) {
            return dados.values().stream().anyMatch(loja -> loja.cnpj().equals(cnpj));
        }
    }

    public class Ativos implements PluginAtivoRepositorio {
        private final Map<Long, PluginAtivo> dados = new LinkedHashMap<>();

        @Override
        public PluginAtivo salvar(PluginAtivo ativo) {
            long id = ativo.id() == null ? sequencia.incrementAndGet() : ativo.id();
            PluginAtivo salvo = new PluginAtivo(id, ativo.lojaId(), ativo.pluginId(), ativo.ativo(),
                    ativo.configuracao(), ativo.ativadoEm());
            dados.put(id, salvo);
            return salvo;
        }

        @Override
        public Optional<PluginAtivo> buscar(long lojaId, String pluginId) {
            return dados.values().stream()
                    .filter(ativo -> ativo.lojaId() == lojaId && ativo.pluginId().equals(pluginId))
                    .findFirst();
        }

        @Override
        public List<PluginAtivo> ativosDaLoja(long lojaId) {
            return dados.values().stream().filter(ativo -> ativo.lojaId() == lojaId && ativo.ativo()).toList();
        }
    }

    public static class Regras implements RegraFreteGratisRepositorio {
        private final Map<Long, RegraFreteGratis> dados = new HashMap<>();

        @Override
        public RegraFreteGratis salvar(long lojaId, RegraFreteGratis regra) {
            dados.put(lojaId, regra);
            return regra;
        }

        @Override
        public Optional<RegraFreteGratis> daLoja(long lojaId) {
            return Optional.ofNullable(dados.get(lojaId));
        }
    }

    public class Cotacoes implements CotacaoRepositorio {
        private final Map<Long, Cotacao> dados = new HashMap<>();

        @Override
        public Cotacao salvar(Cotacao cotacao) {
            long id = sequencia.incrementAndGet();
            List<OpcaoFrete> opcoes = cotacao.opcoes().stream()
                    .map(opcao -> new OpcaoFrete(sequencia.incrementAndGet(), opcao.pluginId(), opcao.transportadora(),
                            opcao.servico(), opcao.modalidade(), opcao.precoOriginal(), opcao.precoFinal(),
                            opcao.gratis(), opcao.prazoDiasUteis(), opcao.destaques(), opcao.posicao()))
                    .toList();
            Cotacao salva = new Cotacao(id, cotacao.lojaId(), cotacao.origem(), cotacao.destino(), cotacao.pacote(),
                    cotacao.pesoCubadoKg(), cotacao.valorPedido(), cotacao.criadaEm(), cotacao.expiraEm(), opcoes,
                    cotacao.resultados());
            dados.put(id, salva);
            return salva;
        }

        @Override
        public Optional<Cotacao> buscar(long id) {
            return Optional.ofNullable(dados.get(id));
        }
    }

    public class Envios implements EnvioRepositorio {
        private final Map<Long, Envio> dados = new HashMap<>();
        /** Simulates a concurrent request that stored a shipment between the check and the insert. */
        public boolean proximoPerdeACorrida;

        @Override
        public long proximoNumero() {
            return sequencia.incrementAndGet();
        }

        @Override
        public boolean existeParaCotacao(long cotacaoId) {
            return dados.values().stream().anyMatch(envio -> envio.cotacaoId() == cotacaoId);
        }

        @Override
        public Envio salvar(Envio envio) {
            if (proximoPerdeACorrida) {
                proximoPerdeACorrida = false;
                throw new CotacaoJaUtilizadaException("A cotação " + envio.cotacaoId() + " já gerou um envio.");
            }
            dados.put(envio.id(), envio);
            return envio;
        }

        @Override
        public Optional<Envio> buscar(long id) {
            return Optional.ofNullable(dados.get(id));
        }
    }

    public static class Ceps implements TabelaCep {
        private final List<FaixaCep> faixas = new ArrayList<>();
        private final Map<String, CidadeCep> cidades = new HashMap<>();

        Ceps() {
            cidade("Belo Horizonte", "MG", true, "-19.9167", "-43.9345", "30000000", "31999999");
            cidade("Montes Claros", "MG", false, "-16.7282", "-43.8578", "39400000", "39409999");
            cidade("Salvador", "BA", true, "-12.9714", "-38.5014", "40000000", "42599999");
        }

        private void cidade(String nome, String uf, boolean capital, String lat, String lon, String inicio, String fim) {
            cidades.put(nome, new CidadeCep(nome, uf, capital, new BigDecimal(lat), new BigDecimal(lon)));
            faixas.add(new FaixaCep(inicio, fim, nome));
        }

        @Override
        public Optional<CidadeCep> buscar(String cep) {
            return faixas.stream().filter(faixa -> faixa.contem(cep)).findFirst()
                    .map(faixa -> cidades.get(faixa.cidade()));
        }

        @Override
        public List<FaixaCep> faixas() {
            return List.copyOf(faixas);
        }
    }
}
