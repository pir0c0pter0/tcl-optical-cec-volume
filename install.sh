#!/bin/sh
# Instala e inicia o vigia na TV pelo adb, a partir de um computador ou celular na mesma rede.
# Uso: ./install.sh <ip-da-tv>
[ -n "$1" ] || { echo "uso: $0 <ip-da-tv>" >&2; exit 1; }
TV="$1:5555"
adb connect "$TV" >/dev/null; sleep 2
adb -s "$TV" push "$(dirname "$0")/cec_keep.sh" /data/local/tmp/cec_keep.sh >/dev/null || exit 1
adb -s "$TV" shell '
chmod 755 /data/local/tmp/cec_keep.sh
if ps -A -o ARGS | grep -q "^sh /data/local/tmp/cec_keep"; then echo "vigia ja estava rodando"; else
setsid nohup sh /data/local/tmp/cec_keep.sh >/dev/null 2>&1 </dev/null &
echo "vigia iniciado"; fi'
