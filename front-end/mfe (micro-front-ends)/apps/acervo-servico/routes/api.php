<?php

use App\Http\Controllers\DestaqueController;
use Illuminate\Support\Facades\Route;

Route::get('/saude', fn () => ['situacao' => 'ok']);

Route::get('/api/acervo/destaque', DestaqueController::class);
