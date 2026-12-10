package tv.cecfix;

import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;

/** Cliente ADB minimo: conecta no adbd da propria TV e roda um comando de shell. */
final class Adb {
    interface Log { void line(String s); }

    private static final int CNXN = 0x4e584e43, AUTH = 0x48545541, OPEN = 0x4e45504f,
            OKAY = 0x59414b4f, WRTE = 0x45545257, CLSE = 0x45534c43;
    private static final byte[] SHA1_PREFIX = {0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e,
            0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14};

    private static final class Msg { int cmd, a0, a1; byte[] data; }

    private static void send(OutputStream o, int cmd, int a0, int a1, byte[] d) throws Exception {
        if (d == null) d = new byte[0];
        int sum = 0;
        for (byte b : d) sum += b & 0xff;
        ByteBuffer h = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);
        h.putInt(cmd).putInt(a0).putInt(a1).putInt(d.length).putInt(sum).putInt(~cmd);
        o.write(h.array());
        o.write(d);
        o.flush();
    }

    private static Msg read(DataInputStream in) throws Exception {
        byte[] hb = new byte[24];
        in.readFully(hb);
        ByteBuffer h = ByteBuffer.wrap(hb).order(ByteOrder.LITTLE_ENDIAN);
        Msg m = new Msg();
        m.cmd = h.getInt(); m.a0 = h.getInt(); m.a1 = h.getInt();
        int len = h.getInt();
        if (len < 0 || len > (1 << 20)) throw new Exception("pacote invalido");
        m.data = new byte[len];
        in.readFully(m.data);
        return m;
    }

    private static byte[] z(String s) throws Exception {
        byte[] b = s.getBytes("UTF-8");
        byte[] r = new byte[b.length + 1];
        System.arraycopy(b, 0, r, 0, b.length);
        return r;
    }

    static String shell(String command, Log log) throws Exception {
        String pem = Keys.PRIVATE.replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "").replaceAll("\\s", "");
        PrivateKey key = KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(Base64.decode(pem, Base64.DEFAULT)));

        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress("127.0.0.1", 5555), 5000);
            s.setSoTimeout(20000);
            InputStream rawIn = s.getInputStream();
            DataInputStream in = new DataInputStream(rawIn);
            OutputStream out = s.getOutputStream();

            send(out, CNXN, 0x01000000, 4096, z("host::"));
            boolean signed = false;
            while (true) {
                Msg m = read(in);
                if (m.cmd == CNXN) break;
                if (m.cmd != AUTH) throw new Exception("resposta inesperada do adb");
                if (!signed) {
                    Signature sig = Signature.getInstance("NONEwithRSA");
                    sig.initSign(key);
                    sig.update(SHA1_PREFIX);
                    sig.update(m.data);
                    send(out, AUTH, 2, 0, sig.sign());
                    signed = true;
                } else {
                    log.line("Aceite o aviso \"Permitir depuração USB?\" na tela (marque Sempre permitir)...");
                    s.setSoTimeout(120000);
                    send(out, AUTH, 3, 0, z(Keys.PUBLIC.trim()));
                }
            }
            s.setSoTimeout(30000);
            send(out, OPEN, 1, 0, z("shell:" + command));
            ByteArrayOutputStream res = new ByteArrayOutputStream();
            int remote = 0;
            while (true) {
                Msg m = read(in);
                if (m.cmd == OKAY) {
                    remote = m.a0;
                } else if (m.cmd == WRTE) {
                    res.write(m.data);
                    send(out, OKAY, 1, m.a0, null);
                } else if (m.cmd == CLSE) {
                    send(out, CLSE, 1, m.a0, null);
                    break;
                }
            }
            return res.toString("UTF-8");
        } finally {
            try { s.close(); } catch (Exception ignored) { }
        }
    }

    private Adb() { }
}
