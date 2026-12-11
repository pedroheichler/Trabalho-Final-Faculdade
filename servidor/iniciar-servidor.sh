#!/bin/sh
# Inicia o WebService do Caça-Estrelas (precisa do Java 11 ou mais novo).
# Uso: ./iniciar-servidor.sh [porta]
cd "$(dirname "$0")"
exec java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 ServidorPartidas.java "$@"
