import { Component, VERSION, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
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

  protected readonly lugar = computed(() => {
    const localidade = this.previsao()?.localidade;
    if (!localidade) return '';
    return [localidade.nome, localidade.estado].filter(Boolean).join(', ');
  });

  protected buscarCidade(evento: SubmitEvent): void {
    evento.preventDefault();
    const formulario = evento.target as HTMLFormElement;
    const cidade = new FormData(formulario).get('cidade')?.toString().trim();
    if (!cidade || cidade.length < 2) return;

    this.clima.trocarCidade(cidade);
    formulario.reset();
  }
}
