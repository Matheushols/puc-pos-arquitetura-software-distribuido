import time


class CacheComValidade[T]:
    def __init__(self, duracao_segundos: float) -> None:
        self._duracao = duracao_segundos
        self._entradas: dict[str, tuple[float, T]] = {}

    def ler(self, chave: str) -> T | None:
        entrada = self._entradas.get(chave)
        if entrada is None or entrada[0] < time.monotonic():
            return None
        return entrada[1]

    def guardar(self, chave: str, valor: T) -> None:
        self._entradas[chave] = (time.monotonic() + self._duracao, valor)

    def limpar(self) -> None:
        self._entradas.clear()
