package br.pucminas.pulso.acesso.negocio;

import br.pucminas.pulso.acesso.dominio.Catraca;
import br.pucminas.pulso.acesso.negocio.erros.CadastroDuplicadoException;
import br.pucminas.pulso.acesso.negocio.erros.CatracaNaoAutorizadaException;
import br.pucminas.pulso.acesso.negocio.erros.RecursoNaoEncontradoException;
import br.pucminas.pulso.acesso.persistencia.CatracaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Turnstile registry, and the check that a turnstile only asks as itself (section 17). */
@Service
public class ServicoCatracas {

    private final CatracaRepository catracas;

    public ServicoCatracas(CatracaRepository catracas) {
        this.catracas = catracas;
    }

    @Transactional
    public Catraca cadastrar(Long unidadeId, String identificador) {
        if (catracas.existsByIdentificador(identificador)) {
            throw new CadastroDuplicadoException("Já existe a catraca " + identificador + ".");
        }
        return catracas.save(new Catraca(unidadeId, identificador));
    }

    @Transactional(readOnly = true)
    public List<Catraca> listar() {
        return catracas.findAll();
    }

    /**
     * The entry API puts the turnstile bound to the API key in a header. A Savassi key cannot ask as Pampulha.
     * Without the header (internal calls and the panel) there is nothing to compare.
     */
    Catraca autorizada(String identificador, String catracaDaChave) {
        if (catracaDaChave != null && !catracaDaChave.equals(identificador)) {
            throw new CatracaNaoAutorizadaException("A chave desta catraca não pode consultar como " + identificador + ".");
        }
        return catracas.findByIdentificador(identificador)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Catraca " + identificador + " não encontrada."));
    }
}
