<?php

declare(strict_types=1);

use Acervo\Controller\ErrorController;
use Acervo\Controller\GalleryController;
use Acervo\Core\FileCache;
use Acervo\Core\Request;
use Acervo\Core\Router;
use Acervo\Core\View;
use Acervo\Http\ApiException;
use Acervo\Http\ArticClient;
use Acervo\Repository\ArtworkRepository;

/*
 * Front controller: the single entry point of the application.
 * Every path that is not an existing file ends up here.
 */

// The PHP built-in server serves existing static files directly.
if (PHP_SAPI === 'cli-server' && is_file(__DIR__ . parse_url($_SERVER['REQUEST_URI'], PHP_URL_PATH))) {
    return false;
}

$root = dirname(__DIR__);

if (is_file($root . '/vendor/autoload.php')) {
    require $root . '/vendor/autoload.php';
} else {
    // Fallback PSR-4 autoloader, so the project runs without Composer.
    require $root . '/src/helpers.php';

    spl_autoload_register(static function (string $class) use ($root): void {
        $prefix = 'Acervo\\';

        if (str_starts_with($class, $prefix)) {
            $file = $root . '/src/' . str_replace('\\', '/', substr($class, strlen($prefix))) . '.php';

            if (is_file($file)) {
                require $file;
            }
        }
    });
}

$config = require $root . '/config.php';
$request = Request::fromGlobals();

$view = new View($root . '/views', [
    'appName' => $config['app']['name'],
    'title' => null,
    'description' => $config['app']['description'],
    'ogImage' => null,
    'nav' => null,
    'path' => $request->path(),
]);

$cache = new FileCache($config['cache']['directory'], $config['cache']['ttl_seconds']);
$client = new ArticClient($config['api']['base_url'], $config['api']['user_agent'], $config['api']['timeout_seconds']);
$repository = new ArtworkRepository($client, $cache, $config['pagination']['per_page'], $config['pagination']['max_pages']);
$errors = new ErrorController($view);

$controllers = [
    GalleryController::class => new GalleryController($view, $repository, $errors, $config),
];

$router = new Router();
$router->get('/', [GalleryController::class, 'home']);
$router->get('/obras', [GalleryController::class, 'index']);
$router->get('/obras/{id}', [GalleryController::class, 'show']);
$router->get('/sobre', [GalleryController::class, 'about']);

$match = $router->match($request);

try {
    if ($match === null) {
        $response = $errors->notFound();
    } else {
        [$class, $action] = $match['handler'];
        $response = $controllers[$class]->$action($request, ...$match['params']);
    }
} catch (ApiException $exception) {
    error_log($exception->getMessage());
    $response = $errors->apiUnavailable();
}

$response->send();
