<?php

declare(strict_types=1);

namespace Acervo\Http;

/**
 * Cliente HTTP da API do Art Institute of Chicago. A chamada parte do servidor,
 * nunca do navegador.
 */
final class ArticClient
{
    private const CONNECT_TIMEOUT_SECONDS = 4;

    public function __construct(
        private readonly string $baseUrl,
        private readonly string $userAgent,
        private readonly int $timeoutSeconds,
    ) {
    }

    /**
     * Monta a URL codificando apenas os valores: os colchetes das chaves
     * (query[bool][must]...) precisam chegar literais à API.
     *
     * @param array<string, string|int> $params
     */
    public function url(string $path, array $params = []): string
    {
        $url = rtrim($this->baseUrl, '/') . '/' . ltrim($path, '/');

        if ($params === []) {
            return $url;
        }

        $pairs = array_map(
            static fn (string $key, string|int $value): string => $key . '=' . rawurlencode((string) $value),
            array_keys($params),
            array_values($params),
        );

        return $url . '?' . implode('&', $pairs);
    }

    /**
     * @throws ApiException
     */
    public function get(string $url): string
    {
        $handle = curl_init($url);

        curl_setopt_array($handle, [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_FOLLOWLOCATION => true,
            CURLOPT_CONNECTTIMEOUT => min(self::CONNECT_TIMEOUT_SECONDS, $this->timeoutSeconds),
            CURLOPT_TIMEOUT => $this->timeoutSeconds,
            CURLOPT_USERAGENT => $this->userAgent,
            CURLOPT_HTTPHEADER => [
                'Accept: application/json',
                'AIC-User-Agent: ' . $this->userAgent,
            ],
        ]);

        $body = curl_exec($handle);
        $status = (int) curl_getinfo($handle, CURLINFO_RESPONSE_CODE);
        $error = curl_error($handle);
        curl_close($handle);

        if (!is_string($body)) {
            throw ApiException::unreachable($url, $error);
        }

        return match (true) {
            $status === 200 => $body,
            $status === 404 => throw ApiException::notFound($url),
            default => throw ApiException::unexpectedStatus($url, $status),
        };
    }
}
