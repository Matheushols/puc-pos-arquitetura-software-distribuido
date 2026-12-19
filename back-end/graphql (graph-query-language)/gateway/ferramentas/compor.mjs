// Composes the supergraph from the .graphqls files of the repository, with nothing running. A conflict fails.
import { compor } from './composicao.mjs';
import { RAIZ } from './caminhos.mjs';

try {
  console.log(`supergrafo composto em ${await compor(RAIZ)}`);
} catch (e) {
  console.error(e.message);
  process.exit(1);
}
