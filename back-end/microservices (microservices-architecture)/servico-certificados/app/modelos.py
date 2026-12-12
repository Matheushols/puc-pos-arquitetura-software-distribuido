"""The certificate table as a SQLAlchemy 2.0 model."""
import uuid
from datetime import date, datetime

from sqlalchemy import Date, DateTime, Integer, String, Uuid
from sqlalchemy.orm import DeclarativeBase, Mapped, mapped_column


class Base(DeclarativeBase):
    pass


class Certificado(Base):
    __tablename__ = "certificado"

    id: Mapped[uuid.UUID] = mapped_column(Uuid, primary_key=True, default=uuid.uuid4)
    codigo_publico: Mapped[str] = mapped_column(String(13), unique=True)
    matricula_id: Mapped[uuid.UUID] = mapped_column(Uuid)
    aluno_id: Mapped[str] = mapped_column(String(64))
    curso_id: Mapped[str] = mapped_column(String(80))
    nome_aluno: Mapped[str] = mapped_column(String(200))
    titulo_curso: Mapped[str] = mapped_column(String(200))
    instrutor_nome: Mapped[str] = mapped_column(String(200))
    carga_horas: Mapped[int] = mapped_column(Integer)
    concluido_em: Mapped[date] = mapped_column(Date)
    status: Mapped[str] = mapped_column(String(20))
    emitido_em: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    revogado_em: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
