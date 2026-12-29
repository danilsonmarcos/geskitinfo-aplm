#!/bin/sh
# Arranca o servidor GesKitInfo (Linux e macOS). Uso: sh iniciar-servidor.sh [limpar]
# "limpar" guarda a base de dados actual noutra pasta e recomeca com os dados de teste.
cd "$(dirname "$0")/servidor" || exit 1

case "$1" in
    "") ;;
    limpar)
        if [ -f data/geskitinfo.mv.db ]; then
            n=1
            while [ -e "data/antiga-$n" ]; do n=$((n + 1)); done
            mkdir "data/antiga-$n" && mv data/geskitinfo.* "data/antiga-$n/" || exit 1
            echo "Base de dados anterior guardada em servidor/data/antiga-$n"
        fi ;;
    *) echo "Opcao desconhecida: $1. Uso: sh iniciar-servidor.sh [limpar]"; exit 1 ;;
esac

echo "Servidor GesKitInfo. Para parar: Ctrl+C."
echo "  No emulador:    http://10.0.2.2:8080"
echo "  Num telemovel:  http://IP_DESTE_COMPUTADOR:8080"
echo 'Esta pronto quando aparecer "Started".'
exec sh ./gradlew bootRun --console=plain
