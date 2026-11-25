<?php

declare(strict_types=1);

namespace Acervo\Core;

final class Request
{
    /**
     * @param array<string, mixed> $query
     */
    private function __construct(
        private readonly string $method,
        private readonly string $path,
        private readonly array $query,
    ) {
    }

    public static function fromGlobals(): self
    {
        $uriPath = parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH);

        return self::create(
            $_SERVER['REQUEST_METHOD'] ?? 'GET',
            rawurldecode(is_string($uriPath) ? $uriPath : '/'),
            $_GET,
        );
    }

    /**
     * @param array<string, mixed> $query
     */
    public static function create(string $method, string $path, array $query = []): self
    {
        return new self(strtoupper($method), '/' . trim($path, '/'), $query);
    }

    public function method(): string
    {
        return $this->method;
    }

    public function path(): string
    {
        return $this->path;
    }

    /**
     * Reads a query parameter as text. Arrays and other types
     * injected through the URL (?q[]=x) are discarded.
     */
    public function query(string $key, string $default = ''): string
    {
        $value = $this->query[$key] ?? $default;

        return is_string($value) ? trim($value) : $default;
    }
}
