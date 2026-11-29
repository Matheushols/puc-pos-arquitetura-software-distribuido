<?php

namespace App\Acervo;

use DateTimeInterface;
use Illuminate\Http\Client\ConnectionException;
use Illuminate\Support\Facades\Http;

class ArtInstitute
{
    /** The search API refuses to page past the thousandth result. */
    private const RESULTADOS_ACESSIVEIS = 1000;

    private const CAMPOS = 'id,title,artist_display,date_display,medium_display,place_of_origin,image_id,thumbnail';

    private const ENDERECO_DAS_IMAGENS = 'https://www.artic.edu/iiif/2';

    public function __construct(
        private readonly string $endereco,
        private readonly string $agente,
        private readonly int $tempoLimite,
    ) {}

    /**
     * Same painting for everyone on the same day: the date picks a stable position
     * among public-domain paintings that have an image.
     */
    public function obraDoDia(DateTimeInterface $dia): array
    {
        $diasDesdeEpoca = intdiv($dia->getTimestamp(), 86400);
        $pagina = ($diasDesdeEpoca % self::RESULTADOS_ACESSIVEIS) + 1;

        $obra = $this->buscarPinturaNaPagina($pagina);

        return $this->normalizar($obra, $dia);
    }

    private function buscarPinturaNaPagina(int $pagina): array
    {
        try {
            $resposta = Http::withHeaders(['AIC-User-Agent' => $this->agente])
                ->connectTimeout(min(4, $this->tempoLimite))
                ->timeout($this->tempoLimite)
                ->get("{$this->endereco}/artworks/search", [
                    // Sent as JSON: a query string would turn true into "1", which the API rejects.
                    'params' => json_encode(['query' => ['bool' => ['filter' => [
                        ['term' => ['is_public_domain' => true]],
                        ['term' => ['artwork_type_id' => 1]],
                        ['exists' => ['field' => 'image_id']],
                    ]]]]),
                    'fields' => self::CAMPOS,
                    'limit' => 1,
                    'page' => $pagina,
                ]);
        } catch (ConnectionException) {
            throw new OrigemIndisponivel('o Art Institute nao respondeu', esgotouTempo: true);
        }

        if ($resposta->failed()) {
            throw new OrigemIndisponivel("o Art Institute respondeu {$resposta->status()}");
        }

        $obra = $resposta->json('data.0');
        if (! is_array($obra)) {
            throw new OrigemIndisponivel('o Art Institute nao devolveu obra');
        }

        return $obra;
    }

    /** The front receives the domain's shape, never the raw JSON of the origin. */
    private function normalizar(array $obra, DateTimeInterface $dia): array
    {
        $miniatura = $obra['thumbnail'] ?? [];

        return [
            'id' => $obra['id'],
            'titulo' => $obra['title'] ?? 'Sem titulo',
            'artista' => $obra['artist_display'] ?? null,
            'data' => $obra['date_display'] ?? null,
            'tecnica' => $obra['medium_display'] ?? null,
            'origem' => $obra['place_of_origin'] ?? null,
            'imagem' => [
                'endereco' => self::ENDERECO_DAS_IMAGENS."/{$obra['image_id']}/full/843,/0/default.jpg",
                'largura' => $miniatura['width'] ?? null,
                'altura' => $miniatura['height'] ?? null,
                'descricao' => $miniatura['alt_text'] ?? null,
                // Tiny embedded preview: the IIIF server sits behind a bot check that may
                // refuse the full image, and the front needs something to show instead.
                'miniatura' => $miniatura['lqip'] ?? null,
            ],
            'endereco' => "https://www.artic.edu/artworks/{$obra['id']}",
            'destaqueDe' => $dia->format('Y-m-d'),
        ];
    }
}
