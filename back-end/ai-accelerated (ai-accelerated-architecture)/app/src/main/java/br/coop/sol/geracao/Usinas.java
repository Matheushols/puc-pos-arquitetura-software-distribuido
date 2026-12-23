package br.coop.sol.geracao;

import br.coop.sol.geracao.interno.RepositorioDeUsinas;
import br.coop.sol.plataforma.erros.RegraViolada;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class Usinas {

    private final RepositorioDeUsinas repositorio;

    Usinas(RepositorioDeUsinas repositorio) {
        this.repositorio = repositorio;
    }

    @Transactional
    public Usina cadastrar(String nome, BigDecimal potenciaKwp, String distribuidora, LocalDate conexao,
                           BigDecimal fatorCapacidade) {
        Usina usina = new Usina(UUID.randomUUID(), nome, potenciaKwp, distribuidora, conexao, fatorCapacidade);
        if (!repositorio.incluir(usina)) {
            throw RegraViolada.conflito("usina-ja-cadastrada", "Já existe uma usina com o nome " + nome + ".");
        }
        return usina;
    }

    public Usina porId(UUID id) {
        return repositorio.buscar(id)
                .orElseThrow(() -> RegraViolada.naoEncontrada("Usina " + id + " não encontrada."));
    }

    public List<Usina> todas() {
        return repositorio.todas();
    }
}
