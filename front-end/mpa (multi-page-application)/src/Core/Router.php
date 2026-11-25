<?php

declare(strict_types=1);

namespace Acervo\Core;

/**
 * Roteamento no servidor: a URL é resolvida aqui, antes de qualquer HTML existir.
 */
final class Router
{
    /** @var array<string, list<array{regex: string, handler: array{class-string, string}}>> */
    private array $routes = [];

    /**
     * @param array{class-string, string} $handler
     */
    public function get(string $pattern, array $handler): void
    {
        $this->routes['GET'][] = [
            'regex' => $this->compile($pattern),
            'handler' => $handler,
        ];
    }

    /**
     * @return array{handler: array{class-string, string}, params: array<string, string>}|null
     */
    public function match(Request $request): ?array
    {
        $method = $request->method() === 'HEAD' ? 'GET' : $request->method();

        foreach ($this->routes[$method] ?? [] as $route) {
            if (preg_match($route['regex'], $request->path(), $matches) === 1) {
                return [
                    'handler' => $route['handler'],
                    'params' => array_filter($matches, 'is_string', ARRAY_FILTER_USE_KEY),
                ];
            }
        }

        return null;
    }

    /**
     * Converte "/obras/{id}" em "#^/obras/(?P<id>\d+)$#".
     */
    private function compile(string $pattern): string
    {
        $regex = preg_replace('#\\\{(\w+)\\\}#', '(?P<$1>\d+)', preg_quote($pattern, '#'));

        return '#^' . $regex . '$#';
    }
}
