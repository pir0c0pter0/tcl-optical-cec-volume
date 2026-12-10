#!/bin/sh
# Instala e inicia os vigias na TV pelo adb, a partir de um computador ou celular na mesma rede.
# Uso: ./install.sh <ip-da-tv>
[ -n "$1" ] || { echo "uso: $0 <ip-da-tv>" >&2; exit 1; }
TV="$1:5555"
adb connect "$TV" >/dev/null; sleep 2
for n in cec_keep art_mode; do
  adb -s "$TV" push "$(dirname "$0")/$n.sh" /data/local/tmp/$n.sh >/dev/null || exit 1
  adb -s "$TV" shell "
chmod 755 /data/local/tmp/$n.sh
if ps -A -o ARGS | grep -q '^sh /data/local/tmp/$n'; then echo '$n: ja estava rodando'; else
setsid nohup sh /data/local/tmp/$n.sh >/dev/null 2>&1 </dev/null &
echo '$n: iniciado'; fi"
done
