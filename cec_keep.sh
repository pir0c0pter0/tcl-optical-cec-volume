#!/system/bin/sh
# Mantem o controle de audio por HDMI-CEC ligado enquanto a saida de som e optica.
while true; do
  if [ "$(settings get global tcl_device_out_type)" = "32" ] && dumpsys power | grep -q "mWakefulness=Awake"; then
    H="$(dumpsys hdmi_control)"
    if echo "$H" | grep -q "mSystemAudioActivated: false" && echo "$H" | grep -q "logical_address: 0x05"; then
      cmd hdmi_control cec_setting set system_audio_control 1 >/dev/null 2>&1
      sleep 1
      cmd hdmi_control setsam on >/dev/null 2>&1
      log -t cec_keep "system audio mode religado"
    fi
  fi
  sleep 10
done
