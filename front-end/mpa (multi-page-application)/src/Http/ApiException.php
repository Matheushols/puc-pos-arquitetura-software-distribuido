<?php

declare(strict_types=1);

namespace Acervo\Http;

use RuntimeException;

final class ApiException extends RuntimeException
{
    private const NOT_FOUND = 404;

    public static function unreachable(string $url, string $reason): self
    {
        return new self(sprintf('API inacessível em %s: %s', $url, $reason));
    }

    public static function notFound(string $url): self
    {
        return new self(sprintf('Recurso inexistente na API: %s', $url), self::NOT_FOUND);
    }

    public static function unexpectedStatus(string $url, int $status): self
    {
        return new self(sprintf('API respondeu %d para %s', $status, $url), $status);
    }

    public static function invalidPayload(string $url): self
    {
        return new self(sprintf('API devolveu JSON inválido para %s', $url));
    }

    public function isNotFound(): bool
    {
        return $this->getCode() === self::NOT_FOUND;
    }
}
