package br.pucminas.rango.business;

import br.pucminas.rango.business.comando.NovoCupom;
import br.pucminas.rango.business.excecao.RecursoDuplicadoException;
import br.pucminas.rango.business.excecao.RecursoNaoEncontradoException;
import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.model.Cupom;
import br.pucminas.rango.model.TipoCupom;
import br.pucminas.rango.persistence.CupomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Locale;

@Service
public class CupomService {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    private final CupomRepository cupons;

    public CupomService(CupomRepository cupons) {
        this.cupons = cupons;
    }

    @Transactional
    public Cupom cadastrar(NovoCupom novo) {
        String codigo = normalizar(novo.codigo());
        if (cupons.existsByCodigo(codigo)) {
            throw new RecursoDuplicadoException("Já existe um cupom com o código %s.".formatted(codigo));
        }
        validarValor(novo.tipo(), novo.valor());
        BigDecimal valor = novo.tipo() == TipoCupom.FRETE_GRATIS ? null : novo.valor();
        BigDecimal teto = novo.tipo() == TipoCupom.PERCENTUAL ? novo.valorMaximoDesconto() : null;
        BigDecimal pedidoMinimo = novo.pedidoMinimo() == null ? BigDecimal.ZERO : novo.pedidoMinimo();
        return cupons.save(new Cupom(codigo, novo.tipo(), valor, teto, pedidoMinimo, novo.validoAte(), novo.limiteUsos()));
    }

    @Transactional(readOnly = true)
    public Cupom buscarPorCodigo(String codigo) {
        String normalizado = normalizar(codigo);
        return cupons.findByCodigo(normalizado)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cupom", normalizado));
    }

    /** Coupon codes are case-insensitive for customers: always stored and searched in upper case. */
    static String normalizar(String codigo) {
        return codigo.strip().toUpperCase(Locale.ROOT);
    }

    private static void validarValor(TipoCupom tipo, BigDecimal valor) {
        switch (tipo) {
            case PERCENTUAL -> {
                if (valor == null || valor.signum() <= 0 || valor.compareTo(CEM) > 0) {
                    throw new RegraNegocioException("O cupom percentual precisa de um valor entre 0 e 100.");
                }
            }
            case VALOR_FIXO -> {
                if (valor == null || valor.signum() <= 0) {
                    throw new RegraNegocioException("O cupom de valor fixo precisa de um valor positivo.");
                }
            }
            case FRETE_GRATIS -> {
                // the discount is the delivery fee, so no value is needed
            }
        }
    }
}
