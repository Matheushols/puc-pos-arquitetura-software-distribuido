<script setup lang="ts">
import { onMounted, ref, useId, version } from "vue";
import { buscarObraDoDia, type Obra } from "./api";
import CardObra from "./componentes/CardObra.vue";

type Situacao = "carregando" | "pronto" | "erro";

const idDoTitulo = useId();
const situacao = ref<Situacao>("carregando");
const obra = ref<Obra | null>(null);
const versao = __VERSAO__;

async function carregarObra(): Promise<void> {
  situacao.value = "carregando";
  try {
    obra.value = await buscarObraDoDia();
    situacao.value = "pronto";
  } catch {
    situacao.value = "erro";
  }
}

onMounted(carregarObra);
</script>

<template>
  <section
    class="acervo"
    :aria-labelledby="idDoTitulo"
    data-modulo="acervo"
    :data-framework="`Vue ${version}`"
    :data-versao="versao"
    :aria-busy="situacao === 'carregando'"
  >
    <h2
      :id="idDoTitulo"
      class="acervo-rotulo"
    >
      Obra do dia
    </h2>

    <CardObra
      v-if="situacao === 'pronto' && obra"
      :obra="obra"
    />

    <div
      v-else-if="situacao === 'erro'"
      class="acervo-erro"
      role="alert"
    >
      <p>O serviço do acervo não respondeu.</p>
      <button
        type="button"
        @click="carregarObra"
      >
        Tentar de novo
      </button>
    </div>

    <div
      v-else
      class="acervo-esqueleto"
      aria-hidden="true"
    >
      <div class="acervo-esqueleto-imagem" />
      <div class="acervo-esqueleto-texto" />
    </div>
  </section>
</template>
