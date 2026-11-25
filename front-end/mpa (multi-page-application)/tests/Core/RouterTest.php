<?php

declare(strict_types=1);

namespace Acervo\Tests\Core;

use Acervo\Core\Request;
use Acervo\Core\Router;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;

final class RouterTest extends TestCase
{
    private Router $router;

    protected function setUp(): void
    {
        $this->router = new Router();
        $this->router->get('/', ['HomeController', 'home']);
        $this->router->get('/obras', ['GalleryController', 'index']);
        $this->router->get('/obras/{id}', ['GalleryController', 'show']);
    }

    public function testMatchesStaticRoute(): void
    {
        $match = $this->router->match(Request::create('GET', '/obras'));

        self::assertSame(['GalleryController', 'index'], $match['handler'] ?? null);
        self::assertSame([], $match['params']);
    }

    public function testExtractsNamedNumericParameter(): void
    {
        $match = $this->router->match(Request::create('GET', '/obras/27992'));

        self::assertSame(['GalleryController', 'show'], $match['handler'] ?? null);
        self::assertSame(['id' => '27992'], $match['params']);
    }

    public function testTreatsHeadAsGet(): void
    {
        self::assertNotNull($this->router->match(Request::create('HEAD', '/')));
    }

    /**
     * @return iterable<string, array{string, string}>
     */
    public static function unmatchedRequests(): iterable
    {
        yield 'non numeric id' => ['GET', '/obras/abc'];
        yield 'extra segment' => ['GET', '/obras/1/extra'];
        yield 'unknown path' => ['GET', '/nada'];
        yield 'prefix only' => ['GET', '/obrasx'];
        yield 'unsupported method' => ['POST', '/obras'];
    }

    #[DataProvider('unmatchedRequests')]
    public function testReturnsNullWhenNoRouteMatches(string $method, string $path): void
    {
        self::assertNull($this->router->match(Request::create($method, $path)));
    }
}
