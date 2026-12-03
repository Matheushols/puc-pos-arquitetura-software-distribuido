package br.pucminas.rango.business;

import br.pucminas.rango.business.comando.NovoCliente;
import br.pucminas.rango.business.comando.NovoEndereco;
import br.pucminas.rango.business.excecao.RecursoDuplicadoException;
import br.pucminas.rango.business.excecao.RecursoNaoEncontradoException;
import br.pucminas.rango.model.Cliente;
import br.pucminas.rango.model.Endereco;
import br.pucminas.rango.model.Localizacao;
import br.pucminas.rango.persistence.ClienteRepository;
import br.pucminas.rango.persistence.EnderecoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class ClienteService {

    private final ClienteRepository clientes;
    private final EnderecoRepository enderecos;

    public ClienteService(ClienteRepository clientes, EnderecoRepository enderecos) {
        this.clientes = clientes;
        this.enderecos = enderecos;
    }

    @Transactional
    public Cliente cadastrar(NovoCliente novo) {
        String email = novo.email().strip().toLowerCase(Locale.ROOT);
        if (clientes.existsByEmail(email)) {
            throw new RecursoDuplicadoException("Já existe um cliente com este e-mail.");
        }
        return clientes.save(new Cliente(novo.nome(), email, novo.telefone()));
    }

    @Transactional(readOnly = true)
    public Cliente buscar(Long id) {
        return clientes.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Cliente", id));
    }

    @Transactional
    public Endereco cadastrarEndereco(Long clienteId, NovoEndereco novo) {
        Cliente cliente = buscar(clienteId);
        return enderecos.save(new Endereco(cliente, novo.apelido(), novo.logradouro(), novo.numero(),
                novo.bairro(), novo.cidade(), novo.cep(), new Localizacao(novo.latitude(), novo.longitude())));
    }

    @Transactional(readOnly = true)
    public List<Endereco> listarEnderecos(Long clienteId) {
        buscar(clienteId);
        return enderecos.findByClienteIdOrderById(clienteId);
    }
}
