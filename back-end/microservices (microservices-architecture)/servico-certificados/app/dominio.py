"""RN10 to RN12 as plain functions: tested without database, Kafka or FastAPI."""
import math
import secrets
from enum import Enum

# No 0/O, 1/I/L or U: a code read aloud or typed from paper is not mistaken.
ALFABETO = "23456789ABCDEFGHJKMNPQRSTVWXYZ"


class Status(str, Enum):
    VALIDO = "VALIDO"
    REVOGADO = "REVOGADO"


def carga_horas(duracao_total_segundos: int) -> int:
    """RN10: total duration rounded up to whole hours. 560 min gives 10 h (T03); 540 min gives 9 h (T04)."""
    if duracao_total_segundos <= 0:
        raise ValueError("A duração do curso deve ser positiva.")
    return math.ceil(duracao_total_segundos / 3600)


def gerar_codigo() -> str:
    """RN10: public code of 12 characters, such as TRL-7K2M-9QXA, from a cryptographic random source."""
    parte = lambda: "".join(secrets.choice(ALFABETO) for _ in range(4))  # noqa: E731
    return f"TRL-{parte()}-{parte()}"
