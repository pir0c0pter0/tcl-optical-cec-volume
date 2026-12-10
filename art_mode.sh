#!/system/bin/sh
# Perfil de imagem "pintura" enquanto a protecao de tela (modo ambiente) esta ativa.
# Os valores sao so aplicados, nunca gravados: ao sair da protecao de tela voltam os originais.
BACKLIGHT=10    # luz de fundo (0-100): baixa, para a tela nao "brilhar" como TV
CONTRAST=85     # contraste (0-100): um pouco menor, pretos menos profundos, aspecto fosco
SATURATION=44   # saturacao (0-100): cores levemente mais contidas, como pigmento
SHARPNESS=0     # nitidez (0-100): sem realce artificial de bordas

S=/data/local/tmp/art_saved
get() {
  r=$(service call tcl_tv_display "$@" | sed -n -E 's/.*00000000 ([0-9a-f]{8}).*/\1/p')
  [ -n "$r" ] && echo $((16#$r))
}
setw() { service call tcl_tv_display $1 i32 0 i32 0 i32 $2 i32 0 >/dev/null; }
apply() {
  service call tcl_tv_display 100 i32 0 i32 $1 i32 0 >/dev/null
  setw 31 $2; setw 37 $3; setw 35 $4
}
restore() {
  [ -f $S ] || return
  read b c s h < $S
  [ -n "$h" ] && apply $b $c $s $h && log -t art_mode "imagem original restaurada ($b $c $s $h)"
  rm -f $S
}
dreaming() { dumpsys power | grep -q "mWakefulness=Dreaming"; }

while true; do
  if dreaming; then
    if [ ! -f $S ]; then
      b=$(get 101); c=$(get 32 i32 0); s=$(get 38 i32 0); h=$(get 36 i32 0)
      if [ -n "$b" ] && [ -n "$c" ] && [ -n "$s" ] && [ -n "$h" ]; then
        echo "$b $c $s $h" > $S
        apply $BACKLIGHT $CONTRAST $SATURATION $SHARPNESS
        log -t art_mode "perfil pintura aplicado (original: $b $c $s $h)"
      fi
    fi
  else
    restore
  fi
  sleep 2
done
