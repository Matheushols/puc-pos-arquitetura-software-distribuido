# Segredos

Esta pasta recebe os `SealedSecret` no Gitea, criados pela preparação (`plataforma/preparacao/selar-segredos.sh`)
com a chave pública do cluster. Cada cluster tem a sua chave, por isso os arquivos não ficam neste repositório.
Um `Secret` em texto aqui é barrado pela verificação da CI (T20).
