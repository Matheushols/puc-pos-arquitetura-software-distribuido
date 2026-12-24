-- name: FazendaDoTanque :one
select fazenda_id from operacional.tanque where id = $1;

-- name: Amostra :one
select c.tanque_id, a.colhida_em
from operacional.amostra a
join operacional.coleta c on c.id = a.coleta_id
where a.codigo_barras = $1;

-- name: InserirColeta :exec
insert into operacional.coleta (id, tanque_id, instante, volume_litros, temperatura_c, caminhao, recebida_em)
values ($1, $2, $3, $4, $5, $6, $7);

-- name: InserirAmostra :exec
insert into operacional.amostra (codigo_barras, coleta_id, contraprova_de, colhida_em)
values ($1, $2, $3, $4);
