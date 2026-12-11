package br.pucminas.aval.clientes.aplicacao;

import br.pucminas.aval.api.clientes.DadosCliente;
import br.pucminas.aval.api.clientes.ResultadoIdentidade;
import br.pucminas.aval.clientes.dominio.TipoDocumento;
import br.pucminas.aval.clientes.identidade.ProvedorIdentidade;
import br.pucminas.aval.clientes.persistencia.RepositorioClientes;
import br.pucminas.aval.comum.erros.AcessoNegadoException;
import br.pucminas.aval.comum.erros.NaoEncontradoException;
import br.pucminas.aval.comum.erros.RegraVioladaException;
import br.pucminas.aval.comum.seguranca.Cifrador;
import br.pucminas.aval.comum.seguranca.Cpf;
import br.pucminas.aval.comum.seguranca.HashDeCpf;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.UUID;

@Service
public class Cadastro {

    private final RepositorioClientes repositorio;
    private final ProvedorIdentidade provedor;
    private final HashDeCpf hashDeCpf;
    private final Cifrador cifrador;
    private final Clock relogio;

    public Cadastro(RepositorioClientes repositorio, ProvedorIdentidade provedor, HashDeCpf hashDeCpf,
                    Cifrador cifrador, Clock relogio) {
        this.repositorio = repositorio;
        this.provedor = provedor;
        this.hashDeCpf = hashDeCpf;
        this.cifrador = cifrador;
        this.relogio = relogio;
    }

    public UUID cadastrar(DadosCliente dados) {
        if (!Cpf.valido(dados.cpf())) {
            throw new RegraVioladaException("CPF inválido.");
        }
        String cpf = Cpf.normalizar(dados.cpf());
        return repositorio.salvar(hashDeCpf.de(cpf), cifrador.cifrarTexto(cpf), dados.nome(), dados.nascimento(),
                dados.email(), dados.telefone(), relogio.instant());
    }

    public ResultadoIdentidade verificarIdentidade(UUID clienteId) {
        existente(clienteId);
        var verificacao = provedor.verificar(clienteId, repositorio.documentosDe(clienteId));
        repositorio.registrarVerificacao(clienteId, verificacao.resultado().aprovada(), verificacao.referencia(),
                relogio.instant());
        return verificacao.resultado();
    }

    /** RF04. Only the customer may send their own documents; they are stored encrypted. */
    public void receberDocumento(UUID clienteId, String cpfDoChamador, TipoDocumento tipo, byte[] conteudo) {
        String cpfHash = existente(clienteId);
        if (!cpfHash.equals(hashDeCpf.de(cpfDoChamador))) {
            throw new AcessoNegadoException("Só o próprio cliente envia os seus documentos.");
        }
        repositorio.guardarDocumento(clienteId, tipo, cifrador.cifrar(conteudo), relogio.instant());
    }

    private String existente(UUID clienteId) {
        return repositorio.cpfHashDe(clienteId)
                .orElseThrow(() -> new NaoEncontradoException("Cliente " + clienteId + " não encontrado."));
    }
}
