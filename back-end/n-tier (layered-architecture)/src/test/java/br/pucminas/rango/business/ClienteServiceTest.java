package br.pucminas.rango.business;

import br.pucminas.rango.business.comando.NovoCliente;
import br.pucminas.rango.business.comando.NovoEndereco;
import br.pucminas.rango.business.excecao.RecursoDuplicadoException;
import br.pucminas.rango.business.excecao.RecursoNaoEncontradoException;
import br.pucminas.rango.model.Cliente;
import br.pucminas.rango.model.Endereco;
import br.pucminas.rango.persistence.ClienteRepository;
import br.pucminas.rango.persistence.EnderecoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static br.pucminas.rango.DadosDeTeste.ana;
import static br.pucminas.rango.DadosDeTeste.comId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClienteServiceTest {

    @Mock
    private ClienteRepository clientes;
    @Mock
    private EnderecoRepository enderecos;
    @InjectMocks
    private ClienteService service;

    @Test
    void cadastraClienteComEmailNormalizado() {
        when(clientes.save(any(Cliente.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        Cliente cliente = service.cadastrar(new NovoCliente("Ana Souza", "  Ana@Exemplo.com ", "31999990000"));

        assertThat(cliente.getEmail()).isEqualTo("ana@exemplo.com");
    }

    @Test
    void naoCadastraDoisClientesComOMesmoEmail() {
        when(clientes.existsByEmail("ana@exemplo.com")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(new NovoCliente("Ana", "ana@exemplo.com", "31999990000")))
                .isInstanceOf(RecursoDuplicadoException.class);
    }

    @Test
    void cadastraEnderecoDoCliente() {
        Cliente ana = comId(ana(), 1L);
        when(clientes.findById(1L)).thenReturn(Optional.of(ana));
        when(enderecos.save(any(Endereco.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        Endereco endereco = service.cadastrarEndereco(1L, new NovoEndereco("Centro", "Praça Sete", "s/n", "Centro",
                "Belo Horizonte", "30130000", new BigDecimal("-19.9191"), new BigDecimal("-43.9386")));

        assertThat(endereco.pertenceAo(ana)).isTrue();
        assertThat(endereco.descricaoCompleta()).isEqualTo("Praça Sete, s/n - Centro, Belo Horizonte");
    }

    @Test
    void listarEnderecosDeClienteInexistenteGeraRecursoNaoEncontrado() {
        when(clientes.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listarEnderecos(9L)).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
