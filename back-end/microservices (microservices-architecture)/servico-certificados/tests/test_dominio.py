import re

import pytest

from app.dominio import carga_horas, gerar_codigo


def test_t03_curso_de_560_minutos_tem_carga_de_10_horas():
    assert carga_horas(560 * 60) == 10


def test_t04_curso_de_540_minutos_tem_carga_de_9_horas():
    assert carga_horas(540 * 60) == 9


def test_carga_arredonda_para_cima_qualquer_segundo_a_mais():
    assert carga_horas(3601) == 2
    assert carga_horas(1) == 1
    with pytest.raises(ValueError):
        carga_horas(0)


def test_codigo_publico_de_12_caracteres_sem_simbolos_ambiguos():
    codigos = {gerar_codigo() for _ in range(500)}
    assert len(codigos) == 500
    for codigo in codigos:
        assert re.fullmatch(r"TRL-[2-9A-HJKMNP-TV-Z]{4}-[2-9A-HJKMNP-TV-Z]{4}", codigo)
        assert len(codigo) == len("TRL-7K2M-9QXA")
