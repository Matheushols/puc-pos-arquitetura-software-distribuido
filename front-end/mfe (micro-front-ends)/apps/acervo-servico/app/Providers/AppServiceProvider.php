<?php

namespace App\Providers;

use App\Acervo\ArtInstitute;
use Illuminate\Support\ServiceProvider;

class AppServiceProvider extends ServiceProvider
{
    public function register(): void
    {
        $this->app->singleton(ArtInstitute::class, fn () => new ArtInstitute(
            endereco: config('services.art_institute.endereco'),
            agente: config('services.art_institute.agente'),
            tempoLimite: config('services.art_institute.tempo_limite'),
        ));
    }

    public function boot(): void
    {
        //
    }
}
