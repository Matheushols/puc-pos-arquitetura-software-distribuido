<?php

declare(strict_types=1);

namespace Acervo\Tests\Core;

use Acervo\Core\Response;
use PHPUnit\Framework\TestCase;

final class ResponseTest extends TestCase
{
    public function testHtmlResponseDefaultsToOk(): void
    {
        self::assertSame(200, Response::html('<p>ok</p>')->status());
    }

    public function testHtmlResponseKeepsGivenStatus(): void
    {
        self::assertSame(404, Response::html('', 404)->status());
    }

    public function testSendWritesBody(): void
    {
        $this->expectOutputString('<p>corpo</p>');

        Response::html('<p>corpo</p>')->send();
    }
}
