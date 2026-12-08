package br.pucminas.pulso.financeiro.negocio;

import br.pucminas.pulso.financeiro.dominio.CalculadoraEncargos;
import br.pucminas.pulso.financeiro.dominio.Encargos;
import br.pucminas.pulso.financeiro.dominio.Mensalidade;
import br.pucminas.pulso.financeiro.dominio.OrigemPagamento;
import br.pucminas.pulso.financeiro.dominio.Pagamento;
import br.pucminas.pulso.financeiro.negocio.erros.PagamentoNaoPermitidoException;
import br.pucminas.pulso.financeiro.negocio.erros.RecursoNaoEncontradoException;
import br.pucminas.pulso.financeiro.persistencia.MensalidadeRepository;
import br.pucminas.pulso.financeiro.persistencia.PagamentoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** RF12 and RF13: creates monthly fees and records payments with the charges of RN18. */
@Service
public class ServicoCobranca {

    private final MensalidadeRepository mensalidades;
    private final PagamentoRepository pagamentos;
    private final ServicoBloqueio bloqueio;
    private final CalculadoraEncargos calculadora;
    private final Relogio relogio;

    public ServicoCobranca(MensalidadeRepository mensalidades, PagamentoRepository pagamentos, ServicoBloqueio bloqueio,
                           CalculadoraEncargos calculadora, Relogio relogio) {
        this.mensalidades = mensalidades;
        this.pagamentos = pagamentos;
        this.bloqueio = bloqueio;
        this.calculadora = calculadora;
        this.relogio = relogio;
    }

    /**
     * RN16: the first fee is born paid, at enrollment. Idempotent by enrollment: a repeated call
     * (Matriculas retrying after a timeout) returns the fee it already created.
     */
    @Transactional
    public ResultadoCobranca gerarPrimeiraCobranca(Long matriculaId, Long alunoId, BigDecimal valor, LocalDate vencimento) {
        return mensalidades.findByMatriculaIdAndNumero(matriculaId, 1)
                .map(existente -> new ResultadoCobranca(existente, false))
                .orElseGet(() -> new ResultadoCobranca(criarPrimeiraPaga(matriculaId, alunoId, valor, vencimento), true));
    }

    /**
     * Records a payment, marks the fee as paid and lifts the block if nothing else is late, all in one transaction (RN20).
     * A gateway notice already seen (same external id) returns the payment recorded the first time.
     */
    @Transactional
    public ResultadoPagamento registrarPagamento(Long mensalidadeId, LocalDate pagoEm, OrigemPagamento origem,
                                                 String idExterno, BigDecimal valorInformado) {
        if (idExterno != null) {
            var anterior = pagamentos.findByIdExterno(idExterno);
            if (anterior.isPresent()) {
                return new ResultadoPagamento(anterior.get(), true);
            }
        }
        if (pagoEm.isAfter(relogio.hoje())) {
            throw new PagamentoNaoPermitidoException("A data do pagamento não pode estar no futuro.");
        }
        Mensalidade mensalidade = buscar(mensalidadeId);
        if (!mensalidade.emAberto()) {
            throw new PagamentoNaoPermitidoException("A mensalidade %d está %s.".formatted(mensalidadeId,
                    mensalidade.getStatus()));
        }
        Encargos encargos = calculadora.calcular(mensalidade.getValor(), mensalidade.diasDeAtraso(pagoEm));
        if (valorInformado != null && valorInformado.compareTo(encargos.total()) != 0) {
            throw new PagamentoNaoPermitidoException("O valor pago (%s) difere do devido em %s (%s)."
                    .formatted(valorInformado, pagoEm, encargos.total()));
        }
        mensalidade.pagar();
        Pagamento pagamento = pagamentos.save(new Pagamento(mensalidadeId, pagoEm, encargos, origem, idExterno));
        bloqueio.desbloquearSeQuitado(mensalidade.getAlunoId(), relogio.hoje(), relogio.agora());
        return new ResultadoPagamento(pagamento, false);
    }

    @Transactional(readOnly = true)
    public List<MensalidadeAtualizada> listar(Long alunoId) {
        LocalDate hoje = relogio.hoje();
        return mensalidades.findByAlunoIdOrderByVencimento(alunoId).stream()
                .map(m -> new MensalidadeAtualizada(m, calculadora.calcular(m.getValor(),
                        m.emAberto() ? m.diasDeAtraso(hoje) : 0)))
                .toList();
    }

    @Transactional(readOnly = true)
    public Mensalidade buscar(Long id) {
        return mensalidades.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Mensalidade %d não encontrada.".formatted(id)));
    }

    private Mensalidade criarPrimeiraPaga(Long matriculaId, Long alunoId, BigDecimal valor, LocalDate vencimento) {
        Mensalidade primeira = mensalidades.save(Mensalidade.aberta(matriculaId, alunoId, 1, vencimento, valor));
        primeira.pagar();
        pagamentos.save(new Pagamento(primeira.getId(), vencimento, calculadora.calcular(valor, 0),
                OrigemPagamento.ADESAO, null));
        return primeira;
    }
}
