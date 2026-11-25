<?php

declare(strict_types=1);

namespace Acervo\Tests\Core;

use Acervo\Core\View;
use Acervo\Tests\TemporaryDirectory;
use PHPUnit\Framework\TestCase;
use RuntimeException;

final class ViewTest extends TestCase
{
    private TemporaryDirectory $directory;

    protected function setUp(): void
    {
        $this->directory = new TemporaryDirectory();
        mkdir($this->directory->path() . '/pages');
        mkdir($this->directory->path() . '/partials');

        $this->template('layout', '<html><?= e($site) ?>|<?= $content ?></html>');
        $this->template('pages/hello', '<h1><?= e($name) ?></h1><?= $this->partial("badge", ["label" => $name]) ?>');
        $this->template('partials/badge', '<b><?= e($label) ?>@<?= e($site) ?></b>');
    }

    protected function tearDown(): void
    {
        $this->directory->remove();
    }

    public function testRendersPageInsideLayoutWithSharedData(): void
    {
        $view = new View($this->directory->path(), ['site' => 'Acervo']);

        self::assertSame(
            '<html>Acervo|<h1>Ana</h1><b>Ana@Acervo</b></html>',
            $view->render('hello', ['name' => 'Ana']),
        );
    }

    public function testEscapesInterpolatedValues(): void
    {
        $view = new View($this->directory->path(), ['site' => 'Acervo']);

        $html = $view->render('hello', ['name' => '<script>"x"</script>']);

        self::assertStringNotContainsString('<script>', $html);
        self::assertStringContainsString('&lt;script&gt;&quot;x&quot;&lt;/script&gt;', $html);
    }

    public function testPageDataOverridesSharedData(): void
    {
        $view = new View($this->directory->path(), ['site' => 'Padrão']);

        self::assertStringStartsWith('<html>Outro|', $view->render('hello', ['name' => 'Ana', 'site' => 'Outro']));
    }

    public function testFailsOnMissingTemplate(): void
    {
        $this->expectException(RuntimeException::class);

        (new View($this->directory->path()))->render('inexistente');
    }

    public function testDiscardsPartialOutputWhenTemplateThrows(): void
    {
        $this->template('pages/broken', 'antes<?php throw new \RuntimeException("falhou"); ?>');
        $level = ob_get_level();

        try {
            (new View($this->directory->path()))->render('broken');
            self::fail('Expected exception was not thrown.');
        } catch (RuntimeException $exception) {
            self::assertSame('falhou', $exception->getMessage());
        }

        self::assertSame($level, ob_get_level());
    }

    private function template(string $name, string $source): void
    {
        file_put_contents($this->directory->path() . '/' . $name . '.php', $source);
    }
}
