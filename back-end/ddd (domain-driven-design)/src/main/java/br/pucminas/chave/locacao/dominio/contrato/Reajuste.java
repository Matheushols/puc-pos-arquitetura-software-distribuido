package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.ddd.annotation.Entity;
import org.jmolecules.ddd.annotation.Identity;

import java.time.LocalDate;

/** One yearly review, identified by its date inside the lease. It keeps the index and the values (section 13.2). */
@Entity
public record Reajuste(@Identity LocalDate data, Dinheiro valorAnterior, Dinheiro novoValor, IndiceReajuste indice,
                       PercentualAcumulado percentual) {
}
