<?php

namespace App\Http\Controllers;

use App\Acervo\ArtInstitute;
use Carbon\CarbonImmutable;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Cache;

class DestaqueController extends Controller
{
    /** Collection metadata rarely changes, so a few hours of cache costs nothing. */
    private const HORAS_DE_CACHE = 6;

    public function __invoke(Request $requisicao, ArtInstitute $artInstitute): JsonResponse
    {
        $validado = $requisicao->validate([
            'data' => ['sometimes', 'date_format:Y-m-d', 'before_or_equal:today'],
        ]);

        $dia = CarbonImmutable::parse($validado['data'] ?? 'today')->startOfDay();

        $obra = Cache::remember(
            "acervo:destaque:{$dia->toDateString()}",
            now()->addHours(self::HORAS_DE_CACHE),
            fn () => $artInstitute->obraDoDia($dia),
        );

        return response()->json($obra);
    }
}
