<?php

namespace App\Acervo;

use RuntimeException;

/** The Art Institute did not answer in time or answered with an error. */
class OrigemIndisponivel extends RuntimeException
{
    public function __construct(string $mensagem, public readonly bool $esgotouTempo = false)
    {
        parent::__construct($mensagem);
    }
}
