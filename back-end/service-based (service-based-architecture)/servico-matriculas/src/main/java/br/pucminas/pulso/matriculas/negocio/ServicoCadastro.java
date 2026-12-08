package br.pucminas.pulso.matriculas.negocio;

import br.pucminas.pulso.matriculas.dominio.Abrangencia;
import br.pucminas.pulso.matriculas.dominio.Aluno;
import br.pucminas.pulso.matriculas.dominio.FaixaHorario;
import br.pucminas.pulso.matriculas.dominio.Plano;
import br.pucminas.pulso.matriculas.dominio.Unidade;
import br.pucminas.pulso.matriculas.negocio.erros.CadastroDuplicadoException;
import br.pucminas.pulso.matriculas.negocio.erros.RecursoNaoEncontradoException;
import br.pucminas.pulso.matriculas.persistencia.AlunoRepository;
import br.pucminas.pulso.matriculas.persistencia.PlanoRepository;
import br.pucminas.pulso.matriculas.persistencia.UnidadeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** RF01 and the student part of RF02: units, plans and students. */
@Service
public class ServicoCadastro {

    private static final int DIGITOS_CARTEIRINHA = 10;

    private final AlunoRepository alunos;
    private final UnidadeRepository unidades;
    private final PlanoRepository planos;
    private final SecureRandom sorteio = new SecureRandom();

    public ServicoCadastro(AlunoRepository alunos, UnidadeRepository unidades, PlanoRepository planos) {
        this.alunos = alunos;
        this.unidades = unidades;
        this.planos = planos;
    }

    @Transactional
    public Aluno cadastrarAluno(String nome, String cpf, String email, String telefone, LocalDate nascimento) {
        if (alunos.existsByCpf(cpf)) {
            throw new CadastroDuplicadoException("Já existe um aluno com este CPF.");
        }
        return alunos.save(new Aluno(nome, cpf, email, telefone, nascimento, novaCarteirinha()));
    }

    @Transactional(readOnly = true)
    public Aluno buscarAluno(Long id) {
        return alunos.findById(id).orElseThrow(() -> naoEncontrado("Aluno", id));
    }

    @Transactional
    public Unidade cadastrarUnidade(String nome, String cidade, String fusoHorario) {
        if (unidades.existsByNomeIgnoreCase(nome)) {
            throw new CadastroDuplicadoException("Já existe uma unidade chamada " + nome + ".");
        }
        return unidades.save(new Unidade(nome, cidade, fusoHorario));
    }

    @Transactional(readOnly = true)
    public List<Unidade> listarUnidades() {
        return unidades.findAll();
    }

    @Transactional
    public Plano cadastrarPlano(String nome, BigDecimal valorMensal, int mesesFidelidade, Abrangencia abrangencia,
                                FaixaHorario faixaHorario, Set<Long> unidadeIds) {
        if (planos.existsByNomeIgnoreCase(nome)) {
            throw new CadastroDuplicadoException("Já existe um plano chamado " + nome + ".");
        }
        unidadeIds.forEach(this::buscarUnidade);
        return planos.save(new Plano(nome, valorMensal, mesesFidelidade, abrangencia, faixaHorario, unidadeIds));
    }

    @Transactional(readOnly = true)
    public List<Plano> listarPlanos() {
        return planos.findAll();
    }

    Unidade buscarUnidade(Long id) {
        return unidades.findById(id).orElseThrow(() -> naoEncontrado("Unidade", id));
    }

    Plano buscarPlano(Long id) {
        return planos.findById(id).orElseThrow(() -> naoEncontrado("Plano", id));
    }

    /** Numeric card code, the one the turnstile reads. Never derived from personal data. */
    private String novaCarteirinha() {
        String codigo;
        do {
            StringBuilder digitos = new StringBuilder();
            for (int i = 0; i < DIGITOS_CARTEIRINHA; i++) {
                digitos.append(sorteio.nextInt(10));
            }
            codigo = digitos.toString();
        } while (alunos.existsByCodigoCarteirinha(codigo));
        return codigo;
    }

    static RecursoNaoEncontradoException naoEncontrado(String recurso, Long id) {
        return new RecursoNaoEncontradoException("%s %d não encontrado(a).".formatted(recurso, id));
    }
}
