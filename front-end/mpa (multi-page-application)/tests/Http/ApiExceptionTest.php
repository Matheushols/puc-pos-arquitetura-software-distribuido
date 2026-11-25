<?php

declare(strict_types=1);

namespace Acervo\Tests\Http;

use Acervo\Http\ApiException;
use PHPUnit\Framework\TestCase;

final class ApiExceptionTest extends TestCase
{
    public function testOnlyNotFoundIsFlaggedAsNotFound(): void
    {
        self::assertTrue(ApiException::notFound('u')->isNotFound());
        self::assertFalse(ApiException::unexpectedStatus('u', 500)->isNotFound());
        self::assertFalse(ApiException::unreachable('u', 'timeout')->isNotFound());
        self::assertFalse(ApiException::invalidPayload('u')->isNotFound());
    }

    public function testUnexpectedStatusKeepsStatusAsCode(): void
    {
        self::assertSame(503, ApiException::unexpectedStatus('u', 503)->getCode());
    }
}
