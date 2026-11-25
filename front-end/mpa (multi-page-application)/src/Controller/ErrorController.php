<?php

declare(strict_types=1);

namespace Acervo\Controller;

use Acervo\Core\Response;
use Acervo\Core\View;

final class ErrorController
{
    public function __construct(private readonly View $view)
    {
    }

    public function notFound(): Response
    {
        return Response::html($this->view->render('404', [
            'title' => 'Página não encontrada',
            'description' => 'O endereço pedido não existe no acervo.',
        ]), 404);
    }

    public function apiUnavailable(): Response
    {
        return Response::html($this->view->render('error', [
            'title' => 'Acervo indisponível',
            'description' => 'O acervo não respondeu a tempo.',
        ]), 502);
    }
}
