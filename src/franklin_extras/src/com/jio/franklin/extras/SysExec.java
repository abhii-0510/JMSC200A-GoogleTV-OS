package com.jio.franklin.extras;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class SysExec {
    private static final String APP_IPC_DIR = "/data/user/0/com.jio.franklin.extras/cache";

    private SysExec() {}

    public static String runSh(String cmd) {
        StringBuilder out = new StringBuilder();
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"sh", "-c", cmd});
            readInto(p, out);
            p.waitFor();
            if (p.exitValue() == 0 && out.length() > 0) return out.toString().trim();
        } catch (Throwable ignored) {}
        return out.toString().trim();
    }

    public static boolean sendIpcCommand(String line) {
        try {
            File dir = new File(APP_IPC_DIR);
            if (!dir.exists()) dir.mkdirs();
            File tmp = new File(dir, "cmd.tmp");
            File f = new File(dir, "cmd.req");
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write((line + "\n").getBytes(StandardCharsets.UTF_8));
            }
            if (!tmp.renameTo(f)) return false;
            for (int i = 0; i < 25; i++) {
                if (!f.exists()) return true;
                Thread.sleep(80);
            }
            return !f.exists();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static int runRoot(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            p.waitFor();
            if (p.exitValue() == 0) return 0;
        } catch (Throwable ignored) {}
        return -1;
    }

    public static String runRootOutput(String cmd) {
        StringBuilder out = new StringBuilder();
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            readInto(p, out);
            p.waitFor();
            if (p.exitValue() == 0 && out.length() > 0) return out.toString().trim();
        } catch (Throwable ignored) {}
        return runSh(cmd);
    }

    private static void readInto(Process p, StringBuilder out) {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (out.length() > 0) out.append('\n');
                out.append(line);
            }
        } catch (Throwable ignored) {}
    }
}
