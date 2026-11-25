<?php

declare(strict_types=1);

namespace Acervo\Tests\Core;

use Acervo\Core\Request;
use PHPUnit\Framework\TestCase;

final class RequestTest extends TestCase
{
    /** @var array<string, mixed> */
    private array $server;

    /** @var array<string, mixed> */
    private array $get;

    protected function setUp(): void
    {
        $this->server = $_SERVER;
        $this->get = $_GET;
    }

    protected function tearDown(): void
    {
        $_SERVER = $this->server;
        $_GET = $this->get;
    }

    public function testBuildsFromGlobalsIgnoringQueryStringInPath(): void
    {
        $_SERVER['REQUEST_METHOD'] = 'get';
        $_SERVER['REQUEST_URI'] = '/obras/?q=monet';
        $_GET = ['q' => 'monet'];

        $request = Request::fromGlobals();

        self::assertSame('GET', $request->method());
        self::assertSame('/obras', $request->path());
        self::assertSame('monet', $request->query('q'));
    }

    public function testDecodesPercentEncodedPath(): void
    {
        $_SERVER['REQUEST_URI'] = '/sobre%2F';

        self::assertSame('/sobre', Request::fromGlobals()->path());
    }

    public function testRootPathIsPreserved(): void
    {
        self::assertSame('/', Request::create('GET', '')->path());
        self::assertSame('/', Request::create('GET', '/')->path());
    }

    public function testQueryTrimsTextValues(): void
    {
        $request = Request::create('GET', '/obras', ['q' => '  monet  ']);

        self::assertSame('monet', $request->query('q'));
    }

    public function testQueryDiscardsNonTextValues(): void
    {
        $request = Request::create('GET', '/obras', ['q' => ['injetado'], 'pagina' => 3]);

        self::assertSame('', $request->query('q'));
        self::assertSame('1', $request->query('pagina', '1'));
    }

    public function testQueryReturnsDefaultWhenMissing(): void
    {
        self::assertSame('padrao', Request::create('GET', '/')->query('ausente', 'padrao'));
    }
}
