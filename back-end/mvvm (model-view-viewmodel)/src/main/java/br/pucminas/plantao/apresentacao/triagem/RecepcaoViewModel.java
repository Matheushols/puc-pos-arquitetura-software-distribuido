package br.pucminas.plantao.apresentacao.triagem;

import br.pucminas.plantao.apresentacao.ViewModelAoVivo;
import br.pucminas.plantao.apresentacao.observavel.Comando;
import br.pucminas.plantao.apresentacao.observavel.Propriedade;
import br.pucminas.plantao.modelo.dados.ChegadaRegistrada;
import br.pucminas.plantao.modelo.dados.DadosChegada;
import br.pucminas.plantao.modelo.dados.PacienteEncontrado;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.relogio.Relogio;
import br.pucminas.plantao.modelo.servicos.ConsultasDoPlantao;
import br.pucminas.plantao.modelo.servicos.Cpf;
import br.pucminas.plantao.modelo.servicos.ServicoAtendimento;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/** RF01: the reception finds the patient by CPF (or types the data) and hands out the ticket. */
public class RecepcaoViewModel extends ViewModelAoVivo {

    public static final String CPF = "cpf";
    public static final String NOME = "nome";

    private final ConsultasDoPlantao consultas;
    private final ServicoAtendimento servico;

    private final Propriedade<String> cpf = new Propriedade<>("");
    private final Propriedade<String> nome = new Propriedade<>("");
    private final Propriedade<String> nomeSocial = new Propriedade<>("");
    private final Propriedade<LocalDate> nascimento = new Propriedade<>(null);
    private final Propriedade<String> cns = new Propriedade<>("");
    private final Propriedade<String> pacienteEncontrado = new Propriedade<>("");
    private final Propriedade<String> senhaGerada = new Propriedade<>("");
    private final Propriedade<Integer> aguardandoTriagem = new Propriedade<>(0);
    private final Propriedade<Map<String, String>> erros = new Propriedade<>(Map.of());
    private final Propriedade<Boolean> cpfCompleto = new Propriedade<>(false);
    private final Propriedade<Boolean> podeRegistrar = new Propriedade<>(false);

    private final Comando buscar;
    private final Comando registrar;
    private final Comando novoAtendimento;

    public RecepcaoViewModel(ConsultasDoPlantao consultas, ServicoAtendimento servico, BarramentoEventos barramento,
                             Relogio relogio) {
        super(barramento, relogio);
        this.consultas = consultas;
        this.servico = servico;
        this.buscar = Comando.de(this::buscarPorCpf, cpfCompleto);
        this.registrar = Comando.de(this::registrarChegada, podeRegistrar);
        this.novoAtendimento = Comando.sempre(this::limpar);
        cpf.observar(valor -> validar());
        nome.observar(valor -> validar());
    }

    @Override
    protected void recarregar() {
        aguardandoTriagem.definir(consultas.aguardandoTriagem().size());
    }

    private void buscarPorCpf() {
        AtomicReference<Optional<PacienteEncontrado>> resultado = new AtomicReference<>(Optional.empty());
        if (!executarNoModelo(() -> resultado.set(servico.buscarPorCpf(cpf.get())))) {
            return;
        }
        resultado.get().ifPresentOrElse(paciente -> {
            nome.definir(paciente.nome());
            nomeSocial.definir(textoOuVazio(paciente.nomeSocial()));
            nascimento.definir(paciente.nascimento());
            cns.definir(textoOuVazio(paciente.cns()));
            pacienteEncontrado.definir("Paciente já cadastrado: confira os dados e registre a chegada");
        }, () -> pacienteEncontrado.definir("CPF sem cadastro: preencha os dados do paciente"));
    }

    private void registrarChegada() {
        DadosChegada dados = new DadosChegada(nome.get(), nomeSocial.get(), nascimento.get(), cpf.get(),
                cns.get());
        AtomicReference<ChegadaRegistrada> chegada = new AtomicReference<>();
        if (executarNoModelo(() -> chegada.set(servico.registrarChegada(dados)))) {
            limparCampos();
            senhaGerada.definir(chegada.get().senha());
        }
    }

    private void limpar() {
        limparCampos();
        senhaGerada.definir("");
        aviso().definir(null);
    }

    private void limparCampos() {
        cpf.definir("");
        nome.definir("");
        nomeSocial.definir("");
        nascimento.definir(null);
        cns.definir("");
        pacienteEncontrado.definir("");
    }

    private synchronized void validar() {
        Map<String, String> encontrados = new LinkedHashMap<>();
        String digitos = Cpf.normalizar(cpf.get());
        boolean cpfInformado = digitos != null && !digitos.isEmpty();
        if (cpfInformado && digitos.length() == 11 && !Cpf.valido(digitos)) {
            encontrados.put(CPF, "CPF inválido");
        }
        if (cpfInformado && digitos.length() > 11) {
            encontrados.put(CPF, "O CPF tem 11 dígitos");
        }
        erros.definir(Map.copyOf(encontrados));
        cpfCompleto.definir(cpfInformado && digitos.length() == 11 && encontrados.isEmpty());
        boolean cpfAceito = !cpfInformado || Boolean.TRUE.equals(cpfCompleto.get());
        podeRegistrar.definir(cpfAceito && nome.get() != null && !nome.get().isBlank());
    }

    private static String textoOuVazio(String texto) {
        return texto == null ? "" : texto;
    }

    public Propriedade<String> cpf() {
        return cpf;
    }

    public Propriedade<String> nome() {
        return nome;
    }

    public Propriedade<String> nomeSocial() {
        return nomeSocial;
    }

    public Propriedade<LocalDate> nascimento() {
        return nascimento;
    }

    public Propriedade<String> cns() {
        return cns;
    }

    public Propriedade<String> pacienteEncontrado() {
        return pacienteEncontrado;
    }

    public Propriedade<String> senhaGerada() {
        return senhaGerada;
    }

    public Propriedade<Integer> aguardandoTriagem() {
        return aguardandoTriagem;
    }

    public Propriedade<Map<String, String>> erros() {
        return erros;
    }

    public Comando buscar() {
        return buscar;
    }

    public Comando registrar() {
        return registrar;
    }

    public Comando novoAtendimento() {
        return novoAtendimento;
    }
}
