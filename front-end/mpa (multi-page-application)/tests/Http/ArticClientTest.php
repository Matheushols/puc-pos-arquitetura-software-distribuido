<?php

declare(strict_types=1);

namespace Acervo\Tests\Http;

use Acervo\Http\ApiException;
use Acervo\Http\ArticClient;
use PHPUnit\Framework\TestCase;

final class ArticClientTest extends TestCase
{
    /** Local port with nothing listening: the connection is refused immediately. */
    public const UNREACHABLE_URL = 'http://127.0.0.1:9/api/v1';

    public function testBuildsUrlWithoutParameters(): void
    {
        $client = new ArticClient('https://api.artic.edu/api/v1/', 'teste', 1);

        self::assertSame('https://api.artic.edu/api/v1/artworks/1', $client->url('/artworks/1'));
    }

    public function testKeepsBracketsInKeysLiteralAndEncodesValues(): void
    {
        $client = new ArticClient('https://api.artic.edu/api/v1', 'teste', 1);

        $url = $client->url('artworks/search', [
            'q' => 'água & óleo',
            'page' => 2,
            'query[bool][must][1][term][department_title.keyword]' => 'Arts of Greece, Rome, and Byzantium',
        ]);

        self::assertSame(
            'https://api.artic.edu/api/v1/artworks/search'
            . '?q=%C3%A1gua%20%26%20%C3%B3leo'
            . '&page=2'
            . '&query[bool][must][1][term][department_title.keyword]=Arts%20of%20Greece%2C%20Rome%2C%20and%20Byzantium',
            $url,
        );
    }

    public function testThrowsApiExceptionWhenApiIsUnreachable(): void
    {
        $client = new ArticClient(self::UNREACHABLE_URL, 'teste', 2);

        try {
            $client->get($client->url('artworks/1'));
            self::fail('Expected ApiException was not thrown.');
        } catch (ApiException $exception) {
            self::assertFalse($exception->isNotFound());
            self::assertStringContainsString('127.0.0.1:9', $exception->getMessage());
        }
    }
}
