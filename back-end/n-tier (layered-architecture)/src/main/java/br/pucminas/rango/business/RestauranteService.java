package br.pucminas.rango.business;

import br.pucminas.rango.business.comando.NovoItemCardapio;
import br.pucminas.rango.business.comando.NovoRestaurante;
import br.pucminas.rango.business.excecao.RecursoDuplicadoException;
import br.pucminas.rango.business.excecao.RecursoNaoEncontradoException;
import br.pucminas.rango.business.regras.CalculadoraEntrega;
import br.pucminas.rango.business.regras.Coordenada;
import br.pucminas.rango.business.regras.HorarioFuncionamento;
import br.pucminas.rango.model.CategoriaRestaurante;
import br.pucminas.rango.model.CondicoesEntrega;
import br.pucminas.rango.model.Endereco;
import br.pucminas.rango.model.Horario;
import br.pucminas.rango.model.ItemCardapio;
import br.pucminas.rango.model.Localizacao;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.persistence.EnderecoRepository;
import br.pucminas.rango.persistence.ItemCardapioRepository;
import br.pucminas.rango.persistence.RestauranteRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class RestauranteService {

    private final RestauranteRepository restaurantes;
    private final ItemCardapioRepository itens;
    private final EnderecoRepository enderecos;
    private final HorarioFuncionamento horario;
    private final CalculadoraEntrega calculadora;
    private final Clock relogio;

    public RestauranteService(RestauranteRepository restaurantes, ItemCardapioRepository itens,
                              EnderecoRepository enderecos, HorarioFuncionamento horario,
                              CalculadoraEntrega calculadora, Clock relogio) {
        this.restaurantes = restaurantes;
        this.itens = itens;
        this.enderecos = enderecos;
        this.horario = horario;
        this.calculadora = calculadora;
        this.relogio = relogio;
    }

    @Transactional
    public Restaurante cadastrar(NovoRestaurante novo) {
        if (restaurantes.existsByCnpj(novo.cnpj())) {
            throw new RecursoDuplicadoException("Já existe um restaurante com o CNPJ %s.".formatted(novo.cnpj()));
        }
        return restaurantes.save(new Restaurante(novo.nome(), novo.cnpj(), novo.categoria(),
                new Localizacao(novo.latitude(), novo.longitude()),
                new CondicoesEntrega(novo.raioEntregaKm(), novo.pedidoMinimo(), novo.taxaBase(), novo.valorPorKm()),
                new Horario(novo.abertura(), novo.fechamento())));
    }

    @Transactional(readOnly = true)
    public Restaurante buscar(Long id) {
        return restaurantes.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Restaurante", id));
    }

    @Transactional
    public void pausar(Long id) {
        buscar(id).pausar();
    }

    @Transactional
    public void retomar(Long id) {
        buscar(id).retomar();
    }

    public boolean estaAberto(Restaurante restaurante) {
        Horario funcionamento = restaurante.getHorario();
        return horario.estaAberto(funcionamento.getAbertura(), funcionamento.getFechamento(),
                restaurante.isPausado(), relogio.instant());
    }

    @Transactional
    public ItemCardapio cadastrarItem(Long restauranteId, NovoItemCardapio novo) {
        Restaurante restaurante = buscar(restauranteId);
        return itens.save(new ItemCardapio(restaurante, novo.nome(), novo.descricao(), novo.categoria(), novo.preco()));
    }

    @Transactional
    public void alterarDisponibilidade(Long restauranteId, Long itemId, boolean disponivel) {
        itens.findByIdAndRestauranteId(itemId, restauranteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Item", itemId))
                .alterarDisponibilidade(disponivel);
    }

    /** Available items only, grouped by menu category in alphabetical order. */
    @Transactional(readOnly = true)
    public List<SecaoCardapio> cardapio(Long restauranteId) {
        buscar(restauranteId);
        Map<String, List<ItemCardapio>> porCategoria = new LinkedHashMap<>();
        for (ItemCardapio item : itens.findByRestauranteIdAndDisponivelTrueOrderByCategoriaAscNomeAsc(restauranteId)) {
            porCategoria.computeIfAbsent(item.getCategoria(), categoria -> new ArrayList<>()).add(item);
        }
        return porCategoria.entrySet().stream()
                .map(secao -> new SecaoCardapio(secao.getKey(), List.copyOf(secao.getValue())))
                .toList();
    }

    /** RF08: restaurants whose delivery radius covers the address, nearest first. */
    @Transactional(readOnly = true)
    public Page<RestauranteProximo> buscarQueEntregamEm(Long enderecoId, CategoriaRestaurante categoria,
                                                        boolean apenasAbertos, Pageable pagina) {
        Endereco endereco = enderecos.findById(enderecoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Endereço", enderecoId));
        Coordenada destino = coordenada(endereco.getLocalizacao());

        List<RestauranteProximo> atendem = restaurantes.buscarPorCategoria(categoria).stream()
                .map(restaurante -> vistoDe(restaurante, destino))
                .filter(proximo -> calculadora.atende(proximo.distanciaKm(),
                        proximo.restaurante().getCondicoesEntrega().getRaioEntregaKm()))
                .filter(proximo -> !apenasAbertos || proximo.aberto())
                .sorted(Comparator.comparingDouble(RestauranteProximo::distanciaKm))
                .toList();
        return paginar(atendem, pagina);
    }

    private RestauranteProximo vistoDe(Restaurante restaurante, Coordenada destino) {
        CondicoesEntrega condicoes = restaurante.getCondicoesEntrega();
        double distancia = calculadora.distanciaKm(coordenada(restaurante.getLocalizacao()), destino);
        return new RestauranteProximo(restaurante, distancia,
                calculadora.taxa(distancia, condicoes.getTaxaBase(), condicoes.getValorPorKm()),
                estaAberto(restaurante));
    }

    private static Coordenada coordenada(Localizacao localizacao) {
        return Coordenada.de(localizacao.getLatitude(), localizacao.getLongitude());
    }

    private static <T> Page<T> paginar(List<T> todos, Pageable pagina) {
        int inicio = (int) Math.min(pagina.getOffset(), todos.size());
        int fim = Math.min(inicio + pagina.getPageSize(), todos.size());
        return new PageImpl<>(todos.subList(inicio, fim), pagina, todos.size());
    }
}
