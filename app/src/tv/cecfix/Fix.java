package tv.cecfix;

/** Reinstala e inicia na TV os vigias (controle de volume por CEC e perfil de imagem "pintura"). */
final class Fix {
    private static String install(String name, String script) {
        String path = "/data/local/tmp/" + name + ".sh";
        return "cat > " + path + " <<'EOF_SCRIPT'\n" + script + "EOF_SCRIPT\n"
                + "chmod 755 " + path + "\n"
                + "if ps -A -o ARGS | grep -q '^sh /data/local/tmp/" + name + "'; then echo JA_RODANDO; else\n"
                + "setsid nohup sh " + path + " >/dev/null 2>&1 </dev/null &\n"
                + "echo INICIADO; fi\n";
    }

    // Scripts.java e gerado pelo build a partir de cec_keep.sh e art_mode.sh
    static final String COMMAND =
            install("cec_keep", Scripts.CEC_KEEP)
            + install("art_mode", Scripts.ART_MODE)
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
            if (r.contains("INICIADO")) sb.append("Vigias iniciados.\n");
            else if (r.contains("JA_RODANDO")) sb.append("Vigias já estavam rodando.\n");
            if (r.contains("CEC_LIGADO")) sb.append("Controle de volume por HDMI religado.\n");
            if (r.contains("SAIDA_NAO_OPTICA")) sb.append("A saída de som não está em óptico; volume por HDMI não alterado.\n");
            if (sb.length() == 0) sb.append("Resposta inesperada:\n").append(r);
            return sb.toString();
        } catch (Exception e) {
            return "Falhou: " + e + "\nConfira se a depuração USB está ligada na TV.";
        }
    }

    private Fix() { }
}
