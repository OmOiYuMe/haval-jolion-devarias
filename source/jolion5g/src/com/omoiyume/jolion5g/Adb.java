package com.omoiyume.jolion5g;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Cliente ADB mínimo (sin autenticación: la central tiene ro.adb.secure vacío). */
class Adb {
    static final int CNXN = 0x4e584e43, OPEN = 0x4e45504f, OKAY = 0x59414b4f,
                     WRTE = 0x45545257, CLSE = 0x45534c43, AUTH = 0x48545541;
    private final Socket s;
    private final DataInputStream in;
    private final OutputStream out;
    private int nextId = 1;

    private Adb(Socket s) throws IOException {
        this.s = s; in = new DataInputStream(s.getInputStream()); out = s.getOutputStream();
    }

    static Adb connect(String host, int port) throws IOException {
        Socket s = new Socket();
        s.connect(new InetSocketAddress(host, port), 3000);
        s.setSoTimeout(15000);
        Adb a = new Adb(s);
        a.send(CNXN, 0x01000000, 256 * 1024, "host::\0".getBytes("UTF-8"));
        int[] h = new int[3];
        byte[] d = a.read(h);
        if (h[0] == AUTH) { a.close(); throw new IOException("ADB pide autorizacion (adb seguro)"); }
        if (h[0] != CNXN) { a.close(); throw new IOException("respuesta ADB inesperada"); }
        return a;
    }

    /** Ejecuta un servicio ("shell:cmd" o "root:") y devuelve todo lo que imprimió. */
    String exec(String service, int timeoutMs) throws IOException {
        s.setSoTimeout(timeoutMs);
        int local = nextId++, remote = 0;
        send(OPEN, local, 0, (service + "\0").getBytes("UTF-8"));
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int[] h = new int[3];
        while (true) {
            byte[] d;
            try { d = read(h); } catch (IOException e) { break; } // conexión cortada (ej. "root:")
            if (h[2] != local && h[0] != CNXN) continue;
            if (h[0] == OKAY) { remote = h[1]; }
            else if (h[0] == WRTE) { buf.write(d); send(OKAY, local, h[1], null); }
            else if (h[0] == CLSE) { if (remote != 0) send(CLSE, local, remote, null); break; }
        }
        return buf.toString("UTF-8");
    }

    String shell(String cmd, int timeoutMs) throws IOException { return exec("shell:" + cmd, timeoutMs); }

    void close() { try { s.close(); } catch (IOException ignored) { } }

    private void send(int cmd, int a0, int a1, byte[] data) throws IOException {
        int len = data == null ? 0 : data.length, sum = 0;
        if (data != null) for (byte b : data) sum += b & 0xff;
        ByteBuffer bb = ByteBuffer.allocate(24 + len).order(ByteOrder.LITTLE_ENDIAN);
        bb.putInt(cmd).putInt(a0).putInt(a1).putInt(len).putInt(sum).putInt(cmd ^ 0xffffffff);
        if (data != null) bb.put(data);
        out.write(bb.array());
        out.flush();
    }

    /** h = {cmd, arg0, arg1} */
    private byte[] read(int[] h) throws IOException {
        byte[] hdr = new byte[24];
        in.readFully(hdr);
        ByteBuffer bb = ByteBuffer.wrap(hdr).order(ByteOrder.LITTLE_ENDIAN);
        h[0] = bb.getInt(); h[1] = bb.getInt(); h[2] = bb.getInt();
        int len = bb.getInt();
        byte[] d = new byte[len];
        in.readFully(d);
        return d;
    }
}
