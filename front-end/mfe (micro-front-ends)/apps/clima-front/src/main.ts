// Entry loaded by the shell: exposes the three single-spa lifecycles and nothing else.
import { provideHttpClient, withFetch } from '@angular/common/http';
import { provideZonelessChangeDetection } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { singleSpaAngular } from 'single-spa-angular';
import { ClimaPainelComponent } from './app/clima-painel.component';

const configuracao = {
  providers: [provideZonelessChangeDetection(), provideHttpClient(withFetch())],
};

const ciclo = singleSpaAngular({
  // Zoneless: zone.js patches browser globals, which would reach into the other slices.
  NgZone: 'noop',
  template: '<clima-painel />',
  bootstrapFunction: () => bootstrapApplication(ClimaPainelComponent, configuracao),
});

export const bootstrap = ciclo.bootstrap;
export const mount = ciclo.mount;
export const unmount = ciclo.unmount;

// single-spa defines this global when it is loaded; its absence means the slice
// was opened on its own port, outside the shell.
const dentroDaCasca = 'singleSpaNavigate' in window;

if (!dentroDaCasca) {
  const raiz = document.getElementById('raiz');
  raiz?.append(document.createElement('clima-painel'));
  bootstrapApplication(ClimaPainelComponent, configuracao).catch((erro) => console.error(erro));
}
