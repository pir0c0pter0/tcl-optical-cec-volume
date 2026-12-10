#!/bin/sh
# Compila o app "Volume HDMI Fix". Precisa de: JDK 17+, python3, adb e curl.
# Uso: ./build.sh   (gera out/cecfix.apk)
set -e
cd "$(dirname "$0")"
./fetch-libs.sh
# chave adb propria do app e chave de assinatura: geradas uma vez, nunca versionadas
[ -f appkey ] || adb keygen appkey
[ -f ks.p12 ] || keytool -genkeypair -keystore ks.p12 -storetype PKCS12 -storepass cecfix \
    -keypass cecfix -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=cecfix" >/dev/null 2>&1
rm -rf out && mkdir -p out/classes out/dex

python3 - <<'PY'
# embute os scripts dos vigias no app
def jlit(s):
    return ' +\n        '.join('"%s\\n"' % l.replace('\\', '\\\\').replace('"', '\\"') for l in s.splitlines())
cec, art = open('../cec_keep.sh').read(), open('../art_mode.sh').read()
assert len(cec) + len(art) < 3000, 'scripts grandes demais para um unico comando adb'
open('src/tv/cecfix/Scripts.java', 'w').write(
    'package tv.cecfix;\n\n/** Scripts dos vigias (gerado pelo build). */\nfinal class Scripts {\n'
    '    static final String CEC_KEEP =\n        %s;\n    static final String ART_MODE =\n        %s;\n\n    private Scripts() { }\n}\n'
    % (jlit(cec), jlit(art)))
priv = open('appkey').read()
pub = open('appkey.pub').read().split()[0] + ' cecfix@tv'
def lit(s):
    return ' +\n        '.join('"%s\\n"' % l for l in s.splitlines())
open('src/tv/cecfix/Keys.java', 'w').write(
    'package tv.cecfix;\n\n/** Chave adb propria do app (gerada pelo build). */\nfinal class Keys {\n'
    '    static final String PRIVATE =\n        %s;\n    static final String PUBLIC =\n        %s;\n\n    private Keys() { }\n}\n'
    % (lit(priv), lit(pub)))
PY

javac -nowarn -source 8 -target 8 -cp lib/android.jar -d out/classes src/tv/cecfix/*.java 2>&1 \
    | grep -v -E "^(warning|Note|[0-9]+ warning)" || true
java -cp lib/r8.jar com.android.tools.r8.D8 --min-api 21 --lib lib/android.jar --output out/dex \
    $(find out/classes -name '*.class') 2>&1 | grep -v -E "java.lang.Runnable|^Warning in" || true
python3 axml.py out/AndroidManifest.xml
python3 - <<'PY'
import zipfile
z = zipfile.ZipFile('out/unsigned.apk', 'w', zipfile.ZIP_DEFLATED)
z.write('out/AndroidManifest.xml', 'AndroidManifest.xml')
z.write('out/dex/classes.dex', 'classes.dex')
z.close()
PY
javac -nowarn -cp lib/apksig.jar -d out/sign Sign.java
java -cp lib/apksig.jar:out/sign Sign ks.p12 out/unsigned.apk out/cecfix.apk
ls -la out/cecfix.apk
