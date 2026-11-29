<script setup lang="ts">
import { computed, ref } from "vue";
import type { Obra } from "../api";

const { obra } = defineProps<{ obra: Obra }>();

const proporcao = computed(() => {
  const { largura, altura } = obra.imagem;
  return largura && altura ? `${largura} / ${altura}` : "4 / 3";
});

// The IIIF server may answer 403 to its bot check; the embedded preview stays visible then.
const imagemFalhou = ref(false);

const fundoDaMoldura = computed(() =>
  obra.imagem.miniatura ? { backgroundImage: `url("${obra.imagem.miniatura}")` } : {},
);

const descricaoDaImagem = computed(
  () => obra.imagem.descricao ?? `${obra.titulo}${obra.artista ? `, de ${obra.artista}` : ""}`,
);

const ficha = computed(() =>
  [
    { rotulo: "Data", valor: obra.data },
    { rotulo: "Técnica", valor: obra.tecnica },
    { rotulo: "Origem", valor: obra.origem },
  ].filter((item) => item.valor),
);
</script>

<template>
  <article class="acervo-obra">
    <figure
      class="acervo-moldura"
      :style="[fundoDaMoldura, { aspectRatio: proporcao }]"
    >
      <img
        v-if="!imagemFalhou"
        :src="obra.imagem.endereco"
        :alt="descricaoDaImagem"
        decoding="async"
        @error="imagemFalhou = true"
      >
      <figcaption
        v-else
        class="acervo-aviso"
      >
        <span class="acervo-somente-leitor">{{ descricaoDaImagem }}. </span>
        Imagem em alta resolução recusada pelo servidor do museu; exibindo a prévia.
      </figcaption>
    </figure>

    <div class="acervo-texto">
      <h3 class="acervo-titulo">
        {{ obra.titulo }}
      </h3>
      <p
        v-if="obra.artista"
        class="acervo-artista"
      >
        {{ obra.artista }}
      </p>

      <dl class="acervo-ficha">
        <div
          v-for="item in ficha"
          :key="item.rotulo"
        >
          <dt>{{ item.rotulo }}</dt>
          <dd>{{ item.valor }}</dd>
        </div>
      </dl>

      <a
        class="acervo-link"
        :href="obra.endereco"
        target="_blank"
        rel="noreferrer"
      >
        Ver no Art Institute of Chicago
        <span class="acervo-somente-leitor">(abre em nova aba)</span>
      </a>
    </div>
  </article>
</template>
