package tv.cecfix;

/** O comando que reinstala e inicia o vigia do controle de audio por HDMI-CEC. */
final class Fix {
    static final String SCRIPT =
            "#!/system/bin/sh\n"
            + "# Mantem o controle de audio por HDMI-CEC ligado enquanto a saida de som e optica.\n"
            + "while true; do\n"
            + "  if [ \"$(settings get global tcl_device_out_type)\" = \"32\" ] && dumpsys power | grep -q \"mWakefulness=Awake\"; then\n"
            + "    H=\"$(dumpsys hdmi_control)\"\n"
            + "    if echo \"$H\" | grep -q \"mSystemAudioActivated: false\" && echo \"$H\" | grep -q \"logical_address: 0x05\"; then\n"
            + "      cmd hdmi_control cec_setting set system_audio_control 1 >/dev/null 2>&1\n"
            + "      sleep 1\n"
            + "      cmd hdmi_control setsam on >/dev/null 2>&1\n"
            + "      log -t cec_keep \"system audio mode religado\"\n"
            + "    fi\n"
            + "  fi\n"
            + "  sleep 10\n"
            + "done\n";

    static final String COMMAND =
            "cat > /data/local/tmp/cec_keep.sh <<'EOF_CEC_KEEP'\n" + SCRIPT + "EOF_CEC_KEEP\n"
            + "chmod 755 /data/local/tmp/cec_keep.sh\n"
            + "if ps -A -o ARGS | grep -q '^sh /data/local/tmp/cec_keep'; then echo VIGIA_JA_RODANDO; else\n"
            + "setsid nohup sh /data/local/tmp/cec_keep.sh >/dev/null 2>&1 </dev/null &\n"
            + "echo VIGIA_INICIADO; fi\n"
            + "if [ \"$(settings get global tcl_device_out_type)\" = \"32\" ]; then\n"
            + "cmd hdmi_control cec_setting set system_audio_control 1 >/dev/null 2>&1; sleep 1\n"
            + "cmd hdmi_control setsam on >/dev/null 2>&1; echo CEC_LIGADO; else echo SAIDA_NAO_OPTICA; fi\n";

    static String run(Adb.Log log) {
        try {
            String r = null;
            Exception last = null;
            // logo depois de acordar o adb da TV pode ainda nao responder: tenta algumas vezes
            for (int i = 0; i < 6 && r == null; i++) {
                try {
                    r = Adb.shell(COMMAND, log);
                } catch (Exception e) {
                    last = e;
                    Thread.sleep(3000);
                }
            }
            if (r == null) throw last;
            StringBuilder sb = new StringBuilder();
            if (r.contains("VIGIA_INICIADO")) sb.append("Vigia iniciado.\n");
            if (r.contains("VIGIA_JA_RODANDO")) sb.append("Vigia já estava rodando.\n");
            if (r.contains("CEC_LIGADO")) sb.append("Controle de volume por HDMI religado.\n");
            if (r.contains("SAIDA_NAO_OPTICA")) sb.append("A saída de som não está em óptico; nada a religar.\n");
            if (sb.length() == 0) sb.append("Resposta inesperada:\n").append(r);
            return sb.toString();
        } catch (Exception e) {
            return "Falhou: " + e + "\nConfira se a depuração USB está ligada na TV.";
        }
    }

    private Fix() { }
}
