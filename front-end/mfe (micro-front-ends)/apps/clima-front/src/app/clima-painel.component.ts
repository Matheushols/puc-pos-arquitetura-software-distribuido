import { Component, VERSION, computed, effect, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { eventos, type LocalidadeAlterada } from '@mirante/contratos';
import { version as versaoPublicada } from '../../package.json';
import { ClimaService } from './clima.service';

@Component({
  selector: 'clima-painel',
  templateUrl: './clima-painel.component.html',
  styleUrl: './clima-painel.component.css',
  host: {
    class: 'clima',
    role: 'region',
    'aria-labelledby': 'clima-titulo',
    'data-modulo': 'clima',
    '[attr.data-framework]': 'framework',
    '[attr.data-versao]': 'versao',
  },
})
export class ClimaPainelComponent {
  private readonly clima = inject(ClimaService);

  protected readonly framework = `Angular ${VERSION.full}`;
  protected readonly versao = versaoPublicada;
  protected readonly estado = toSignal(this.clima.estado$, {
    initialValue: { situacao: 'carregando', previsao: null },
  });
  protected readonly previsao = computed(() => this.estado().previsao);

  // Polling returns a fresh object every time; only a different place is news.
  private readonly localidade = computed(() => this.previsao()?.localidade, {
    equal: (a, b) => a?.latitude === b?.latitude && a?.longitude === b?.longitude,
  });

  protected readonly lugar = computed(() => {
    const localidade = this.previsao()?.localidade;
    if (!localidade) return '';
    // Capitals often repeat their own name as the state ("Tóquio, Tóquio").
    const estado = localidade.estado === localidade.nome ? null : localidade.estado;
    return [localidade.nome, estado ?? localidade.pais].filter(Boolean).join(', ');
  });

  constructor() {
    effect(() => {
      const localidade = this.localidade();
      if (localidade) this.anunciarLocalidade(localidade);
    });
  }

  /** Fire and forget: this slice neither knows nor cares who listens. */
  private anunciarLocalidade({ nome, latitude, longitude }: LocalidadeAlterada): void {
    window.dispatchEvent(
      new CustomEvent(eventos.localidadeAlterada, { detail: { nome, latitude, longitude } }),
    );
  }

  protected buscarCidade(evento: SubmitEvent): void {
    evento.preventDefault();
    const formulario = evento.target as HTMLFormElement;
    const cidade = new FormData(formulario).get('cidade')?.toString().trim();
    if (!cidade || cidade.length < 2) return;

    this.clima.trocarCidade(cidade);
    formulario.reset();
  }
}
