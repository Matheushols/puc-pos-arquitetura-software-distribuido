"""Section 19: the token of Keycloak is checked here again (signature, issuer, audience, expiry)."""
from dataclasses import dataclass
from functools import lru_cache

import jwt
from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from app.config import carregar

_portador = HTTPBearer(auto_error=False)


@dataclass(frozen=True)
class Usuario:
    id: str
    perfis: frozenset[str]


@lru_cache
def _chaves() -> jwt.PyJWKClient:
    return jwt.PyJWKClient(carregar().jwk_set_uri, cache_keys=True, lifespan=3600)


def chave_de_assinatura(token: str):
    return _chaves().get_signing_key_from_jwt(token).key


def decodificar(token: str, chave=None) -> Usuario:
    config = carregar()
    try:
        declaracoes = jwt.decode(token, chave if chave is not None else chave_de_assinatura(token),
                                 algorithms=["RS256"], audience=config.jwt_audience, issuer=config.jwt_issuer,
                                 options={"require": ["exp", "iss", "sub"]})
    except jwt.PyJWTError as erro:
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "Token inválido ou expirado.") from erro
    perfis = declaracoes.get("realm_access", {}).get("roles", [])
    return Usuario(id=declaracoes["sub"], perfis=frozenset(perfis))


def usuario_atual(credenciais: HTTPAuthorizationCredentials | None = Depends(_portador)) -> Usuario:
    if credenciais is None:
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "Envie um token válido do Keycloak.")
    return decodificar(credenciais.credentials)


def aluno(usuario: Usuario = Depends(usuario_atual)) -> Usuario:
    if "aluno" not in usuario.perfis:
        raise HTTPException(status.HTTP_403_FORBIDDEN, "Só alunos acessam os próprios certificados.")
    return usuario
