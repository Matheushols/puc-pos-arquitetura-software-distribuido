<?php

declare(strict_types=1);

namespace Acervo\Tests\Controller;

use Acervo\Controller\ErrorController;
use Acervo\Controller\GalleryController;
use Acervo\Core\Request;
use Acervo\Core\Response;
use Acervo\Core\View;
use Acervo\Http\ApiException;
use Acervo\Tests\ApiFixture;
use Acervo\Tests\TemporaryDirectory;
use PHPUnit\Framework\TestCase;

final class GalleryControllerTest extends TestCase
{
    private TemporaryDirectory $directory;

    private ApiFixture $api;

    /** @var array<string, mixed> */
    private array $config;

    private GalleryController $controller;

    private ErrorController $errors;

    protected function setUp(): void
    {
        $this->directory = new TemporaryDirectory();
        $this->api = new ApiFixture($this->directory);
        $this->config = require dirname(__DIR__, 2) . '/config.php';

        $view = new View(dirname(__DIR__, 2) . '/views', [
            'appName' => 'Acervo',
            'title' => null,
            'description' => 'Descrição padrão',
            'ogImage' => null,
            'nav' => null,
            'path' => '/teste',
        ]);

        $this->errors = new ErrorController($view);
        $this->controller = new GalleryController($view, $this->api->repository, $this->errors, $this->config);
    }

    protected function tearDown(): void
    {
        $this->directory->remove();
    }

    public function testHomeRendersFeaturedOfTheDayAndRecentArtworks(): void
    {
        $featuredIds = $this->config['home']['featured_ids'];
        $featuredId = $featuredIds[(int) date('z') % count($featuredIds)];
        $this->api->primeArtwork(ApiFixture::artwork($featuredId, 'Obra do dia'));
        $this->api->primeRecent($this->config['home']['recent_limit'], [ApiFixture::artwork(287848, 'Mais recente')]);

        $response = $this->controller->home(Request::create('GET', '/'));
        $html = $this->body($response);

        self::assertSame(200, $response->status());
        self::assertStringContainsString('Obra do dia', $html);
        self::assertStringContainsString('fetchpriority="high"', $html);
        self::assertStringContainsString('href="/obras/287848"', $html);
    }

    public function testIndexRendersFilteredListingWithStateInLinks(): void
    {
        $department = 'Painting and Sculpture of Europe';
        $this->api->primeSearch('monet', $department, 2, [ApiFixture::artwork(16568)], 2338, 195);

        $response = $this->controller->index(Request::create('GET', '/obras', [
            'q' => 'monet',
            'departamento' => $department,
            'pagina' => '2',
        ]));
        $html = $this->body($response);

        self::assertSame(200, $response->status());
        self::assertStringContainsString('<title>Busca por “monet” em Painting and Sculpture of Europe — página 2 · Acervo</title>', $html);
        self::assertStringContainsString('<option value="Painting and Sculpture of Europe" selected>', $html);
        self::assertStringContainsString('href="/obras?q=monet&amp;departamento=Painting%20and%20Sculpture%20of%20Europe&amp;pagina=3"', $html);
        self::assertStringContainsString('aria-current="page">2</span>', $html);
    }

    public function testIndexIgnoresDepartmentOutsideClosedList(): void
    {
        $this->api->primeSearch('', null, 1, [ApiFixture::artwork(1)], 1, 1);

        $response = $this->controller->index(Request::create('GET', '/obras', ['departamento' => 'Hack" OR 1=1']));

        self::assertSame(200, $response->status());
        self::assertStringNotContainsString('Hack', $this->body($response));
    }

    /**
     * Each invalid page falls back to 1; only page 1 is primed in the cache.
     */
    public function testIndexFallsBackToFirstPageOnInvalidPage(): void
    {
        $this->api->primeSearch('', null, 1, [ApiFixture::artwork(1)], 1, 1);

        foreach (['0', '-3', '41', 'abc', '2.5'] as $page) {
            $response = $this->controller->index(Request::create('GET', '/obras', ['pagina' => $page]));

            self::assertSame(200, $response->status(), 'pagina=' . $page);
        }
    }

