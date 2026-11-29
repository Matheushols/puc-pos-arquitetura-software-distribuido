<?php

use App\Acervo\OrigemIndisponivel;
use Illuminate\Foundation\Application;
use Illuminate\Foundation\Configuration\Exceptions;
use Illuminate\Foundation\Configuration\Middleware;
use Illuminate\Http\Request;

return Application::configure(basePath: dirname(__DIR__))
    ->withRouting(
        // Paths are declared in full so the proxy forwards /api/acervo unchanged.
        api: __DIR__.'/../routes/api.php',
        apiPrefix: '',
        commands: __DIR__.'/../routes/console.php',
    )
    ->withMiddleware(function (Middleware $middleware): void {
        //
    })
    ->withExceptions(function (Exceptions $exceptions): void {
        $exceptions->shouldRenderJsonWhen(fn (Request $request) => true);

        // An unavailable origin is an expected condition, not a defect worth a stack trace.
        $exceptions->dontReport(OrigemIndisponivel::class);

        $exceptions->render(fn (OrigemIndisponivel $erro) => response()->json(
            ['erro' => $erro->getMessage()],
            $erro->esgotouTempo ? 504 : 502,
        ));
    })->create();
