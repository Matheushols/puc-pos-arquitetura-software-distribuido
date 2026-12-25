{# Every microbatch creates a small file: this joins them, applies the retention and removes the versions older than 30 days. #}
{% macro manutencao_lago() %}
  {% set comandos = [
    "DELETE FROM lago.bronze.eventos_brutos WHERE recebido_em < " ~ agora() ~ " - INTERVAL 2 YEAR",
    "DELETE FROM lago.prata.eventos WHERE dia < CAST(" ~ agora() ~ " AS DATE) - INTERVAL 2 YEAR",
    "DELETE FROM lago.prata.pontos_gps WHERE dia < CAST(" ~ agora() ~ " AS DATE) - INTERVAL 2 YEAR",
    "DELETE FROM lago.prata.estado_estacoes WHERE dia < CAST(" ~ agora() ~ " AS DATE) - INTERVAL 2 YEAR",
    "DELETE FROM lago.prata.viagens WHERE dia < CAST(" ~ agora() ~ " AS DATE) - INTERVAL 2 YEAR",
    "DELETE FROM lago.plataforma.execucoes WHERE inicio < now() - INTERVAL 90 DAY"
      ~ " AND (no, inicio) NOT IN (SELECT (no, max(inicio)) FROM lago.plataforma.execucoes WHERE status IN ('success', 'pass') AND NOT janela GROUP BY no)",
    "CALL ducklake_rewrite_data_files('lago', delete_threshold => 0)",
    "CALL ducklake_merge_adjacent_files('lago')",
    "CALL ducklake_expire_snapshots('lago', older_than => now() - INTERVAL 30 DAY)",
    "CALL ducklake_cleanup_old_files('lago', older_than => now() - INTERVAL 30 DAY)",
    "CALL ducklake_delete_orphaned_files('lago', older_than => now() - INTERVAL 1 DAY)",
  ] %}
  {% for comando in comandos %}
    {% do run_query(comando) %}
    {{ log("ok  " ~ comando, info=True) }}
  {% endfor %}
{% endmacro %}

{# LGPD: removes the trips and the paths of a person from every layer. The old files leave the storage with the expired versions.
   The charge stays: it is a fiscal record, without the person and without the path. #}
{% macro excluir_usuario(pseudonimo) %}
  {% if not modules.re.match('^[A-Za-z0-9_-]+$', pseudonimo) %}
    {{ exceptions.raise_compiler_error("Pseudônimo inválido.") }}
  {% endif %}
  {% do run_query("CREATE TEMP TABLE viagens_do_usuario AS SELECT DISTINCT payload->>'viagem_id' AS viagem_id"
    ~ " FROM lago.bronze.eventos_brutos WHERE payload->>'usuario_pseudonimo' = '" ~ pseudonimo ~ "'") %}
  {% do run_query("BEGIN") %}
  {% do run_query("DELETE FROM lago.bronze.eventos_brutos WHERE payload->>'viagem_id' IN (FROM viagens_do_usuario)"
    ~ " OR payload->>'usuario_pseudonimo' = '" ~ pseudonimo ~ "'") %}
  {% for tabela in ['eventos', 'pontos_gps', 'viagens'] %}
    {% do run_query("DELETE FROM lago.prata." ~ tabela ~ " WHERE viagem_id IN (FROM viagens_do_usuario)") %}
  {% endfor %}
  {% do run_query("COMMIT") %}
  {{ log("excluídas " ~ valor("SELECT count(*) FROM viagens_do_usuario") ~ " viagens", info=True) }}
{% endmacro %}