    public function testIndexTruncatesSearchTerm(): void
    {
        $term = str_repeat('á', 80);
        $this->api->primeSearch($term, null, 1, [], 0, 0);

        $response = $this->controller->index(Request::create('GET', '/obras', ['q' => $term . 'excedente']));

        self::assertStringContainsString('Nenhuma obra com imagem', $this->body($response));
    }

    public function testShowRendersCompleteArtworkSheet(): void
    {
        $this->api->primeArtwork([
            ...ApiFixture::artwork(27992, 'A Sunday on La Grande Jatte'),
            'medium_display' => 'Oil on canvas',
            'description' => '<p>Obra <strong>pontilhista</strong>.</p>',
        ]);

        $response = $this->controller->show(Request::create('GET', '/obras/27992'), '27992');
        $html = $this->body($response);

        self::assertSame(200, $response->status());
        self::assertStringContainsString('<h1 class="detail__title">A Sunday on La Grande Jatte</h1>', $html);
        self::assertStringContainsString('<meta name="description" content="Obra pontilhista.">', $html);
        self::assertStringContainsString('<meta property="og:image" content="https://www.artic.edu/iiif/2/img-27992/full/1200,/0/default.jpg">', $html);
        self::assertStringContainsString('<dd>Oil on canvas</dd>', $html);
    }

    public function testShowEscapesApiContent(): void
    {
        $this->api->primeArtwork(ApiFixture::artwork(9, '<img src=x onerror=alert(1)>'));

        $html = $this->body($this->controller->show(Request::create('GET', '/obras/9'), '9'));

        self::assertStringNotContainsString('<img src=x', $html);
        self::assertStringContainsString('&lt;img src=x onerror=alert(1)&gt;', $html);
    }

    public function testShowReturnsNotFoundWhenApiHasNoData(): void
    {
        $this->api->prime('artworks/7', ['fields' => 'id,title,artist_title,artist_display,date_display,place_of_origin,'
            . 'medium_display,dimensions,credit_line,department_title,classification_title,style_title,'
            . 'is_public_domain,image_id,thumbnail,term_titles,description'], ['data' => null]);

        $response = $this->controller->show(Request::create('GET', '/obras/7'), '7');

        self::assertSame(404, $response->status());
        self::assertStringContainsString('Página não encontrada', $this->body($response));
    }

    public function testShowPropagatesUnavailableApi(): void
    {
        $this->expectException(ApiException::class);

        $this->controller->show(Request::create('GET', '/obras/1'), '1');
    }

    public function testAboutRendersArchitecturePage(): void
    {
        $response = $this->controller->about(Request::create('GET', '/sobre'));
        $html = $this->body($response);

        self::assertSame(200, $response->status());
        self::assertStringContainsString('MPA (Multi Page Application)', $html);
        self::assertStringContainsString('href="/sobre" aria-current="page"', $html);
    }

    public function testErrorPagesHaveDistinctStatuses(): void
    {
        self::assertSame(404, $this->errors->notFound()->status());

        $unavailable = $this->errors->apiUnavailable();

        self::assertSame(502, $unavailable->status());
        self::assertStringContainsString('O acervo não respondeu', $this->body($unavailable));
    }

    public function testPagesShipNoJavaScript(): void
    {
        $this->api->primeSearch('', null, 1, [ApiFixture::artwork(1)], 1, 1);

        $pages = [
            $this->controller->index(Request::create('GET', '/obras')),
            $this->controller->about(Request::create('GET', '/sobre')),
            $this->errors->notFound(),
            $this->errors->apiUnavailable(),
        ];

        foreach ($pages as $page) {
            self::assertStringNotContainsString('<script', $this->body($page));
        }
    }

    private function body(Response $response): string
    {
        ob_start();
        $response->send();

        return (string) ob_get_clean();
    }
}
