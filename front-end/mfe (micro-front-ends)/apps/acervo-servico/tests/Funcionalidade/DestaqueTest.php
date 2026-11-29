<?php

namespace Tests\Funcionalidade;

use Illuminate\Http\Client\ConnectionException;
use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class DestaqueTest extends TestCase
{
    private function respostaDaOrigem(): array
    {
        return ['data' => [[
            'id' => 27992,
            'title' => 'A Sunday on La Grande Jatte',
            'artist_display' => 'Georges Seurat',
            'date_display' => '1884-86',
            'medium_display' => 'Oil on canvas',
            'place_of_origin' => 'France',
            'image_id' => 'abc-123',
            'thumbnail' => ['width' => 3000, 'height' => 2000, 'alt_text' => 'Pessoas num parque', 'lqip' => 'data:image/gif;base64,R0lG'],
        ]]];
    }

    public function test_devolve_a_obra_no_formato_do_dominio(): void
    {
        Http::fake(['api.artic.edu/*' => Http::response($this->respostaDaOrigem())]);

        $this->getJson('/api/acervo/destaque?data=2026-11-28')
            ->assertOk()
            ->assertJsonPath('titulo', 'A Sunday on La Grande Jatte')
            ->assertJsonPath('imagem.endereco', 'https://www.artic.edu/iiif/2/abc-123/full/843,/0/default.jpg')
            ->assertJsonPath('imagem.miniatura', 'data:image/gif;base64,R0lG')
            ->assertJsonPath('destaqueDe', '2026-11-28')
            ->assertJsonMissingPath('thumbnail');
    }

    public function test_envia_a_identificacao_que_a_api_pede(): void
    {
        Http::fake(['api.artic.edu/*' => Http::response($this->respostaDaOrigem())]);

        $this->getJson('/api/acervo/destaque')->assertOk();

        Http::assertSent(fn ($requisicao) => $requisicao->hasHeader('AIC-User-Agent'));
    }

    public function test_cacheia_o_destaque_do_dia(): void
    {
        Http::fake(['api.artic.edu/*' => Http::response($this->respostaDaOrigem())]);

        $this->getJson('/api/acervo/destaque?data=2026-11-28');
        $this->getJson('/api/acervo/destaque?data=2026-11-28');

        Http::assertSentCount(1);
    }

    public function test_recusa_data_invalida(): void
    {
        $this->getJson('/api/acervo/destaque?data=amanha')->assertStatus(422);
    }

    public function test_falha_da_origem_vira_erro_tratado(): void
    {
        Http::fake(['api.artic.edu/*' => Http::response('', 500)]);

        $this->getJson('/api/acervo/destaque')
            ->assertStatus(502)
            ->assertExactJson(['erro' => 'o Art Institute respondeu 500']);
    }

    public function test_origem_lenta_vira_tempo_esgotado(): void
    {
        Http::fake(fn () => throw new ConnectionException('timeout'));

        $this->getJson('/api/acervo/destaque')->assertStatus(504);
    }

    public function test_expoe_rota_de_saude(): void
    {
        $this->getJson('/saude')->assertOk()->assertExactJson(['situacao' => 'ok']);
    }
}
