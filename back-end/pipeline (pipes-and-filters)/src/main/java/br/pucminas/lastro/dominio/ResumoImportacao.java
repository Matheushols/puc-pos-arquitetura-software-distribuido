package br.pucminas.lastro.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Counts of one import, frozen when it is recorded (section 14.4). */
@Embeddable
public record ResumoImportacao(
        @Column(name = "lidos") int lidos,
        @Column(name = "quarentena") int quarentena,
        @Column(name = "duplicados") int duplicados,
        @Column(name = "conciliados_automaticamente") int conciliadosAutomaticamente,
        @Column(name = "registrados_sem_titulo") int registradosSemTitulo,
        @Column(name = "sugestoes") int sugestoes,
        @Column(name = "pendentes") int pendentes) {
}
