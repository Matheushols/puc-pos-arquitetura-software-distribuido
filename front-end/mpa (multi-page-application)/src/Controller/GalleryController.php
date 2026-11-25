<?php

declare(strict_types=1);

namespace Acervo\Controller;

use Acervo\Core\Request;
use Acervo\Core\Response;
use Acervo\Core\View;
use Acervo\Http\ApiException;
use Acervo\Repository\ArtworkRepository;

final class GalleryController
{
    /**
     * @param array<string, mixed> $config
     */
    public function __construct(
        private readonly View $view,
        private readonly ArtworkRepository $artworks,
        private readonly ErrorController $errors,
        private readonly array $config,
    ) {
    }

    /**
     * @throws ApiException
     */
    public function home(Request $request): Response
    {
        $featuredIds = $this->config['home']['featured_ids'];
        $featuredOfTheDay = $featuredIds[(int) date('z') % count($featuredIds)];

        return Response::html($this->view->render('home', [
            'nav' => 'home',
            'featured' => $this->artworks->find($featuredOfTheDay),
            'recent' => $this->artworks->recent($this->config['home']['recent_limit']),
            'departments' => $this->config['departments'],
        ]));
    }

    /**
     * @throws ApiException
     */
    public function index(Request $request): Response
    {
        $term = mb_substr($request->query('q'), 0, $this->config['search']['max_term_length']);
        $department = $this->validDepartment($request->query('departamento'));
        $page = $this->validPage($request->query('pagina', '1'));
        $result = $this->artworks->search($term, $department, $page);

        return Response::html($this->view->render('artworks', [
            'nav' => 'obras',
            'title' => $this->listingTitle($term, $department, $page),
            'description' => sprintf('%s obras do Art Institute of Chicago.', number_format($result->total, 0, ',', '.')),
            'term' => $term,
            'department' => $department,
            'departments' => $this->config['departments'],
            'result' => $result,
            'pageWindow' => $this->config['pagination']['window'],
        ]));
    }

    /**
     * @throws ApiException
     */
    public function show(Request $request, string $id): Response
    {
        $artwork = $this->artworks->find((int) $id);

        if ($artwork === null) {
            return $this->errors->notFound();
        }

        return Response::html($this->view->render('artwork', [
            'nav' => 'obras',
            'title' => $artwork->title . ($artwork->artist !== null ? ' — ' . $artwork->artist : ''),
            'description' => $this->summary($artwork->descriptionParagraphs, $artwork->caption()),
            'ogImage' => $artwork->imageUrl(1200),
            'artwork' => $artwork,
        ]));
    }

    public function about(Request $request): Response
    {
        return Response::html($this->view->render('about', [
            'nav' => 'sobre',
            'title' => 'Sobre a arquitetura',
            'description' => 'Como esta aplicação demonstra a arquitetura MPA (Multi Page Application).',
        ]));
    }

    /**
     * Only forwards a department from the closed list to the API; any other value is ignored.
     */
    private function validDepartment(string $department): ?string
    {
        return in_array($department, $this->config['departments'], true) ? $department : null;
    }

    private function validPage(string $page): int
    {
        $options = ['options' => ['min_range' => 1, 'max_range' => $this->config['pagination']['max_pages']]];

        return filter_var($page, FILTER_VALIDATE_INT, $options) ?: 1;
    }

    private function listingTitle(string $term, ?string $department, int $page): string
    {
        $title = $term !== '' ? sprintf('Busca por “%s”', $term) : 'Obras';
        $title .= $department !== null ? ' em ' . $department : '';

        return $page > 1 ? sprintf('%s — página %d', $title, $page) : $title;
    }

    /**
     * @param list<string> $paragraphs
     */
    private function summary(array $paragraphs, string $fallback): string
    {
        $text = $paragraphs[0] ?? $fallback;

        return mb_strlen($text) > 160 ? rtrim(mb_substr($text, 0, 157)) . '…' : $text;
    }
}
